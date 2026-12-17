package sotp.worker;

import sotp.model.Task;
import sotp.queue.TaskQueue;
import sotp.stats.SystemStats;

public class Consumer implements Runnable {
    private final int consumerIndex;
    private final int workIterations;
    private final boolean verbose;
    private final TaskQueue queue;
    private final SystemStats stats;

    public Consumer(int consumerIndex, int workIterations, boolean verbose, TaskQueue queue, SystemStats stats) {
        this.consumerIndex = consumerIndex;
        this.workIterations = workIterations;
        this.verbose = verbose;
        this.queue = queue;
        this.stats = stats;
    }

    @Override
    public void run() {
        int localProcessed = 0;
        long localChecksum = 0L;
        try {
            while (true) {
                Task task = queue.take();
                if (task == null) {
                    break;
                }
                long result = task.process(workIterations);
                localProcessed++;
                localChecksum += result;
                if (verbose) {
                    System.out.printf("[%s] Tarefa #%d (valor=%d) -> quadrado=%d%n",
                            Thread.currentThread().getName(), task.getId(), task.getValue(), result);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            stats.recordConsumerSummary(consumerIndex, localProcessed, localChecksum);
        }
    }
}
