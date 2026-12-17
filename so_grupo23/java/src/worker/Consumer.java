package worker;

import model.Task;
import queue.TaskQueue;
import stats.SystemStats;

public class Consumer implements Runnable {
    //tarefa que sinaliza ao consumidor que nao ha mais trabalho
    public static final Task POISON_PILL = new Task(-1, 0);

    private final int consumerIndex; 
    //indice 0-based (0 para Consumer-1, 1 para Consumer-2, etc.)
    private final TaskQueue queue;
    private final SystemStats stats;
    private final boolean testRaceCondition;
    private final boolean mostrarResultados;

    public Consumer(int consumerIndex, TaskQueue queue, SystemStats stats) {
        this(consumerIndex, queue, stats, false, false);
    }

    //construtor que permitir testar a race condition
    public Consumer(int consumerIndex, TaskQueue queue, SystemStats stats, boolean testRaceCondition) {
        this(consumerIndex, queue, stats, testRaceCondition, false);
    }

    //construtor completo com opcao para mostrar cada resultado no ecra
    public Consumer(int consumerIndex, TaskQueue queue, SystemStats stats, boolean testRaceCondition, boolean mostrarResultados) {
        if (queue == null || stats == null) {
            throw new IllegalArgumentException("A fila e as estatisticas nao podem ser nulas.");
        }
        if (consumerIndex < 0 || consumerIndex >= stats.getNumConsumers()) {
            throw new IllegalArgumentException("Indice de consumidor invalido: " + consumerIndex);
        }
        this.consumerIndex = consumerIndex;
        this.queue = queue;
        this.stats = stats;
        this.testRaceCondition = testRaceCondition;
        this.mostrarResultados = mostrarResultados;
    }

    @Override
    public void run() {
        int processedCount = 0;
        long partialChecksum = 0;

        try {
            while (true) {
                //retira uma tarefa da fila (bloqueia automaticamente se estiver vazia)
                Task task = queue.take();

                //verifica se e o sinal de terminacao (Poison Pill)
                if (task == POISON_PILL) {
                    break;
                }

                //processa a tarefa (calcula o quadrado do valor)
                long result = task.process();

                if (mostrarResultados) {
                    System.out.println("[Consumer-" + (consumerIndex + 1) + "] Tarefa #" + task.getId()
                            + " (valor=" + task.getValue() + ") -> " + result);
                }

                //acumula os resultados localmente
                processedCount++;
                partialChecksum += result;

                //faz apenas se estiverem a correr o teste especifico da Race Condition
                if (testRaceCondition) {
                    stats.incrementProcessedUnsafe();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Consumer-" + (consumerIndex + 1) + " foi interrompido.");
        } finally {
            //se nao estiver no modo race condition, atualiza tudo de forma segura e sincronizada
            if (!testRaceCondition) {
                stats.recordConsumerSummary(consumerIndex, processedCount, partialChecksum);
            }
        }
    }
}