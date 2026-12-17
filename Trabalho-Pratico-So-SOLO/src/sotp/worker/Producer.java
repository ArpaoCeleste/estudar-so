package sotp.worker;

import sotp.model.Task;
import sotp.queue.TaskQueue;
import sotp.stats.SystemStats;

public class Producer implements Runnable {
    private final int producerIndex;
    private final int numProducers;
    private final int tasksToProduce;
    private final TaskQueue queue;
    private final SystemStats stats;

    public Producer(int producerIndex, int numProducers, int tasksToProduce, TaskQueue queue, SystemStats stats) {
        this.producerIndex = producerIndex;
        this.numProducers = numProducers;
        this.tasksToProduce = tasksToProduce;
        this.queue = queue;
        this.stats = stats;
    }

    @Override
    public void run() {
        int localProduced = 0;
        try {
            for (int i = 0; i < tasksToProduce; i++) {
                int taskId = producerIndex + 1 + (i * numProducers);
                Task task = new Task(taskId, taskId);
                queue.put(task);
                localProduced++;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            stats.recordProducerSummary(localProduced);
        }
    }
}
