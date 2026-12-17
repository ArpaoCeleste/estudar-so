#ifndef TASK_H
#define TASK_H

#include <stdint.h>

typedef struct {
    int id;
    int value;
} Task;

Task task_create(int id, int value);
uint64_t task_process(const Task *task, int work_iterations);

#endif
