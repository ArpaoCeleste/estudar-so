# Comparação Direta: Java vs C (Mesmo Problema, Mesma Arquitetura)

As duas versões dentro de `Trabalho-Pratico-So-SOLO` resolvem exatamente o mesmo problema com a mesma lógica matemática e os mesmos argumentos de linha de comandos, para poderes comparar ficheiro a ficheiro.

---

## 1. Equivalência Ficheiro a Ficheiro

| Elemento | Versão Java (`src/sotp/...`) | Versão C (`c/...`) |
| :--- | :--- | :--- |
| **Tarefa** | `sotp/model/Task.java` | `include/task.h` + `src/task.c` |
| **Fila Limitada** | `sotp/queue/TaskQueue.java` | `include/task_queue.h` + `src/task_queue.c` |
| **Produtor** | `sotp/worker/Producer.java` | `include/producer.h` + `src/producer.c` |
| **Consumidor** | `sotp/worker/Consumer.java` | `include/consumer.h` + `src/consumer.c` |
| **Estatísticas** | `sotp/stats/SystemStats.java` | `include/system_stats.h` + `src/system_stats.c` |
| **Race Condition** | `sotp/demo/RaceConditionDemo.java` | `include/race_demo.h` + `src/race_demo.c` |
| **Entrada / Cenários** | `sotp/Main.java` | `src/main.c` + `Makefile` |

---

## 2. Equivalência de Mecanismos de Concorrência

| Conceito de SO | Em Java | Em C (POSIX) |
| :--- | :--- | :--- |
| **Criar e arrancar thread** | `Thread t = new Thread(runnable, "nome"); t.start();` | `pthread_create(&tid, NULL, funcao, &args);` |
| **Aguardar fim da thread** | `t.join();` | `pthread_join(tid, NULL);` |
| **Passar dados à thread** | Campos `private final` no construtor da classe `Runnable` | Ponteiro `void *arg` convertido para `ProducerArgs *` / `ConsumerArgs *` |
| **Exclusão mútua (Mutex)** | `synchronized (this) { ... }` ou método `synchronized` | `pthread_mutex_lock(&m); ... pthread_mutex_unlock(&m);` |
| **Semáforo contador (inicializar)** | `new Semaphore(capacity)` / `new Semaphore(0)` | `sem_init(&empty, 0, capacity)` / `sem_init(&full, 0, 0)` |
| **Semáforo: esperar / libertar** | `sem.acquire();` / `sem.release();` | `sem_wait(&sem);` / `sem_post(&sem);` |
| **Libertação de recursos** | Automática (*Garbage Collector* da JVM) | Manual: `free()`, `pthread_mutex_destroy()`, `sem_destroy()` |
| **Aquecimento de execução** | Precisa de *Warmup* (carregamento de classes + compilador JIT) | Código máquina nativo desde o primeiro microssegundo (sem *Warmup*) |

---

## 3. Quatro Diferenças Práticas que Vais Notar no Código e nos Testes

### 1. Memória por Valor vs Memória por Referência na Fila
- **Em Java**: `Task[] buffer` guarda **referências** (ponteiros geridos) para objetos `Task` criados no *heap* (`new Task(...)`). Ao retirar um elemento em `take()`, fazemos `buffer[head] = null` para o *Garbage Collector* poder libertar a tarefa.
- **Em C**: `Task *buffer` (alocado uma única vez com `malloc(capacity * sizeof(Task))`) guarda as `struct Task` (`id` e `value`, apenas 8 bytes cada) **diretamente contíguas em memória**, sem fazer `malloc` por cada tarefa. Isto dá muito melhor localidade de cache no CPU e zero pausas de *Garbage Collection*.

### 2. Passagem de Argumentos às Threads (`void *`)
- **Em Java**: `Producer` é um objeto com estado próprio (`this.producerIndex`, `this.queue`, etc.) e segurança de tipos verificada pelo compilador.
- **Em C**: `pthread_create` aceita apenas uma função `void *func(void *arg)`. Por isso criámos `ProducerArgs p_args[num_producers]` e passámos `&p_args[p]` — e só libertamos `p_args` (`free(p_args)`) **depois** de todos os `pthread_join()` terminarem.

### 3. Tratamento de Interrupções do Sistema Operativo
- **Em Java**: `acquire()` e `join()` obrigam a tratar a exceção `InterruptedException` (`try / catch`), onde restauramos a flag com `Thread.currentThread().interrupt()`.
- **Em C**: chamadas bloqueantes como `sem_wait()` devolvem `-1` com `errno == EINTR` caso chegue um sinal POSIX ao processo, pelo que criámos a função `sem_wait_safe()` que repete o `sem_wait()` nesse caso.

### 4. Diferença nos Tempos de Execução (`Work=1` vs `Work=2000`)
- Em **C**, não existe JVM nem *Garbage Collector*, e copiar 8 bytes de `struct Task` num array contíguo evita `new Task(...)` em 50 000 tarefas — vais notar menor consumo de memória e tempos base mais estáveis logo na 1.ª execução.
- Em **ambas as linguagens**, o fenómeno de Sistemas Operativos mantém-se igual:
  - Com `--work 1`, a sincronização (`sem_wait`/`sem_post` + `mutex`) custa mais do que calcular `valor * valor`, pelo que adicionar threads aumenta a contenção.
  - Com `--work 2000`, o cálculo paralelo domina e os cenários com 2 consumidores (`1P/2C` e `2P/2C`) atingem *speedup* próximo de `2x`.
