import demo.RaceConditionDemo;
import queue.TaskQueue;
import stats.SystemStats;
import worker.Consumer;
import worker.Producer;

public class Main {
    private static final int MAX_THREADS = 100;
    private static final int MAX_TAREFAS = 3_000_000;
    private static final int MAX_CAPACIDADE = 1_000_000;

    public static void executarCenario(String titulo, int numProdutores, int numConsumidores, int totalTarefas, int capacidadeFila, boolean mostrarResultados) {
        //valida os parametros antes de criar a fila e as threads
        if (numProdutores <= 0 || numConsumidores <= 0 || totalTarefas <= 0 || capacidadeFila <= 0) {
            throw new IllegalArgumentException("Produtores, consumidores, tarefas e capacidade tem de ser maiores que 0.");
        }
        if (numProdutores > MAX_THREADS || numConsumidores > MAX_THREADS) {
            throw new IllegalArgumentException("O limite maximo e de " + MAX_THREADS + " produtores e " + MAX_THREADS + " consumidores.");
        }
        if (totalTarefas > MAX_TAREFAS) {
            throw new IllegalArgumentException("O numero total de tarefas nao pode exceder " + MAX_TAREFAS + ".");
        }
        //cada produtor tem de ter pelo menos 1 tarefa para produzir
        if (totalTarefas < numProdutores) {
            throw new IllegalArgumentException("O total de tarefas tem de ser pelo menos igual ao numero de produtores.");
        }
        if (capacidadeFila > MAX_CAPACIDADE) {
            throw new IllegalArgumentException("A capacidade da fila nao pode exceder " + MAX_CAPACIDADE + ".");
        }

        //cria a fila partilhada e o objeto das estatisticas
        TaskQueue queue = new TaskQueue(capacidadeFila);
        SystemStats stats = new SystemStats(numConsumidores);

        Thread[] produtores = new Thread[numProdutores];
        Thread[] consumidores = new Thread[numConsumidores];

        //comeca a contar o tempo antes de arrancar as threads
        stats.timeStart();

        //cria e arranca as threads consumidoras
        for (int i = 0; i < numConsumidores; i++) {
            Consumer c = new Consumer(i, queue, stats, false, mostrarResultados);
            consumidores[i] = new Thread(c, "Consumer-" + (i + 1));
            consumidores[i].start();
        }

        //divide o total de tarefas em intervalos iguais pelos produtores (com o resto nos primeiros)
        int base = totalTarefas / numProdutores;
        int resto = totalTarefas % numProdutores;
        int inicio = 1;

        for (int i = 0; i < numProdutores; i++) {
            int quantidade = base + (i < resto ? 1 : 0);
            int fim = inicio + quantidade - 1;
            Producer p = new Producer(i + 1, queue, stats, inicio, fim);
            produtores[i] = new Thread(p, "Producer-" + (i + 1));
            produtores[i].start();
            inicio = fim + 1;
        }

        //espera que todos os produtores acabem de gerar tarefas
        for (int i = 0; i < numProdutores; i++) {
            try {
                produtores[i].join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("A espera pelos produtores foi interrompida.");
                for (int j = 0; j < numProdutores; j++) {
                    produtores[j].interrupt();
                }
                for (int j = 0; j < numConsumidores; j++) {
                    consumidores[j].interrupt();
                }
                return;
            }
        }

        //envia uma poison pill por consumidor para todos terminarem depois de esvaziar a fila
        for (int i = 0; i < numConsumidores; i++) {
            try {
                queue.put(Consumer.POISON_PILL);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("Interrupcao ao enviar sinal de terminacao.");
                //interrompe os consumidores para nao ficarem bloqueados a espera da poison pill
                for (int j = 0; j < numConsumidores; j++) {
                    consumidores[j].interrupt();
                }
                break;
            }
        }

        //espera que todos os consumidores terminem o processamento
        for (int i = 0; i < numConsumidores; i++) {
            try {
                consumidores[i].join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.err.println("A espera pelos consumidores foi interrompida.");
            }
        }

        //para o tempo e mostra o resumo do cenario
        stats.timeEnd();
        System.out.println();
        stats.printReport(titulo, totalTarefas);
    }

    private static void mostrarAjuda() {
        System.out.println("Utilizacao:");
        System.out.println("  java -cp java/bin Main");
        System.out.println("  java -cp java/bin Main <produtores> <consumidores> <totalTarefas> <capacidadeFila> [--verbose]");
    }

    public static void main(String[] args) {
        //sem argumentos corre os 4 cenarios obrigatorios e a demonstracao da race condition
        if (args.length == 0) {
            int totalTarefas = 10000;
            int capacidadeFila = 20;

            executarCenario("Cenario 1: 1 Produtor e 1 Consumidor", 1, 1, totalTarefas, capacidadeFila, false);
            executarCenario("Cenario 2: 2 Produtores e 1 Consumidor", 2, 1, totalTarefas, capacidadeFila, false);
            executarCenario("Cenario 3: 1 Produtor e 2 Consumidores", 1, 2, totalTarefas, capacidadeFila, false);
            executarCenario("Cenario 4: 2 Produtores e 2 Consumidores", 2, 2, totalTarefas, capacidadeFila, false);

            System.out.println();
            RaceConditionDemo.run();
            return;
        }

        //valida o numero de argumentos recebidos
        if (args.length < 4 || args.length > 5) {
            System.err.println("Erro: numero invalido de argumentos.");
            mostrarAjuda();
            return;
        }
        if (args.length == 5 && !args[4].equals("--verbose")) {
            System.err.println("Erro: opcao desconhecida '" + args[4] + "'.");
            mostrarAjuda();
            return;
        }

        //tenta ler os numeros e apanha erros caso venha texto ou valores invalidos
        try {
            int numProdutores = Integer.parseInt(args[0]);
            int numConsumidores = Integer.parseInt(args[1]);
            int totalTarefas = Integer.parseInt(args[2]);
            int capacidadeFila = Integer.parseInt(args[3]);
            boolean mostrar = (args.length == 5);

            executarCenario(
                    "Cenario Personalizado (" + numProdutores + "P / " + numConsumidores + "C)",
                    numProdutores,
                    numConsumidores,
                    totalTarefas,
                    capacidadeFila,
                    mostrar
            );
        } catch (NumberFormatException e) {
            System.err.println("Erro: todos os parametros numericos devem ser inteiros.");
            mostrarAjuda();
        } catch (IllegalArgumentException e) {
            System.err.println("Erro: " + e.getMessage());
            mostrarAjuda();
        }
    }
}
