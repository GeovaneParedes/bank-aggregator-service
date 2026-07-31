# 🏛️ Bank Aggregator Service (Java 21 Virtual Threads & Project Loom)

[![Java 21 CI Pipeline](https://github.com/GeovaneParedes/bank-aggregator-service/actions/workflows/ci.yml/badge.svg)](https://github.com/GeovaneParedes/bank-aggregator-service/actions/workflows/ci.yml)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://www.oracle.com/java/technologies/downloads/#java21)
[![Spring Boot 3.3](https://img.shields.io/badge/Spring_Boot-3.3.0-green.svg)](https://spring.io/projects/spring-boot)
[![Docker](https://img.shields.io/badge/Docker-Multi--stage-blue.svg)](https://www.docker.com/)
[![k6 Verified](https://img.shields.io/badge/k6-Pass_100%25-brightgreen.svg)](https://k6.io/)

> **Engine de Agregação Bancária Distribuída de Alta Concorrência**  
> Projetada para realizar agregação paralela (*Scatter-Gather / Fan-Out*) em tempo real de **50 microsserviços e APIs parceiras** utilizando **Java 21 Virtual Threads (Project Loom)**, **Sealed Interfaces** e **Spring Boot 3.3.0**.

---

## 💡 Por que este projeto é um diferencial de Engenharia Sênior?

No ecossistema financeiro real (ex: Guiabolso, Open Finance, Serasa, Nubank), ao abrir a página inicial, o sistema precisa consultar dezenas de APIs parceiras para montar a visão consolidada do cliente.

### ❓ O Problema Tradicional (Platform OS Threads)
Em servidores tradicionais com ThreadPool fixo de Threads do SO:
1. Se cada consulta a um parceiro leva em média `300ms`, executar 50 chamadas de forma sequencial leva **15 SEGUNDOS**!
2. Se usarmos um ThreadPool tradicional de OS Threads para paralelizar, sob alta carga (ex: 200 requisições simultâneas consultando 50 APIs), seriam necessárias **10.000 Threads do Sistema Operacional**. A JVM estoura a memória RAM (*OutOfMemoryError*) devido ao custo de pilha (`-Xss`) e *Context Switching* excessivo da CPU.

### 🚀 A Solução: Java 21 Virtual Threads (Project Loom)
Com o Java 21 e `spring.threads.virtual.enabled=true`:
* **Desanexação de Carrier Threads (Unmounting):** Quando a Virtual Thread executa uma operação bloqueante de I/O (ex: `Thread.sleep()` ou chamada HTTP/REST), ela é **desmontada do Carrier Thread (Thread do SO)** sem bloquear a CPU!
* **Código Imperativo com Performance Reativa:** Elimina a necessidade de frameworks reativos complexos (`Spring WebFlux`, `Mono`, `Flux`, `RxJava`). Mantemos um código imperativo limpo, legível, fácil de debugar e com suporte total a stack traces tradicionais, obtendo vazão reativa massiva!

---

## 🏛️ Decisões de Arquitetura e Padrões de Projeto

### 1. Padrão Scatter-Gather (Fan-Out / Fan-In)
- **Scatter (Fan-Out):** A requisição do cliente dispara 50 subtarefas em paralelo, uma para cada microsserviço fictício (Contas, Cartões, Investimentos, Credit Score, Cripto, Seguros, Milhas, Auditoria Fiscal, etc.).
- **Fan-In & Orçamento de SLA (SLA Budget):** A engine aguarda a conclusão paralela respeitando um limite rígido de SLA (ex: 1.500ms). Se um parceiro atrasar ou falhar, o agregador realiza *graceful degradation* e retorna a parte bem-sucedida do portfólio.

### 2. Result Pattern sem Lançamento de Exceções de Fluxo
Adotamos **Java 21 Sealed Interfaces & Records** ([FetchResult.java](file:///home/devgege/Documentos/bank-aggregator-service/src/main/java/br/com/senior/banking/model/FetchResult.java)):
- Lançar exceções para controle de fluxo de I/O é uma má prática pesada para a JVM (`fillInStackTrace`).
- O tipo `FetchResult<T>` garante em tempo de compilação tratamento exaustivo dos casos `Success<T>` e `Failure<T>`.

### 3. Engine de Benchmark ao Vivo
Um endpoint nativo (`POST /api/v1/aggregator/benchmark`) que executa o exato mesmo estresse de I/O comparando **Platform Threads vs Virtual Threads** e retorna a diferença empírica em tempo de execução e fator de aceleração (*speedup ratio*).

---

## 📊 Evidências Empíricas de Desempenho

### ⚡ 1. Benchmark Comparativo ao Vivo (API Benchmark Endpoint)
Cenário: **500 subtarefas paralela de I/O simuladas**:
```json
{
  "concurrentRequests": 10,
  "partnersPerRequest": 50,
  "totalAsyncSubtasks": 500,
  "platformThreadsTotalTimeMs": 4573,
  "virtualThreadsTotalTimeMs": 836,
  "speedupFactorRatio": 5.47,
  "efficiencySummary": "Virtual Threads executaram 500 subtarefas de I/O em 836ms (vs 4573ms das Platform Threads). Ganho de performance: 5.47x!"
}
```
> **Resultado:** As Virtual Threads entregaram o resultado **5.47 vezes mais rápido** que o ThreadPool tradicional de Threads do SO.

---

### 💣 2. Teste de Carga Extrema com k6 (200 Virtual Users)
Executado containerizado em ambiente isolado:

* **Requisições Totais Realizadas:** `3.033` (representando **151.650 chamadas assíncronas paralelas** a APIs parceiras!).
* **Taxa de Erros HTTP (HTTP 500/503):** **`0.00%`** (100% de estabilidade).
* **Validações k6:** **`100.00%`** (3.033 / 3.033 asserções aprovadas).
* **Latência p(95):** **`820.49 ms`** (dentro do limite rígido de SLA).

---

## 📑 Endpoints da API

Base URL: `http://localhost:8081/api/v1/aggregator`

| Método | Endpoint | Descrição | Exemplo de Parâmetro |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/aggregator/dashboard/{userId}` | Agregação completa (50 parceiros em paralelo) | `?timeoutMs=1500` |
| `GET` | `/api/v1/aggregator/quick-summary/{userId}` | Resumo rápido dos N parceiros prioritários | `?topCount=5&timeoutMs=1000` |
| `POST` | `/api/v1/aggregator/benchmark` | Executa benchmark comparativo de concorrência | `?requests=15` |
| `GET` | `/api/v1/aggregator/partners` | Lista metadados dos 50 microsserviços | N/A |
| `GET` | `/actuator/health` | Health Check do Spring Boot Actuator | N/A |

---

## 🚀 Como Executar Localmente

### 1. Subir o Ambiente com Docker Compose
```bash
docker compose up --build -d
```
A API estará disponível na porta `8081`.

### 2. Testar Agregação no Terminal
```bash
curl -s "http://localhost:8081/api/v1/aggregator/dashboard/USER-9988" | jq .
```

### 3. Executar o Benchmark Comparativo
```bash
curl -s -X POST "http://localhost:8081/api/v1/aggregator/benchmark?requests=15" | jq .
```

### 4. Executar os Testes Automatizados (Maven)
```bash
docker run --rm -v $(pwd):/app -w /app maven:3.9.6-eclipse-temurin-21 mvn clean test
```

### 5. Executar o Teste de Estresse k6
```bash
docker run --rm -i --net=host grafana/k6 run - < k6/load-test.js
```

---

## 🧹 Finalizando e Parando os Serviços
```bash
docker compose down
```
