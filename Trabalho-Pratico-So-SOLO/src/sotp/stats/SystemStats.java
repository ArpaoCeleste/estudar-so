package sotp.stats;

import java.math.BigInteger;
import java.util.Locale;

public class SystemStats {
    private int totalProduced;
    private int totalProcessed;
    private final int[] processedByConsumer;
    private long checksum;
    private long startTimeNanos;
    private long endTimeNanos;

    public SystemStats(int numConsumers) {
        if (numConsumers <= 0) {
            throw new IllegalArgumentException("O numero de consumidores tem de ser positivo.");
        }
        this.processedByConsumer = new int[numConsumers];
    }

    public void markStart() {
        this.startTimeNanos = System.nanoTime();
    }

    public void markEnd() {
        this.endTimeNanos = System.nanoTime();
    }

    public synchronized void recordProducerSummary(int producedCount) {
        this.totalProduced += producedCount;
    }

    public synchronized void recordConsumerSummary(int consumerIndex, int processedCount, long partialChecksum) {
        this.totalProcessed += processedCount;
        this.processedByConsumer[consumerIndex] += processedCount;
        this.checksum += partialChecksum;
    }

    public void incrementProcessedUnsafe() {
        this.totalProcessed++;
    }

    public synchronized void incrementProcessedSafe() {
        this.totalProcessed++;
    }

    public synchronized int getTotalProduced() {
        return totalProduced;
    }

    public synchronized int getTotalProcessed() {
        return totalProcessed;
    }

    public synchronized int getProcessedByConsumer(int consumerIndex) {
        return processedByConsumer[consumerIndex];
    }

    public int getNumConsumers() {
        return processedByConsumer.length;
    }

    public synchronized long getChecksum() {
        return checksum;
    }

    public double getElapsedMillis() {
        return (endTimeNanos - startTimeNanos) / 1_000_000.0;
    }

    public static long expectedSquaresChecksum(int totalTasks) {
        BigInteger n = BigInteger.valueOf(totalTasks);
        BigInteger nPlusOne = BigInteger.valueOf(totalTasks + 1L);
        BigInteger twoNPlusOne = BigInteger.valueOf(2L * totalTasks + 1L);
        return n.multiply(nPlusOne).multiply(twoNPlusOne).divide(BigInteger.valueOf(6L)).longValue();
    }

    public synchronized void printReport(String title, int numProducers, int numConsumers, int expectedTasks, int queueCapacity) {
        long expectedSum = expectedSquaresChecksum(expectedTasks);
        boolean consistent = (totalProduced == expectedTasks)
                && (totalProcessed == expectedTasks)
                && (checksum == expectedSum);

        System.out.println("============================================================");
        System.out.println(title);
        System.out.println("------------------------------------------------------------");
        System.out.printf("Configuracao       : %d Produtor(es) | %d Consumidor(es) | Fila=%d%n",
                numProducers, numConsumers, queueCapacity);
        System.out.printf("Tarefas produzidas : %d (esperado: %d)%n", totalProduced, expectedTasks);
        System.out.printf("Tarefas processadas: %d (esperado: %d)%n", totalProcessed, expectedTasks);
        for (int i = 0; i < processedByConsumer.length; i++) {
            double pct = totalProcessed > 0 ? (processedByConsumer[i] * 100.0) / totalProcessed : 0.0;
            System.out.printf(Locale.US, "  - Consumer-%d     : %d tarefas (%.1f%%)%n",
                    i + 1, processedByConsumer[i], pct);
        }
        System.out.printf("Checksum quadrados : %d (consistente: %s)%n",
                checksum, consistent ? "SIM" : "NAO");
        System.out.printf(Locale.US, "Tempo de execucao  : %.3f ms%n", getElapsedMillis());
        System.out.println("============================================================");
    }
}
