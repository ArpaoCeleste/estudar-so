package sotp.queue;

import java.util.concurrent.Semaphore;
import sotp.model.Task;

public class TaskQueue {
    private final Task[] buffer;
    private final int capacity;
    private int head;
    private int tail;
    private int count;
    private boolean closed;
    private final Semaphore emptySlots;
    private final Semaphore fullSlots;

    public TaskQueue(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("A capacidade da fila tem de ser positiva.");
        }
        this.capacity = capacity;
        this.buffer = new Task[capacity];
        this.head = 0;
        this.tail = 0;
        this.count = 0;
        this.closed = false;
        this.emptySlots = new Semaphore(capacity);
        this.fullSlots = new Semaphore(0);
    }

    public void put(Task task) throws InterruptedException {
        emptySlots.acquire();
        synchronized (this) {
            if (closed) {
                emptySlots.release();
                throw new IllegalStateException("Nao e possivel inserir numa fila fechada.");
            }
            buffer[tail] = task;
            tail = (tail + 1) % capacity;
            count++;
        }
        fullSlots.release();
    }

    public Task take() throws InterruptedException {
        fullSlots.acquire();
        Task task;
        synchronized (this) {
            if (count == 0 && closed) {
                fullSlots.release();
                return null;
            }
            task = buffer[head];
            buffer[head] = null;
            head = (head + 1) % capacity;
            count--;
        }
        emptySlots.release();
        return task;
    }

    public void close() {
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
        }
        fullSlots.release();
    }

    public int getCapacity() {
        return capacity;
    }
}
