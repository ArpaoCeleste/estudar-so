#define __USE_MINGW_ANSI_STDIO 1

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <errno.h>
#include <limits.h>
#include <pthread.h>
#include "task.h"
#include "task_queue.h"
#include "system_stats.h"
#include "producer.h"
#include "consumer.h"
#include "race_demo.h"

static int parse_positive_int(const char *str, int *out_value) {
    if (str == NULL || *str == '\0') {
        return -1;
    }
    char *endptr = NULL;
    errno = 0;
    long val = strtol(str, &endptr, 10);
    if (errno != 0 || *endptr != '\0' || val <= 0 || val > INT_MAX) {
        return -1;
    }
    *out_value = (int)val;
    return 0;
}

static int run_scenario(
        const char *title,
        int num_producers,
        int num_consumers,
        int total_tasks,
        int queue_capacity,
        int work_iterations,
        int verbose,
        int print_report,
        SystemStats *out_stats) {

    TaskQueue queue;
    if (task_queue_init(&queue, queue_capacity) != 0) {
        fprintf(stderr, "Erro ao inicializar a TaskQueue.\n");
        return -1;
    }

    if (stats_init(out_stats, num_consumers) != 0) {
        task_queue_destroy(&queue);
        fprintf(stderr, "Erro ao inicializar SystemStats.\n");
        return -1;
    }

    pthread_t *producers = (pthread_t *)malloc((size_t)num_producers * sizeof(pthread_t));
    pthread_t *consumers = (pthread_t *)malloc((size_t)num_consumers * sizeof(pthread_t));
    ProducerArgs *p_args = (ProducerArgs *)malloc((size_t)num_producers * sizeof(ProducerArgs));
    ConsumerArgs *c_args = (ConsumerArgs *)malloc((size_t)num_consumers * sizeof(ConsumerArgs));

    if (producers == NULL || consumers == NULL || p_args == NULL || c_args == NULL) {
        free(producers);
        free(consumers);
        free(p_args);
        free(c_args);
        stats_destroy(out_stats);
        task_queue_destroy(&queue);
        fprintf(stderr, "Erro de alocacao de memoria para threads.\n");
        return -1;
    }

    int base_tasks = total_tasks / num_producers;
    int remainder = total_tasks % num_producers;
    int created_consumers = 0;
    int created_producers = 0;
    int spawn_error = 0;

    stats_mark_start(out_stats);

    for (int c = 0; c < num_consumers; c++) {
        c_args[c].consumer_index = c;
        c_args[c].work_iterations = work_iterations;
        c_args[c].verbose = verbose;
        c_args[c].queue = &queue;
        c_args[c].stats = out_stats;
        if (pthread_create(&consumers[c], NULL, consumer_run, &c_args[c]) != 0) {
            fprintf(stderr, "Erro ao criar thread Consumer-%d.\n", c + 1);
            spawn_error = 1;
            break;
        }
        created_consumers++;
    }

    if (!spawn_error) {
        for (int p = 0; p < num_producers; p++) {
            p_args[p].producer_index = p;
            p_args[p].num_producers = num_producers;
            p_args[p].tasks_to_produce = base_tasks + (p < remainder ? 1 : 0);
            p_args[p].queue = &queue;
            p_args[p].stats = out_stats;
            if (pthread_create(&producers[p], NULL, producer_run, &p_args[p]) != 0) {
                fprintf(stderr, "Erro ao criar thread Producer-%d.\n", p + 1);
                spawn_error = 1;
                break;
            }
            created_producers++;
        }
    }

    if (spawn_error) {
        task_queue_close(&queue);
    }

    for (int p = 0; p < created_producers; p++) {
        pthread_join(producers[p], NULL);
    }

    task_queue_close(&queue);

    for (int c = 0; c < created_consumers; c++) {
        pthread_join(consumers[c], NULL);
    }

    stats_mark_end(out_stats);

    if (!spawn_error && print_report) {
        stats_print_report(out_stats, title, num_producers, num_consumers, total_tasks, queue_capacity);
    }

    free(producers);
    free(consumers);
    free(p_args);
    free(c_args);
    task_queue_destroy(&queue);

    if (spawn_error) {
        stats_destroy(out_stats);
        return -1;
    }
    return 0;
}

static void run_all_scenarios(int total_tasks, int queue_capacity, int work_iterations) {
    int configs[4][2] = {
        {1, 1},
        {2, 1},
        {1, 2},
        {2, 2}
    };

    const char *names[4] = {
        "Cenario 1: 1 Produtor e 1 Consumidor",
        "Cenario 2: 2 Produtores e 1 Consumidor",
        "Cenario 3: 1 Produtor e 2 Consumidores",
        "Cenario 4: 2 Produtores e 2 Consumidores"
    };

    SystemStats results[4];

    for (int i = 0; i < 4; i++) {
        if (run_scenario(
                names[i],
                configs[i][0],
                configs[i][1],
                total_tasks,
                queue_capacity,
                work_iterations,
                0,
                1,
                &results[i]) != 0) {
            for (int j = 0; j < i; j++) {
                stats_destroy(&results[j]);
            }
            return;
        }
        printf("\n");
    }

    double baseline_ms = stats_elapsed_millis(&results[0]);

    printf("============================================================================\n");
    printf("RESUMO COMPARATIVO DOS 4 CENARIOS EM C (Tarefas=%d | Fila=%d | Work=%d)\n",
            total_tasks, queue_capacity, work_iterations);
    printf("----------------------------------------------------------------------------\n");
    printf("%-12s | %-10s | %-11s | %-10s | %-8s | %s\n",
            "Cenario", "Produzidas", "Processadas", "Tempo (ms)", "Speedup", "Por Consumidor");
    printf("----------------------------------------------------------------------------\n");

    for (int i = 0; i < 4; i++) {
        char label[16];
        snprintf(label, sizeof(label), "%dP / %dC", configs[i][0], configs[i][1]);
        double elapsed = stats_elapsed_millis(&results[i]);
        double speedup = elapsed > 0.0 ? baseline_ms / elapsed : 1.0;

        printf("%-12s | %-10d | %-11d | %-10.3f | %-7.2fx | ",
                label,
                results[i].total_produced,
                results[i].total_processed,
                elapsed,
                speedup);

        for (int c = 0; c < results[i].num_consumers; c++) {
            if (c > 0) {
                printf(", ");
            }
            printf("C%d=%d", c + 1, results[i].processed_by_consumer[c]);
        }
        printf("\n");
    }
    printf("============================================================================\n");

    for (int i = 0; i < 4; i++) {
        stats_destroy(&results[i]);
    }
}

static void print_usage(const char *prog) {
    printf("Utilizacao:\n");
    printf("  %s\n", prog);
    printf("  %s <produtores> <consumidores> <totalTarefas> <capacidadeFila> [--verbose] [--work <N>]\n", prog);
    printf("  %s --scenarios [totalTarefas] [capacidadeFila] [--work <N>]\n", prog);
    printf("  %s --race-demo [numThreads] [incrementosPorThread]\n", prog);
}

int main(int argc, char *argv[]) {
    if (argc == 1) {
        run_all_scenarios(10000, 20, 1);
        printf("\n");
        race_demo_run(4, 100000);
        return 0;
    }

    if (strcmp(argv[1], "--help") == 0 || strcmp(argv[1], "-h") == 0) {
        print_usage(argv[0]);
        return 0;
    }

    if (strcmp(argv[1], "--race-demo") == 0) {
        int threads = 4;
        int increments = 100000;
        if (argc >= 3 && parse_positive_int(argv[2], &threads) != 0) {
            fprintf(stderr, "Erro: numero de threads invalido ('%s').\n", argv[2]);
            return 1;
        }
        if (argc >= 4 && parse_positive_int(argv[3], &increments) != 0) {
            fprintf(stderr, "Erro: numero de incrementos invalido ('%s').\n", argv[3]);
            return 1;
        }
        race_demo_run(threads, increments);
        return 0;
    }

    if (strcmp(argv[1], "--scenarios") == 0) {
        int total_tasks = 10000;
        int capacity = 20;
        int work_iterations = 1;
        int idx = 2;

        if (idx < argc && strncmp(argv[idx], "--", 2) != 0) {
            if (parse_positive_int(argv[idx++], &total_tasks) != 0) {
                fprintf(stderr, "Erro: totalTarefas invalido.\n");
                return 1;
            }
        }
        if (idx < argc && strncmp(argv[idx], "--", 2) != 0) {
            if (parse_positive_int(argv[idx++], &capacity) != 0) {
                fprintf(stderr, "Erro: capacidadeFila invalida.\n");
                return 1;
            }
        }
        while (idx < argc) {
            if (strcmp(argv[idx], "--work") == 0 && idx + 1 < argc) {
                if (parse_positive_int(argv[idx + 1], &work_iterations) != 0) {
                    fprintf(stderr, "Erro: valor de --work invalido.\n");
                    return 1;
                }
                idx += 2;
            } else {
                fprintf(stderr, "Erro: opcao desconhecida '%s'.\n", argv[idx]);
                print_usage(argv[0]);
                return 1;
            }
        }

        run_all_scenarios(total_tasks, capacity, work_iterations);
        return 0;
    }

    if (argc < 5) {
        print_usage(argv[0]);
        return 1;
    }

    int num_producers = 0;
    int num_consumers = 0;
    int total_tasks = 0;
    int capacity = 0;
    int verbose = 0;
    int work_iterations = 1;

    if (parse_positive_int(argv[1], &num_producers) != 0
            || parse_positive_int(argv[2], &num_consumers) != 0
            || parse_positive_int(argv[3], &total_tasks) != 0
            || parse_positive_int(argv[4], &capacity) != 0) {
        fprintf(stderr, "Erro: todos os parametros numericos tem de ser inteiros positivos validos.\n");
        print_usage(argv[0]);
        return 1;
    }

    int idx = 5;
    while (idx < argc) {
        if (strcmp(argv[idx], "--verbose") == 0) {
            verbose = 1;
            idx++;
        } else if (strcmp(argv[idx], "--work") == 0 && idx + 1 < argc) {
            if (parse_positive_int(argv[idx + 1], &work_iterations) != 0) {
                fprintf(stderr, "Erro: valor de --work invalido.\n");
                return 1;
            }
            idx += 2;
        } else {
            fprintf(stderr, "Erro: opcao desconhecida '%s'.\n", argv[idx]);
            print_usage(argv[0]);
            return 1;
        }
    }

    SystemStats stats;
    if (run_scenario(
            "Execucao Personalizada",
            num_producers,
            num_consumers,
            total_tasks,
            capacity,
            work_iterations,
            verbose,
            1,
            &stats) == 0) {
        stats_destroy(&stats);
    }
    return 0;
}
