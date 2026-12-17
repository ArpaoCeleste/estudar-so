#ifndef CONSUMER_H
#define CONSUMER_H

#include "task_queue.h"
#include "system_stats.h"

typedef struct {
    int consumer_index;
    int work_iterations;
    int verbose;
    TaskQueue *queue;
    SystemStats *stats;
} ConsumerArgs;

void *consumer_run(void *arg);

#endif
