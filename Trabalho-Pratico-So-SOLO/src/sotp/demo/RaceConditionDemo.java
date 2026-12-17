package sotp.demo;

import java.util.Locale;
import sotp.stats.SystemStats;

public class RaceConditionDemo {

    private static SystemStats executeCounterTest(int numThreads, int incrementsPerThread, boolean safe) {
        SystemStats stats = new SystemStats(numThreads);
        Thread[] threads = new Thread[numThreads];

        stats.markStart();
        for (int i = 0; i < numThreads; i++) {
            Runnable worker = () -> {
                for (int j = 0; j < incrementsPerThread; j++) {
                    if (safe) {
                        stats.incrementProcessedSafe();
                    } else {
                        stats.incrementProcessedUnsafe();
                    }
                }
            };
            threads[i] = new Thread(worker, "Worker-" + (i + 1));
            threads[i].start();
        }

        for (Thread thread : threads) {
            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        stats.markEnd();
        return stats;
    }

    public static void runDemo(int numThreads, int incrementsPerThread) {
        int expected = numThreads * incrementsPerThread;

        SystemStats unsafeStats = executeCounterTest(numThreads, incrementsPerThread, false);
        int unsafeResult = unsafeStats.getTotalProcessed();
        int lostUpdates = expected - unsafeResult;

        SystemStats safeStats = executeCounterTest(numThreads, incrementsPerThread, true);
        int safeResult = safeStats.getTotalProcessed();

        System.out.println("============================================================");
        System.out.println("DEMONSTRACAO DE RACE CONDITION (SITUACAO DE COMPETICAO)");
        System.out.println("Variavel partilhada: SystemStats.totalProcessed");
        System.out.printf("Threads: %d | Incrementos por thread: %d | Esperado: %d%n",
                numThreads, incrementsPerThread, expected);
        System.out.println("------------------------------------------------------------");
        System.out.printf(Locale.US,
                "1) SEM sincronizacao  : obtido = %d | perdidos = %d | tempo = %.3f ms%n",
                unsafeResult, lostUpdates, unsafeStats.getElapsedMillis());
        System.out.printf(Locale.US,
                "2) COM synchronized   : obtido = %d | perdidos = %d | tempo = %.3f ms%n",
                safeResult, expected - safeResult, safeStats.getElapsedMillis());
        System.out.println("============================================================");
    }
}
