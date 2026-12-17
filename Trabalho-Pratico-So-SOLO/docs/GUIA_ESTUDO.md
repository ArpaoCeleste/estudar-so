# Guia de Estudo — Trabalho Prático e Prova Escrita de Sistemas Operativos

Este guia liga cada pacote e classe do projeto diretamente à matéria das tuas fichas práticas (`PL_03` a `PL_09`) e dos slides teóricos (`SO-T-02` a `SO-T-05`), para conseguires explicar qualquer linha na prova escrita individual.

---

## 1. Mapa Direto entre os Pacotes do Projeto e as Aulas

| Ficheiro / Pacote | Conceitos da Disciplina | Fichas / Slides de Referência |
| :--- | :--- | :--- |
| `sotp.model.Task` | Imutabilidade (`final`), simulação de carga CPU | Enunciado (Secção 2 e 3.2) |
| `sotp.queue.TaskQueue` | Buffer circular limitado, `Semaphore` contador, exclusão mútua com `synchronized`, prevenção de impasse (*deadlock*) e terminação em cascata | `PL_06`, `PL_08`, `SO-T-03`, `SO-T-04`, `SO-T-05` |
| `sotp.worker.Producer` | `implements Runnable`, partilha de referências no construtor, interrupção limpa (`Thread.currentThread().interrupt()`) | `PL_03`, `PL_04`, `Processos-Threads-SO-RMO` |
| `sotp.worker.Consumer` | Ciclo de consumo até fecho da fila, acumulação local para reduzir contenção | `PL_03`, `PL_04`, `PL_08` |
| `sotp.stats.SystemStats` | Métodos `synchronized` (monitor intrínseco do objeto `this`), `System.nanoTime()`, prova matemática por *checksum* | `Ficha Prática 5`, `PL_08` |
| `sotp.demo.RaceConditionDemo` | Situação de competição (*race condition*) e incongruência de dados em `totalProcessed++` | `Ficha Prática 5` (`Counter`), `SO-T-04` (slides 5–8) |
| `sotp.Main` | Criação de `Thread` com nome, `.start()`, barreira de sincronização com `.join()`, aquecimento da JVM e cálculo de *Speedup* | `PL_03`, `PL_04`, `Ficha Prática 5` (Ex. 5), `SO-T-02` |

---

## 2. Como Funciona a `TaskQueue` (`src/sotp/queue/TaskQueue.java`)

A fila partilhada não usa `BlockingQueue` (proibido pelo enunciado). Em vez disso, combina **três elementos clássicos**:

1. **Array circular (`Task[] buffer`)** com capacidade fixa `capacity` e três inteiros:
   - `tail`: índice onde o próximo produtor vai escrever (`tail = (tail + 1) % capacity`).
   - `head`: índice de onde o próximo consumidor vai ler (`head = (head + 1) % capacity`).
   - `count`: número atual de tarefas na fila (`0 <= count <= capacity`).
2. **Dois semáforos contadores (`java.util.concurrent.Semaphore` — `PL_06`)**:
   - `emptySlots = new Semaphore(capacity)`: começa com todas as posições livres. Cada produtor faz `emptySlots.acquire()` antes de inserir; se a fila estiver cheia (`0` permissões), o produtor fica bloqueado no sistema operativo **sem espera ativa** (*busy-waiting*).
   - `fullSlots = new Semaphore(0)`: começa a zero. Cada consumidor faz `fullSlots.acquire()` antes de retirar; se a fila estiver vazia (`0` permissões), o consumidor bloqueia sem gastar CPU.
3. **Exclusão mútua (`synchronized (this)` — `Ficha Prática 5`)**:
   - Dois produtores (ou um produtor e um consumidor) não podem alterar `head`, `tail`, `count` e `buffer` em simultâneo. O bloco `synchronized (this)` garante que apenas uma thread entra na **secção crítica** de cada vez.

### Regra de Ouro contra Impasse (*Deadlock* — `SO-T-05`)
Repara na ordem dentro de `put()` e `take()`:
- Em `put()`: **primeiro** `emptySlots.acquire()`, **depois** `synchronized (this)`.
- Em `take()`: **primeiro** `fullSlots.acquire()`, **depois** `synchronized (this)`.

**O que aconteceria se pusesses `synchronized (this)` por fora de `emptySlots.acquire()`?**
Se a fila estivesse cheia, o produtor entrava no `synchronized` (ficava dono do monitor da fila) e logo a seguir adormecia em `emptySlots.acquire()`. Quando um consumidor tentasse chamar `take()` para libertar espaço, ficava preso à porta do `synchronized (this)`. Nenhum dos dois avançaria nunca — ocorreria um **impasse (*deadlock*)**, pois ficavam satisfeitas as **4 condições de Coffman** (`SO-T-05`):
1. *Exclusão mútua* (o monitor `this` não é partilhável);
2. *Retenção e espera* (o produtor retém o monitor `this` enquanto espera pelo semáforo `emptySlots`);
3. *Não preempção* (o monitor não é retirado à força);
4. *Espera circular* (produtor espera pelo consumidor no semáforo; consumidor espera pelo produtor no monitor).

Adquirir o semáforo **antes** de entrar no bloco `synchronized` elimina essa retenção do monitor durante a espera.

### Como Funciona a Terminação Controlada (`close()`) sem *Deadlock*
1. No `Main`, chamamos primeiro `producer.join()` em todos os produtores. Quando esses `join()` regressam, temos a certeza absoluta de que todas as `N` tarefas já foram inseridas na fila.
2. De seguida, `Main` chama `queue.close()`, que marca `closed = true` dentro de `synchronized (this)` e faz **um** `fullSlots.release()` (uma permissão "sentinela" de fim).
3. Enquanto ainda existirem tarefas pendentes na fila (`count > 0`), os consumidores continuam a retirá-las e a processá-las normalmente.
4. Assim que a última tarefa é retirada (`count == 0`), o próximo consumidor que acorda em `fullSlots.acquire()` vê `count == 0 && closed`. Antes de devolver `null` e terminar, ele executa `fullSlots.release()` **em cascata**, o que acorda o consumidor seguinte, e assim sucessivamente até todos os consumidores saírem e terminarem nos respetivos `consumer.join()`.

---

## 3. Alternativa com Padrão Monitor (`wait()` / `notifyAll()` — `PL_07`)

Nas aulas práticas (`PL_07` e `PL_08`) também estudaste o **Padrão Monitor** sem usar a classe `Semaphore`. Se na prova escrita te pedirem para resolver a `TaskQueue` apenas com `synchronized`, `wait()` e `notifyAll()`, a lógica equivalente é esta:

```java
package sotp.queue;

import sotp.model.Task;

public class TaskQueueMonitor {
    private final Task[] buffer;
    private final int capacity;
    private int head;
    private int tail;
    private int count;
    private boolean closed;

    public TaskQueueMonitor(int capacity) {
        this.capacity = capacity;
        this.buffer = new Task[capacity];
    }

    public synchronized void put(Task task) throws InterruptedException {
        while (count == capacity && !closed) {
            this.wait();
        }
        if (closed) {
            throw new IllegalStateException("Fila fechada.");
        }
        buffer[tail] = task;
        tail = (tail + 1) % capacity;
        count++;
        this.notifyAll();
    }

    public synchronized Task take() throws InterruptedException {
        while (count == 0 && !closed) {
            this.wait();
        }
        if (count == 0 && closed) {
            return null;
        }
        Task task = buffer[head];
        buffer[head] = null;
        head = (head + 1) % capacity;
        count--;
        this.notifyAll();
        return task;
    }

    public synchronized void close() {
        closed = true;
        this.notifyAll();
    }
}
```

**Três detalhes de `PL_07` que saem quase sempre em exame sobre este código:**
1. **Porque é obrigatório usar `while` e nunca `if` à volta do `wait()`?**
   Por causa de **falsos despertares** (*spurious wakeups*) e porque, com `notifyAll()`, várias threads acordam ao mesmo tempo mas só uma consegue consumir a vaga/tarefa antes de a condição voltar a ficar falsa. O `while` obriga a revalidar a condição antes de avançar.
2. **Porque usamos `notifyAll()` em vez de `notify()`?**
   Porque produtores e consumidores partilham a mesma lista de espera do monitor `this`. Com múltiplos produtores e consumidores, um `notify()` simples poderia acordar outro produtor quando a fila está cheia (em vez de um consumidor), com risco de bloqueio.
3. **O `wait()` liberta o cadeado (`lock`) do `synchronized`?**
   **Sim!** Quando uma thread chama `this.wait()`, liberta atomicamente o monitor `this` e adormece; quando acorda, tem de readquirir o monitor antes de continuar após o `wait()`. (Em contraste, `Thread.sleep()` **não** liberta nenhum monitor!).

---

## 4. Como Explicar a *Race Condition* (`RaceConditionDemo` e `SystemStats`)

Em `SystemStats`, o método `incrementProcessedUnsafe()` executa:
```java
this.totalProcessed++;
```

Embora pareça uma única instrução em Java, ao nível do CPU/bytecode divide-se em **três passos não atómicos**:
1. **Ler** o valor atual de `totalProcessed` da memória para um registo (ex.: lê `100`);
2. **Incrementar** o valor no registo (`100 + 1 = 101`);
3. **Escrever** o novo valor de volta na memória (`101`).

Se a `Worker-1` e a `Worker-2` lerem ambas `100` antes de qualquer uma escrever, ambas calculam `101` e ambas gravam `101` — realizaram-se dois incrementos, mas o contador subiu apenas `1` (**perda de atualização** / **incongruência de dados**, slide 8 de `SO-T-04`).

Ao marcar `incrementProcessedSafe()` com `synchronized`, a JVM garante **exclusão mútua** através do monitor intrínseco do objeto `SystemStats`: enquanto uma thread executa os 3 passos, qualquer outra thread que tente chamar um método `synchronized` no mesmo objeto aguarda, o que garante zero incrementos perdidos.

---

## 5. Como Interpretar os 4 Cenários de Desempenho

No nosso projeto evitámos contenção artificial:
- Cada `Producer` calcula IDs únicos sem lock através de passo aritmético (`id = producerIndex + 1 + i * numProducers`), cobrindo todos os números de `1` a `N` sem repetições nem falhas (mesmo quando `N` é ímpar, graças à divisão com resto em `Main`).
- Cada `Producer` e `Consumer` soma localmente na sua própria stack (`localProduced`, `localProcessed`, `localChecksum`) e só chama `SystemStats` uma única vez no bloco `finally`.
- O `checksum` valida a fórmula da soma dos quadrados $\sum_{k=1}^{N} k^2 = \frac{N(N+1)(2N+1)}{6}$, o que prova matematicamente que nenhuma tarefa se perdeu nem foi processada duas vezes.

Quando testares os dois modos de carga vais observar um fenómeno fundamental de Sistemas Operativos:
1. **Com `--work 1` (tarefa quase instantânea — apenas `valor * valor`)**:
   - O cálculo demora menos de 2 nanossegundos, enquanto adquirir/libertar semáforos, entrar no `synchronized` e fazer *comutação de contexto* (`SO-T-02`) custa muito mais.
   - Resultado: `2P/1C`, `1P/2C` e `2P/2C` podem demorar tanto ou **mais** tempo do que `1P/1C` (*speedup* $\le 1$), porque as threads competem constantemente pelo mesmo buffer circular.
2. **Com `--work 2000` (tarefa com carga real de CPU)**:
   - O consumidor passa a maior parte do tempo a calcular fora da fila (em paralelo noutro núcleo do CPU) e muito pouco tempo dentro da fila.
   - Resultado:
     - `1P/2C` e `2P/2C` apresentam um **speedup próximo de 1.8x–2.0x** face a `1P/1C`, porque dois consumidores dividem o trabalho pesado em paralelo (~50% para `Consumer-1` e ~50% para `Consumer-2`).
     - `2P/1C` mantém-se próximo de `1.0x`, porque produzir é rápido e o único consumidor é o gargalo (*bottleneck*) do sistema.

---

## 6. Perguntas Típicas de Prova Escrita (Autoavaliação)

1. **Qual a diferença entre chamar `thread.start()` e `thread.run()`?** (`PL_03`)
   - `start()` pede ao sistema operativo/JVM para criar uma nova thread de execução concorrente que depois invoca `run()`. Chamar `run()` diretamente executa o método de forma sequencial na própria thread atual (sem concorrência).
2. **Para que serve `thread.join()` no `Main`?** (`PL_04`, `Ficha Prática 5`)
   - Faz a thread `main` bloquear e aguardar até a thread alvo terminar. Usamos `join()` nos produtores antes de fechar a fila (para garantir que nada fica por produzir) e `join()` nos consumidores antes de medir o tempo final e imprimir `SystemStats`.
3. **Qual a diferença entre espera ativa (*busy-waiting*) e bloqueio por semáforo/monitor?** (`PL_07`)
   - Na espera ativa (`while (condicao) {}`), a thread continua em execução num ciclo vazio a consumir 100% do seu tempo de CPU. Com `Semaphore.acquire()` ou `Object.wait()`, a thread passa ao estado *Blocked/Waiting* no SO, libertando o CPU para outras threads até ser acordada.
4. **Qual a diferença entre um semáforo binário e um semáforo contador?** (`PL_06`, `SO-T-04`)
   - Um semáforo binário (`new Semaphore(1)`) admite apenas `0` ou `1` permissões e serve para exclusão mútua. Um semáforo contador (`new Semaphore(N)`) gere até `N` unidades de um recurso (como as `capacity` vagas de `emptySlots`).
5. **O que é míngua (*starvation*) e como a classe `Semaphore` do Java a pode evitar?** (`PL_06` secção 1.3, `SO-T-05`)
   - Míngua ocorre quando uma thread pronta/bloqueada é continuamente ultrapassada por outras e nunca obtém o recurso. Em Java pode ativar-se a política justa (FIFO) com `new Semaphore(permits, true)`, embora tenha um custo de desempenho (*menor rendimento*).
