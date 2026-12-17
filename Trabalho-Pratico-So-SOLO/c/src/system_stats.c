#define _POSIX_C_SOURCE 200809L
#define __USE_MINGW_ANSI_STDIO 1

#include <stdio.h>
#include <stdlib.h>
#ifdef _WIN32
#include <windows.h>
#else
#include <time.h>
#endif
#include "system_stats.h"

static double now_millis(void) {
#ifdef _WIN32
    LARGE_INTEGER freq;
    LARGE_INTEGER counter;
    QueryPerformanceFrequency(&freq);
    QueryPerformanceCounter(&counter);
    return ((double)counter.QuadPart * 1000.0) / (double)freq.QuadPart;
#else
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return ((double)ts.tv_sec * 1000.0) + ((double)ts.tv_nsec / 1000000.0);
#endif
}

int stats_init(SystemStats *stats, int num_consumers) {
    if (stats == NULL || num_consumers <= 0) {
        return -1;
    }
    stats->total_produced = 0;
    stats->total_processed = 0;
    stats->num_consumers = num_consumers;
    stats->checksum = 0ULL;
    stats->start_time_ms = 0.0;
    stats->end_time_ms = 0.0;
    stats->processed_by_consumer = (int *)calloc((size_t)num_consumers, sizeof(int));
    if (stats->processed_by_consumer == NULL) {
        return -1;
    }
    if (pthread_mutex_init(&stats->mutex, NULL) != 0) {
        free(stats->processed_by_consumer);
        stats->processed_by_consumer = NULL;
        return -1;
    }
    return 0;
}

void stats_mark_start(SystemStats *stats) {
    stats->start_time_ms = now_millis();
}

void stats_mark_end(SystemStats *stats) {
    stats->end_time_ms = now_millis();
}

void stats_record_producer_summary(SystemStats *stats, int produced_count) {
    pthread_mutex_lock(&stats->mutex);
    stats->total_produced += produced_count;
    pthread_mutex_unlock(&stats->mutex);
}

void stats_record_consumer_summary(SystemStats *stats, int consumer_index, int processed_count, uint64_t partial_checksum) {
    pthread_mutex_lock(&stats->mutex);
    stats->total_processed += processed_count;
    stats->processed_by_consumer[consumer_index] += processed_count;
    stats->checksum += partial_checksum;
    pthread_mutex_unlock(&stats->mutex);
}

void stats_increment_processed_unsafe(SystemStats *stats) {
    stats->total_processed++;
}

void stats_increment_processed_safe(SystemStats *stats) {
    pthread_mutex_lock(&stats->mutex);
    stats->total_processed++;
    pthread_mutex_unlock(&stats->mutex);
}

double stats_elapsed_millis(const SystemStats *stats) {
    return stats->end_time_ms - stats->start_time_ms;
}

uint64_t stats_expected_squares_checksum(int total_tasks) {
    uint64_t a = (uint64_t)total_tasks;
    uint64_t b = a + 1ULL;
    uint64_t c = 2ULL * a + 1ULL;

    if ((a & 1ULL) == 0ULL) {
        a /= 2ULL;
    } else {
        b /= 2ULL;
    }

    if (a % 3ULL == 0ULL) {
        a /= 3ULL;
    } else if (b % 3ULL == 0ULL) {
        b /= 3ULL;
    } else {
        c /= 3ULL;
    }

    return a * b * c;
}

void stats_print_report(const SystemStats *stats, const char *title, int num_producers, int num_consumers, int expected_tasks, int queue_capacity) {
    uint64_t expected_sum = stats_expected_squares_checksum(expected_tasks);
    int consistent = (stats->total_produced == expected_tasks)
            && (stats->total_processed == expected_tasks)
            && (stats->checksum == expected_sum);

    printf("============================================================\n");
    printf("%s\n", title);
    printf("------------------------------------------------------------\n");
    printf("Configuracao       : %d Produtor(es) | %d Consumidor(es) | Fila=%d\n",
            num_producers, num_consumers, queue_capacity);
    printf("Tarefas produzidas : %d (esperado: %d)\n", stats->total_produced, expected_tasks);
    printf("Tarefas processadas: %d (esperado: %d)\n", stats->total_processed, expected_tasks);
    for (int i = 0; i < stats->num_consumers; i++) {
        double pct = stats->total_processed > 0
                ? (stats->processed_by_consumer[i] * 100.0) / (double)stats->total_processed
                : 0.0;
        printf("  - Consumer-%d     : %d tarefas (%.1f%%)\n",
                i + 1, stats->processed_by_consumer[i], pct);
    }
    printf("Checksum quadrados : %llu (consistente: %s)\n",
            (unsigned long long)stats->checksum, consistent ? "SIM" : "NAO");
    printf("Tempo de execucao  : %.3f ms\n", stats_elapsed_millis(stats));
    printf("============================================================\n");
}

void stats_destroy(SystemStats *stats) {
    if (stats == NULL) {
        return;
    }
    pthread_mutex_destroy(&stats->mutex);
    free(stats->processed_by_consumer);
    stats->processed_by_consumer = NULL;
}
