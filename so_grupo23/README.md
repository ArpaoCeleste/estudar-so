# Trabalho Prático de Sistemas Operativos 2026/2027 — Grupo 23

Sistema concorrente de processamento de tarefas (Produtor-Consumidor) em Java, com fila circular limitada implementada manualmente com `synchronized`, `wait()` e `notifyAll()`.

**Autores:** Diogo Costa, Tiago Queirós, Ana Francisca Ribeiro, Juelson Balanga

## Requisitos

JDK instalado (`javac` e `java` disponíveis no terminal).

## Compilação (a partir da raiz do projeto)

Linux / macOS:

```bash
mkdir -p java/bin
javac -d java/bin -sourcepath java/src java/src/Main.java
```

Windows (PowerShell):

```powershell
New-Item -ItemType Directory -Force -Path java\bin | Out-Null
javac -d java\bin -sourcepath java\src java\src\Main.java
```

## Execução

1. **Modo por omissão** — corre os 4 cenários do enunciado (`10 000` tarefas, fila `20`) e a demonstração da *race condition*:

```bash
java -cp java/bin Main
```

2. **Cenário personalizado:**

```bash
java -cp java/bin Main <produtores> <consumidores> <totalTarefas> <capacidadeFila> [--verbose]
```

Exemplos:

```bash
java -cp java/bin Main 2 2 10000 20
java -cp java/bin Main 2 2 16 5 --verbose
```

Com `--verbose`, cada consumidor imprime no ecrã o resultado individual de cada tarefa processada (`id`, valor e respetivo quadrado).

3. **Apenas a demonstração da *race condition*:**

```bash
java -cp java/bin demo.RaceConditionDemo
java -cp java/bin demo.RaceConditionDemo 4 250000
```
