package stats;

public class SystemStats {
    private int totalProduced;
    private int totalProcessed;
    private long checksum;
    private long startTime;
    private long endTime;
    private final int[] totalConsumerTasks;

    public SystemStats(int numConsumers) {
        if (numConsumers <= 0) {
            throw new IllegalArgumentException("O numero de consumidores tem de ser maior que 0.");
        }
        this.totalConsumerTasks = new int[numConsumers];
    }

    public void timeStart() {
        this.startTime = System.nanoTime();
    }

    public void timeEnd() {
        this.endTime = System.nanoTime();
    }

    public double getTime() {
        if (endTime < startTime) {
            return 0.0;
        }
        return (endTime - startTime) / 1_000_000.0; //passa para milissegundos
    }

    public synchronized void recordProducerSum(int producedCount) {
        this.totalProduced += producedCount;
    }

    public synchronized void recordConsumerSummary(int consumerIndex, int processedCount, long partialChecksum) {
        if (consumerIndex < 0 || consumerIndex >= totalConsumerTasks.length) {
            throw new IllegalArgumentException("Indice de consumidor invalido: " + consumerIndex);
        }
        this.totalProcessed += processedCount;
        this.totalConsumerTasks[consumerIndex] += processedCount;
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
        if (consumerIndex < 0 || consumerIndex >= totalConsumerTasks.length) {
            throw new IllegalArgumentException("Indice de consumidor invalido: " + consumerIndex);
        }
        return totalConsumerTasks[consumerIndex];
    }

    public int getNumConsumers() {
        return totalConsumerTasks.length;
    }

    public synchronized long getChecksum() {
        return checksum;
    }

    //calcula a soma esperada dos quadrados (1^2 + 2^2 + ... + n^2) para validar no fim
    public static long expectedChecksum(int totalTasks) {
        if (totalTasks < 0) {
            throw new IllegalArgumentException("O total de tarefas nao pode ser negativo.");
        }
        long sum = 0;
        for (int i = 1; i <= totalTasks; i++) {
            sum += (long) i * i;
        }
        return sum;
    }

    //mostra o resumo final das tarefas e do tempo de execucao
    public synchronized void printReport(String title, int expectedTasks) {
        boolean ok = (totalProduced == expectedTasks)
                && (totalProcessed == expectedTasks)
                && (checksum == expectedChecksum(expectedTasks));
        System.out.println("=== " + title + " ===");
        System.out.println("Produzidas: " + totalProduced + " / " + expectedTasks);
        System.out.println("Processadas: " + totalProcessed + " / " + expectedTasks);
        for (int i = 0; i < totalConsumerTasks.length; i++) {
            System.out.println("  Consumer-" + (i + 1) + ": " + totalConsumerTasks[i]);
        }
        System.out.println("Consistente: " + ok);
        System.out.printf("Tempo: %.3f ms%n", getTime());
    }
}
