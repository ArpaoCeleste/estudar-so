#include <stddef.h>
#include "producer.h"

void *producer_run(void *arg) {
    ProducerArgs *args = (ProducerArgs *)arg;
    int local_produced = 0;

    for (int i = 0; i < args->tasks_to_produce; i++) {
        int task_id = args->producer_index + 1 + (i * args->num_producers);
        Task task = task_create(task_id, task_id);
        if (task_queue_push(args->queue, task) != 0) {
            break;
        }
        local_produced++;
    }

    stats_record_producer_summary(args->stats, local_produced);
    return NULL;
}
