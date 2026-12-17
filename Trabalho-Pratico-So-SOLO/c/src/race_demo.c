#define __USE_MINGW_ANSI_STDIO 1

#include <stdio.h>
#include <stdlib.h>
#include <pthread.h>
#include "race_demo.h"
#include "system_stats.h"

typedef struct {
    SystemStats *stats;
    int increments;
    int safe;
} RaceWorkerArgs;

static void *race_worker_run(void *arg) {
    RaceWorkerArgs *w = (RaceWorkerArgs *)arg;
    for (int i = 0; i < w->increments; i++) {
        if (w->safe) {
            stats_increment_processed_safe(w->stats);
        } else {
            stats_increment_processed_unsafe(w->stats);
        }
    }
    return NULL;
}

static int execute_counter_test(int num_threads, int increments_per_thread, int safe, double *out_elapsed_ms) {
    SystemStats stats;
    if (stats_init(&stats, num_threads) != 0) {
        return -1;
    }

    pthread_t *threads = (pthread_t *)malloc((size_t)num_threads * sizeof(pthread_t));
    RaceWorkerArgs *args = (RaceWorkerArgs *)malloc((size_t)num_threads * sizeof(RaceWorkerArgs));
    if (threads == NULL || args == NULL) {
        free(threads);
        free(args);
        stats_destroy(&stats);
        return -1;
    }

    int created_threads = 0;
    stats_mark_start(&stats);
    for (int i = 0; i < num_threads; i++) {
        args[i].stats = &stats;
        args[i].increments = increments_per_thread;
        args[i].safe = safe;
        if (pthread_create(&threads[i], NULL, race_worker_run, &args[i]) != 0) {
            fprintf(stderr, "Erro ao criar thread de demonstracao %d.\n", i + 1);
            break;
        }
        created_threads++;
    }

    for (int i = 0; i < created_threads; i++) {
        pthread_join(threads[i], NULL);
    }
    stats_mark_end(&stats);

    int obtained = (created_threads == num_threads) ? stats.total_processed : -1;
    *out_elapsed_ms = stats_elapsed_millis(&stats);

    free(threads);
    free(args);
    stats_destroy(&stats);
    return obtained;
}

void race_demo_run(int num_threads, int increments_per_thread) {
    long long expected_ll = (long long)num_threads * (long long)increments_per_thread;
    if (expected_ll > 2147483647LL) {
        fprintf(stderr, "Erro: o total de incrementos excede o limite de 32 bits.\n");
        return;
    }
    int expected = (int)expected_ll;
    double unsafe_ms = 0.0;
    double safe_ms = 0.0;

    int unsafe_result = execute_counter_test(num_threads, increments_per_thread, 0, &unsafe_ms);
    int safe_result = execute_counter_test(num_threads, increments_per_thread, 1, &safe_ms);
    if (unsafe_result < 0 || safe_result < 0) {
        return;
    }

    printf("============================================================\n");
    printf("DEMONSTRACAO DE RACE CONDITION (SITUACAO DE COMPETICAO)\n");
    printf("Variavel partilhada: SystemStats.total_processed\n");
    printf("Threads: %d | Incrementos por thread: %d | Esperado: %d\n",
            num_threads, increments_per_thread, expected);
    printf("------------------------------------------------------------\n");
    printf("1) SEM sincronizacao  : obtido = %d | perdidos = %d | tempo = %.3f ms\n",
            unsafe_result, expected - unsafe_result, unsafe_ms);
    printf("2) COM pthread_mutex  : obtido = %d | perdidos = %d | tempo = %.3f ms\n",
            safe_result, expected - safe_result, safe_ms);
    printf("============================================================\n");
}
