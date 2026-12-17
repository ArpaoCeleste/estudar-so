package worker;

import model.Task;
import queue.TaskQueue;
import stats.SystemStats;

public class Producer implements Runnable {
    private final int producerId;
    private final TaskQueue queue;
    private final SystemStats stats;
    private final int startValue;
    private final int endValue;

    public Producer(int producerId, TaskQueue queue, SystemStats stats, int startValue, int endValue) {
        if (queue == null || stats == null) {
            throw new IllegalArgumentException("A fila e as estatisticas nao podem ser nulas.");
        }
        //o intervalo tem de ser valido, senao o produtor nao produzia nada
        if (startValue < 1 || endValue < startValue) {
            throw new IllegalArgumentException("Intervalo de valores invalido: " + startValue + " a " + endValue);
        }
        this.producerId = producerId;
        this.queue = queue;
        this.stats = stats;
        this.startValue = startValue;
        this.endValue = endValue;
    }

    @Override
    public void run() {
        int producedCount = 0;
        try {
            //recebe o intervalo de valores que lhe compete produzir
            for (int val = startValue; val <= endValue; val++) {
                //o id e o value sao = (1 ate totalTasks) para dar certo com expectedChecksum
                Task task = new Task(val, val);
                
                //insere na fila, bloqueia automaticamente se estiver cheia
                queue.put(task);
                producedCount++;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Producer-" + producerId + " foi interrompido.");
        } finally {
            //regista o total produzido pela thread nas estatisticas
            stats.recordProducerSum(producedCount);
        }
    }
}