# Trabalho Prático de Sistemas Operativos (Java + C Lado a Lado para Estudo)

Repositório de estudo individual com **duas implementações equivalentes** (em **Java** e em **C**) do sistema concorrente produtor-consumidor definido no enunciado de Sistemas Operativos (2026/2027). Ambas aceitam exatamente os mesmos argumentos, produzem o mesmo formato de relatório e validam o mesmo *checksum* matemático.

## Estrutura de Pastas

```text
Trabalho-Pratico-So-SOLO/
├── c/                                  # Implementação completa em C (pthread + mutex + sem_t)
│   ├── include/
│   │   ├── task.h
│   │   ├── task_queue.h
│   │   ├── producer.h
│   │   ├── consumer.h
│   │   ├── system_stats.h
│   │   └── race_demo.h
│   ├── src/
│   │   ├── task.c
│   │   ├── task_queue.c
│   │   ├── producer.c
│   │   ├── consumer.c
│   │   ├── system_stats.c
│   │   ├── race_demo.c
│   │   └── main.c
│   └── Makefile
├── src/                                # Implementação completa em Java (Thread + Semaphore + synchronized)
│   └── sotp/
│       ├── Main.java
│       ├── model/Task.java
│       ├── queue/TaskQueue.java
│       ├── worker/Producer.java
│       ├── worker/Consumer.java
│       ├── stats/SystemStats.java
│       └── demo/RaceConditionDemo.java
├── docs/
│   ├── GUIA_ESTUDO.md                  # Guia detalhado para a prova escrita individual
│   └── COMPARACAO_JAVA_VS_C.md         # Comparação direta entre a versão Java e a versão C
└── README.md
```

---

## 1. Compilar e Executar em Java

No PowerShell, na raiz de `Trabalho-Pratico-So-SOLO`:

```powershell
New-Item -ItemType Directory -Force -Path bin | Out-Null
javac -d bin -sourcepath src src\sotp\Main.java
java -cp bin sotp.Main
```

Cenários com 50 000 tarefas (carga leve vs carga CPU):
```powershell
java -cp bin sotp.Main --scenarios 50000 20
java -cp bin sotp.Main --scenarios 50000 20 --work 2000
```

---

## 2. Compilar e Executar em C

### Opção A: Diretamente no PowerShell (se tiveres MinGW-w64 / MSYS2 `gcc` no Windows)

```powershell
New-Item -ItemType Directory -Force -Path c\bin | Out-Null
gcc -Wall -Wextra -O2 -pthread -Ic\include c\src\*.c -o c\bin\so_tp.exe
.\c\bin\so_tp.exe
```

Cenários com 50 000 tarefas (carga leve vs carga CPU) e modo `--verbose`:
```powershell
.\c\bin\so_tp.exe --scenarios 50000 20
.\c\bin\so_tp.exe --scenarios 50000 20 --work 2000
.\c\bin\so_tp.exe 2 2 16 5 --verbose
```

### Opção B: Via WSL / Linux (`gcc` + `make`)

```bash
cd c
make
./bin/so_tp
./bin/so_tp --scenarios 50000 20
./bin/so_tp --scenarios 50000 20 --work 2000
./bin/so_tp 2 2 16 5 --verbose
```
