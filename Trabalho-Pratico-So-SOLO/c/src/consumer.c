#define __USE_MINGW_ANSI_STDIO 1

#include <stdio.h>
#include "consumer.h"

void *consumer_run(void *arg) {
    ConsumerArgs *args = (ConsumerArgs *)arg;
    int local_processed = 0;
    uint64_t local_checksum = 0ULL;
    Task task;

    while (task_queue_pop(args->queue, &task)) {
        uint64_t result = task_process(&task, args->work_iterations);
        local_processed++;
        local_checksum += result;
        if (args->verbose) {
            printf("[Consumer-%d] Tarefa #%d (valor=%d) -> quadrado=%llu\n",
                    args->consumer_index + 1,
                    task.id,
                    task.value,
                    (unsigned long long)result);
        }
    }

    stats_record_consumer_summary(args->stats, args->consumer_index, local_processed, local_checksum);
    return NULL;
}
