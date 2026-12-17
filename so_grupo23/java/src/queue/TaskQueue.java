package queue;

import model.Task;

public class TaskQueue {
    private final Task[] tarefas;
    private final int capacidade;
    private int inicio;
    private int fim;
    private int tamanho;

    public TaskQueue(int capacidade) {
        if (capacidade <= 0) {
            throw new IllegalArgumentException("A capacidade tem de ser positiva.");
        }

        this.capacidade = capacidade;
        this.tarefas = new Task[capacidade];
    }

    public synchronized void put(Task t) throws InterruptedException {
        if (t == null) {
            throw new IllegalArgumentException("A tarefa nao pode ser nula.");
        }

        //enquanto a fila estiver cheia, o produtor espera sem gastar cpu
        while (tamanho == capacidade) {
            wait();
        }

        //insere no buffer circular e avisa as outras threads
        tarefas[fim] = t;
        fim = (fim + 1) % capacidade;
        tamanho++;
        notifyAll();
    }

    public synchronized Task take() throws InterruptedException {
        //enquanto a fila estiver vazia, o consumidor fica a espera
        while (tamanho == 0) {
            wait();
        }

        //retira do inicio do buffer circular e liberta a referencia
        Task tarefa = tarefas[inicio];
        tarefas[inicio] = null;
        inicio = (inicio + 1) % capacidade;
        tamanho--;
        notifyAll();
        return tarefa;
    }
}
