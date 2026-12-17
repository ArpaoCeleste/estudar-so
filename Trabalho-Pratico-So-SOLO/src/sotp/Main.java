package sotp;

import java.util.Locale;
import sotp.demo.RaceConditionDemo;
import sotp.queue.TaskQueue;
import sotp.stats.SystemStats;
import sotp.worker.Consumer;
import sotp.worker.Producer;

public class Main {

    public static SystemStats runScenario(
            String title,
            int numProducers,
            int numConsumers,
            int totalTasks,
            int queueCapacity,
            int workIterations,
            boolean verbose,
            boolean printReport) {

        TaskQueue queue = new TaskQueue(queueCapacity);
        SystemStats stats = new SystemStats(numConsumers);

        Thread[] producers = new Thread[numProducers];
        Thread[] consumers = new Thread[numConsumers];

        int baseTasks = totalTasks / numProducers;
        int remainder = totalTasks % numProducers;

        stats.markStart();

        for (int c = 0; c < numConsumers; c++) {
            Consumer consumerTask = new Consumer(c, workIterations, verbose, queue, stats);
            consumers[c] = new Thread(consumerTask, "Consumer-" + (c + 1));
            consumers[c].start();
        }

        for (int p = 0; p < numProducers; p++) {
            int tasksForProducer = baseTasks + (p < remainder ? 1 : 0);
            Producer producerTask = new Producer(p, numProducers, tasksForProducer, queue, stats);
            producers[p] = new Thread(producerTask, "Producer-" + (p + 1));
            producers[p].start();
        }

        for (Thread producer : producers) {
            try {
                producer.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        queue.close();

        for (Thread consumer : consumers) {
            try {
                consumer.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        stats.markEnd();

        if (printReport) {
            stats.printReport(title, numProducers, numConsumers, totalTasks, queueCapacity);
        }

        return stats;
    }

    public static void runAllScenarios(int totalTasks, int queueCapacity, int workIterations) {
        runScenario("Warmup", 2, 2, Math.min(totalTasks, 2000), queueCapacity, workIterations, false, false);

        int[][] configs = {
            {1, 1},
            {2, 1},
            {1, 2},
            {2, 2}
        };

        String[] names = {
            "Cenario 1: 1 Produtor e 1 Consumidor",
            "Cenario 2: 2 Produtores e 1 Consumidor",
            "Cenario 3: 1 Produtor e 2 Consumidores",
            "Cenario 4: 2 Produtores e 2 Consumidores"
        };

        SystemStats[] results = new SystemStats[configs.length];

        for (int i = 0; i < configs.length; i++) {
            results[i] = runScenario(
                    names[i],
                    configs[i][0],
                    configs[i][1],
                    totalTasks,
                    queueCapacity,
                    workIterations,
                    false,
                    true);
            System.out.println();
        }

        double baselineMs = results[0].getElapsedMillis();

        System.out.println("============================================================================");
        System.out.printf("RESUMO COMPARATIVO DOS 4 CENARIOS (Tarefas=%d | Fila=%d | Work=%d)%n",
                totalTasks, queueCapacity, workIterations);
        System.out.println("----------------------------------------------------------------------------");
        System.out.printf("%-12s | %-10s | %-11s | %-10s | %-8s | %s%n",
                "Cenario", "Produzidas", "Processadas", "Tempo (ms)", "Speedup", "Por Consumidor");
        System.out.println("----------------------------------------------------------------------------");

        for (int i = 0; i < configs.length; i++) {
            String label = configs[i][0] + "P / " + configs[i][1] + "C";
            double elapsed = results[i].getElapsedMillis();
            double speedup = elapsed > 0.0 ? baselineMs / elapsed : 1.0;

            StringBuilder dist = new StringBuilder();
            for (int c = 0; c < results[i].getNumConsumers(); c++) {
                if (c > 0) {
                    dist.append(", ");
                }
                dist.append("C").append(c + 1).append("=").append(results[i].getProcessedByConsumer(c));
            }

            System.out.printf(Locale.US, "%-12s | %-10d | %-11d | %-10.3f | %-7.2fx | %s%n",
                    label,
                    results[i].getTotalProduced(),
                    results[i].getTotalProcessed(),
                    elapsed,
                    speedup,
                    dist.toString());
        }
        System.out.println("============================================================================");
    }

    private static void printUsage() {
        System.out.println("Utilizacao:");
        System.out.println("  java -cp bin sotp.Main");
        System.out.println("  java -cp bin sotp.Main <produtores> <consumidores> <totalTarefas> <capacidadeFila> [--verbose] [--work <N>]");
        System.out.println("  java -cp bin sotp.Main --scenarios [totalTarefas] [capacidadeFila] [--work <N>]");
        System.out.println("  java -cp bin sotp.Main --race-demo [numThreads] [incrementosPorThread]");
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            runAllScenarios(10_000, 20, 1);
            System.out.println();
            RaceConditionDemo.runDemo(4, 100_000);
            return;
        }

        if ("--help".equals(args[0]) || "-h".equals(args[0])) {
            printUsage();
            return;
        }

        try {
            if ("--race-demo".equals(args[0])) {
                int threads = args.length >= 2 ? Integer.parseInt(args[1]) : 4;
                int increments = args.length >= 3 ? Integer.parseInt(args[2]) : 100_000;
                if (threads <= 0 || increments <= 0) {
                    throw new IllegalArgumentException("Os parametros da demonstracao tem de ser positivos.");
                }
                RaceConditionDemo.runDemo(threads, increments);
                return;
            }

            if ("--scenarios".equals(args[0])) {
                int totalTasks = 10_000;
                int capacity = 20;
                int workIterations = 1;
                int idx = 1;

                if (idx < args.length && !args[idx].startsWith("--")) {
                    totalTasks = Integer.parseInt(args[idx++]);
                }
                if (idx < args.length && !args[idx].startsWith("--")) {
                    capacity = Integer.parseInt(args[idx++]);
                }
                while (idx < args.length) {
                    if ("--work".equals(args[idx]) && idx + 1 < args.length) {
                        workIterations = Integer.parseInt(args[idx + 1]);
                        idx += 2;
                    } else {
                        throw new IllegalArgumentException("Opcao desconhecida: " + args[idx]);
                    }
                }

                if (totalTasks <= 0 || capacity <= 0 || workIterations <= 0) {
                    throw new IllegalArgumentException("Os parametros dos cenarios tem de ser positivos.");
                }
                runAllScenarios(totalTasks, capacity, workIterations);
                return;
            }

            if (args.length < 4) {
                printUsage();
                System.exit(1);
            }

            int numProducers = Integer.parseInt(args[0]);
            int numConsumers = Integer.parseInt(args[1]);
            int totalTasks = Integer.parseInt(args[2]);
            int capacity = Integer.parseInt(args[3]);
            boolean verbose = false;
            int workIterations = 1;

            int idx = 4;
            while (idx < args.length) {
                if ("--verbose".equals(args[idx])) {
                    verbose = true;
                    idx++;
                } else if ("--work".equals(args[idx]) && idx + 1 < args.length) {
                    workIterations = Integer.parseInt(args[idx + 1]);
                    idx += 2;
                } else {
                    throw new IllegalArgumentException("Opcao desconhecida: " + args[idx]);
                }
            }

            if (numProducers <= 0 || numConsumers <= 0 || totalTasks <= 0 || capacity <= 0 || workIterations <= 0) {
                throw new IllegalArgumentException("Todos os parametros numericos tem de ser positivos.");
            }

            runScenario(
                    "Execucao Personalizada",
                    numProducers,
                    numConsumers,
                    totalTasks,
                    capacity,
                    workIterations,
                    verbose,
                    true);

        } catch (NumberFormatException e) {
            System.err.println("Erro: formato numerico invalido (" + e.getMessage() + ").");
            printUsage();
            System.exit(1);
        } catch (IllegalArgumentException e) {
            System.err.println("Erro: " + e.getMessage());
            printUsage();
            System.exit(1);
        }
    }
}
