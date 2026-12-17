#include "task.h"

Task task_create(int id, int value) {
    Task t;
    t.id = id;
    t.value = value;
    return t;
}

uint64_t task_process(const Task *task, int work_iterations) {
    uint64_t val = (uint64_t)(uint32_t)task->value;
    uint64_t square = val * val;
    if (work_iterations <= 1) {
        return square;
    }
    uint64_t spin = square;
    for (int i = 1; i < work_iterations; i++) {
        spin = (spin * 31ULL + val) ^ (spin >> 16);
    }
    return spin == (1ULL << 63) ? (square ^ 1ULL) : square;
}
