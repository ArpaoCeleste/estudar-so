#ifndef TASK_QUEUE_H
#define TASK_QUEUE_H

#include <pthread.h>
#include <semaphore.h>
#include "task.h"

typedef struct {
    Task *buffer;
    int capacity;
    int head;
    int tail;
    int count;
    int closed;
    pthread_mutex_t mutex;
    sem_t empty_slots;
    sem_t full_slots;
} TaskQueue;

int task_queue_init(TaskQueue *queue, int capacity);
int task_queue_push(TaskQueue *queue, Task task);
int task_queue_pop(TaskQueue *queue, Task *out_task);
void task_queue_close(TaskQueue *queue);
void task_queue_destroy(TaskQueue *queue);

#endif
