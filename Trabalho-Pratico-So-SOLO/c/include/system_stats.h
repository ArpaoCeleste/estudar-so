#ifndef SYSTEM_STATS_H
#define SYSTEM_STATS_H

#include <stdint.h>
#include <pthread.h>

typedef struct {
    int total_produced;
    int total_processed;
    int num_consumers;
    int *processed_by_consumer;
    uint64_t checksum;
    double start_time_ms;
    double end_time_ms;
    pthread_mutex_t mutex;
} SystemStats;

int stats_init(SystemStats *stats, int num_consumers);
void stats_mark_start(SystemStats *stats);
void stats_mark_end(SystemStats *stats);
void stats_record_producer_summary(SystemStats *stats, int produced_count);
void stats_record_consumer_summary(SystemStats *stats, int consumer_index, int processed_count, uint64_t partial_checksum);
void stats_increment_processed_unsafe(SystemStats *stats);
void stats_increment_processed_safe(SystemStats *stats);
double stats_elapsed_millis(const SystemStats *stats);
uint64_t stats_expected_squares_checksum(int total_tasks);
void stats_print_report(const SystemStats *stats, const char *title, int num_producers, int num_consumers, int expected_tasks, int queue_capacity);
void stats_destroy(SystemStats *stats);

#endif
