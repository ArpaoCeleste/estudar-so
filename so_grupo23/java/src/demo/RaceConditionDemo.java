package demo;

import java.util.concurrent.Semaphore;
import stats.SystemStats;

//testa a race condition no totalProcessed e compara sem sincronizacao, com synchronized e com Semaphore(1)
public class RaceConditionDemo {

    public static final int DEFAULT_NUM_THREADS = 4;
    public static final int DEFAULT_INCREMENTS_PER_THREAD = 250_000;
    private static final int MAX_THREADS = 100;

    private static class UnsafeIncrementWorker implements Runnable {
        private final SystemStats stats;
        private final int increments;

        public UnsafeIncrementWorker(SystemStats stats, int increments) {
            this.stats = stats;
            this.increments = increments;
        }

        @Override
        public void run() {
            for (int i = 0; i < increments; i++) {
                stats.incrementProcessedUnsafe();
            }
        }
    }

    private static class SynchronizedIncrementWorker implements Runnable {
        private final SystemStats stats;
        private final int increments;

        public SynchronizedIncrementWorker(SystemStats stats, int increments) {
            this.stats = stats;
            this.increments = increments;
        }

        @Override
        public void run() {
            for (int i = 0; i < increments; i++) {
                stats.incrementProcessedSafe();
            }
        }
    }

    private static class SemaphoreIncrementWorker implements Runnable {
        private final SystemStats stats;
        private final int increments;
        private final Semaphore mutex;

        public SemaphoreIncrementWorker(SystemStats stats, int increments, Semaphore mutex) {
            this.stats = stats;
            this.increments = increments;
            this.mutex = mutex;
        }

        @Override
        public void run() {
            for (int i = 0; i < increments; i++) {
                try {
                    mutex.acquire();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                try {
                    stats.incrementProcessedUnsafe();
                } finally {
                    mutex.release();
                }
            }
        }
    }

    //corre o teste com os valores por defeito
    public static void run() {
        run(DEFAULT_NUM_THREADS, DEFAULT_INCREMENTS_PER_THREAD);
    }

    //corre os 3 testes (sem sincronizacao, synchronized e Semaphore) com os valores recebidos
    public static void run(int numThreads, int incrementsPerThread) {
        if (numThreads < 2 || numThreads > MAX_THREADS) {
            throw new IllegalArgumentException("O numero de threads tem de estar entre 2 e " + MAX_THREADS + ".");
        }
        if (incrementsPerThread <= 0) {
            throw new IllegalArgumentException("O numero de incrementos por thread tem de ser maior que 0.");
        }
        long expectedLong = (long) numThreads * incrementsPerThread;
        if (expectedLong > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("O total esperado excede Integer.MAX_VALUE.");
        }

        int expectedTotal = (int) expectedLong;

        System.out.println();
        System.out.println("Demonstracao de Race Condition");
        System.out.println("Threads: " + numThreads + " | Incrementos por thread: " + incrementsPerThread + " | Esperado: " + expectedTotal);
        System.out.println();

        // Teste 1: Sem sincronizacao (race condition)
        SystemStats unsafeStats = new SystemStats(1);
        Thread[] unsafeThreads = new Thread[numThreads];
        for (int i = 0; i < numThreads; i++) {
            unsafeThreads[i] = new Thread(
                new UnsafeIncrementWorker(unsafeStats, incrementsPerThread),
                "UnsafeWorker-" + (i + 1)
            );
        }
        executeTest("Teste 1 - Sem sincronizacao", unsafeStats, unsafeThreads, expectedTotal);

        // Teste 2: Com synchronized (monitor do objeto SystemStats)
        SystemStats syncStats = new SystemStats(1);
        Thread[] syncThreads = new Thread[numThreads];
        for (int i = 0; i < numThreads; i++) {
            syncThreads[i] = new Thread(
                new SynchronizedIncrementWorker(syncStats, incrementsPerThread),
                "SyncWorker-" + (i + 1)
            );
        }
        executeTest("Teste 2 - Com synchronized", syncStats, syncThreads, expectedTotal);

        // Teste 3: Com Semaphore(1) (semaforo binario)
        SystemStats semStats = new SystemStats(1);
        Semaphore mutex = new Semaphore(1);
        Thread[] semThreads = new Thread[numThreads];
        for (int i = 0; i < numThreads; i++) {
            semThreads[i] = new Thread(
                new SemaphoreIncrementWorker(semStats, incrementsPerThread, mutex),
                "SemaphoreWorker-" + (i + 1)
            );
        }
        executeTest("Teste 3 - Com Semaphore(1)", semStats, semThreads, expectedTotal);
    }

    private static void executeTest(String title, SystemStats stats, Thread[] threads, int expectedTotal) {
        stats.timeStart();
        startAndJoinAll(threads);
        stats.timeEnd();

        int actual = stats.getTotalProcessed();
        int lost = expectedTotal - actual;
        double elapsedMs = stats.getTime();
        boolean consistent = (actual == expectedTotal);

        System.out.println(title);
        System.out.println("Esperado: " + expectedTotal);
        System.out.println("Obtido: " + actual + " (perdidos: " + lost + ")");
        System.out.println("Consistente: " + consistent);
        System.out.printf("Tempo: %.3f ms%n", elapsedMs);
        System.out.println();
    }

    private static void startAndJoinAll(Thread[] threads) {
        for (int i = 0; i < threads.length; i++) {
            threads[i].start();
        }
        for (int i = 0; i < threads.length; i++) {
            try {
                threads[i].join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                for (int j = i; j < threads.length; j++) {
                    threads[j].interrupt();
                }
                return;
            }
        }
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            run();
            return;
        }

        if (args.length == 2) {
            try {
                int numThreads = Integer.parseInt(args[0]);
                int incrementsPerThread = Integer.parseInt(args[1]);
                run(numThreads, incrementsPerThread);
            } catch (NumberFormatException e) {
                System.err.println("Erro: os argumentos devem ser numeros inteiros.");
                printUsage();
            } catch (IllegalArgumentException e) {
                System.err.println("Erro: " + e.getMessage());
                printUsage();
            }
            return;
        }

        System.err.println("Erro: numero invalido de argumentos.");
        printUsage();
    }

    private static void printUsage() {
        System.err.println("Modo de uso: java -cp java/bin demo.RaceConditionDemo [numThreads incrementosPorThread]");
    }
}
