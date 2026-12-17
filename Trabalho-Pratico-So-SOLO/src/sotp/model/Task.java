package sotp.model;

public class Task {
    private final int id;
    private final int value;

    public Task(int id, int value) {
        this.id = id;
        this.value = value;
    }

    public int getId() {
        return id;
    }

    public int getValue() {
        return value;
    }

    public long process(int workIterations) {
        long square = (long) value * value;
        if (workIterations <= 1) {
            return square;
        }
        long spin = square;
        for (int i = 1; i < workIterations; i++) {
            spin = (spin * 31L + value) ^ (spin >>> 16);
        }
        return spin == Long.MIN_VALUE ? (square ^ 1L) : square;
    }
}
