#ifndef PRODUCER_H
#define PRODUCER_H

#include "task_queue.h"
#include "system_stats.h"

typedef struct {
    int producer_index;
    int num_producers;
    int tasks_to_produce;
    TaskQueue *queue;
    SystemStats *stats;
} ProducerArgs;

void *producer_run(void *arg);

#endif
