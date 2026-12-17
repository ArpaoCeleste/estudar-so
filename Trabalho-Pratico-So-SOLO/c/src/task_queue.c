#include <stdlib.h>
#include <errno.h>
#include "task_queue.h"

static int sem_wait_safe(sem_t *sem) {
    while (sem_wait(sem) == -1) {
        if (errno != EINTR) {
            return -1;
        }
    }
    return 0;
}

int task_queue_init(TaskQueue *queue, int capacity) {
    if (queue == NULL || capacity <= 0) {
        return -1;
    }
    queue->buffer = (Task *)malloc((size_t)capacity * sizeof(Task));
    if (queue->buffer == NULL) {
        return -1;
    }
    queue->capacity = capacity;
    queue->head = 0;
    queue->tail = 0;
    queue->count = 0;
    queue->closed = 0;

    if (pthread_mutex_init(&queue->mutex, NULL) != 0) {
        free(queue->buffer);
        queue->buffer = NULL;
        return -1;
    }
    if (sem_init(&queue->empty_slots, 0, (unsigned int)capacity) != 0) {
        pthread_mutex_destroy(&queue->mutex);
        free(queue->buffer);
        queue->buffer = NULL;
        return -1;
    }
    if (sem_init(&queue->full_slots, 0, 0U) != 0) {
        sem_destroy(&queue->empty_slots);
        pthread_mutex_destroy(&queue->mutex);
        free(queue->buffer);
        queue->buffer = NULL;
        return -1;
    }
    return 0;
}

int task_queue_push(TaskQueue *queue, Task task) {
    if (sem_wait_safe(&queue->empty_slots) != 0) {
        return -1;
    }
    pthread_mutex_lock(&queue->mutex);
    if (queue->closed) {
        pthread_mutex_unlock(&queue->mutex);
        sem_post(&queue->empty_slots);
        return -1;
    }
    queue->buffer[queue->tail] = task;
    queue->tail = (queue->tail + 1) % queue->capacity;
    queue->count++;
    pthread_mutex_unlock(&queue->mutex);
    sem_post(&queue->full_slots);
    return 0;
}

int task_queue_pop(TaskQueue *queue, Task *out_task) {
    if (sem_wait_safe(&queue->full_slots) != 0) {
        return 0;
    }
    pthread_mutex_lock(&queue->mutex);
    if (queue->count == 0 && queue->closed) {
        pthread_mutex_unlock(&queue->mutex);
        sem_post(&queue->full_slots);
        return 0;
    }
    *out_task = queue->buffer[queue->head];
    queue->head = (queue->head + 1) % queue->capacity;
    queue->count--;
    pthread_mutex_unlock(&queue->mutex);
    sem_post(&queue->empty_slots);
    return 1;
}

void task_queue_close(TaskQueue *queue) {
    int should_post = 0;
    pthread_mutex_lock(&queue->mutex);
    if (!queue->closed) {
        queue->closed = 1;
        should_post = 1;
    }
    pthread_mutex_unlock(&queue->mutex);
    if (should_post) {
        sem_post(&queue->full_slots);
    }
}

void task_queue_destroy(TaskQueue *queue) {
    if (queue == NULL) {
        return;
    }
    sem_destroy(&queue->full_slots);
    sem_destroy(&queue->empty_slots);
    pthread_mutex_destroy(&queue->mutex);
    free(queue->buffer);
    queue->buffer = NULL;
}
