CC = gcc
CFLAGS = -Wall -Wextra -O2 -pthread -Iinclude
LDFLAGS = -pthread
SRCS = src/task.c src/task_queue.c src/system_stats.c src/producer.c src/consumer.c src/race_demo.c src/main.c
TARGET = bin/so_tp

all: $(TARGET)

$(TARGET): $(SRCS)
	mkdir -p bin
	$(CC) $(CFLAGS) $(SRCS) -o $(TARGET) $(LDFLAGS)

clean:
	rm -rf bin
