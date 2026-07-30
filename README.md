# 🏛️ Bank Aggregator Service (Java 21 Virtual Threads)

> **Serviço Agregador Bancário de Alta Concorrência e Baixa Latência**  
> Projetado para realizar agregação paralela (*Scatter-Gather / Fan-Out*) em tempo real de **50 microsserviços e APIs parceiras** utilizando **Java 21 Virtual Threads (Project Loom)** e **Spring Boot 3.3**.

---

## 🛠️ Tecnologias Utilizadas

- **Java 21** (Virtual Threads `Thread.ofVirtual()` & Sealed Types)
- **Spring Boot 3.3.0** (`spring.threads.virtual.enabled=true`)
- **Spring Boot Actuator** (Métricas de observabilidade & Prometheus)
- **Docker & Docker Compose** (Multi-stage build otimizado com usuário `appuser` não-root)
- **k6 (Grafana)** para testes de estresse e carga massiva
- **JUnit 5 & AssertJ** para suíte de testes unitários automatizados

---

## 🏛️ Arquitetura e Solução de Concorrência

### 1. Concorrência Leve com Virtual Threads (Project Loom)
Em arquiteturas tradicionais com *Platform Threads* (Threads do Sistema Operacional), cada chamada I/O bloqueante (ex: HTTP/REST) consome e trava 1 Thread do SO. Em alta concorrência, o custo de *context switching* e o limite de Threads estouram a memória RAM.

**Solução com Virtual Threads:**  
- Quando a aplicação executa um `Thread.sleep()` ou chamada de rede para um parceiro bancário, a Virtual Thread é **desmontada do Carrier Thread (OS Thread)** sem bloquear a CPU.
- É possível manter **dezenas de milhares de requisições simultâneas** agregando 50 parceiros por requisição com consumo mínimo de memória.

### 2. Padrão Scatter-Gather (Fan-Out / Fan-In)
- **Scatter (Fan-Out):** A requisição do cliente é disparada em paralelo para os 50 microsserviços fictícios (Contas, Cartões, Investimentos, Credit Score, Cripto, Seguros, Milhas, etc.).
- **Fan-In & SLA Budget:** A engine aguarda as respostas paralelas respeitando um **SLA Timeout de borda** (ex: 1.500ms). Se um parceiro atrasar ou falhar, o agregador realiza *graceful degradation* e retorna a parte bem-sucedida do portfólio.

### 3. Engine de Benchmark Embutido
Incluído endpoint `/api/v1/aggregator/benchmark` que compara lado a lado o desempenho entre:
- **Platform Threads (Classic ThreadPool)**
- **Virtual Threads (Java 21 Project Loom)**

---

## 📑 Endpoints da API

Base URL: `http://localhost:8081/api/v1/aggregator`

| Método | Endpoint | Descrição | Parâmetros / Exemplo |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/aggregator/dashboard/{userId}` | Agregação completa (50 parceiros em paralelo) | `?timeoutMs=1500` |
| `GET` | `/api/v1/aggregator/quick-summary/{userId}` | Resumo rápido dos N parceiros prioritários | `?topCount=5&timeoutMs=1000` |
| `POST` | `/api/v1/aggregator/benchmark` | Executa benchmark comparativo de concorrência | `?requests=20` |
| `GET` | `/api/v1/aggregator/partners` | Lista metadados dos 50 microsserviços | N/A |
| `GET` | `/actuator/health` | Health Check da aplicação Spring Boot | N/A |

---

## 📊 Exemplo de Resposta de Agregação

`GET /api/v1/aggregator/dashboard/USER-9988`

```json
{
  "userId": "USER-9988",
  "timestamp": "2026-07-30T19:00:00Z",
  "totalExecutionTimeMs": 624,
  "totalServicesQueried": 50,
  "successfulServicesCount": 49,
  "failedServicesCount": 1,
  "partnerResults": [
    {
      "providerId": "PARTNER-01-ACCOUNTS",
      "category": "ACCOUNTS",
      "status": "SUCCESS",
      "latencyMs": 85,
      "payload": {
        "userId": "USER-9988",
        "balanceOrValue": 45200.0,
        "currency": "BRL"
      }
    }
  ]
}
```

---

## 🚀 Como Executar o Projeto

### 1. Subir o Ambiente com Docker Compose
```bash
docker compose up --build -d
```
A API estará disponível na porta `8081`.

### 2. Testar o Endpoint no Terminal
```bash
curl -X GET "http://localhost:8081/api/v1/aggregator/dashboard/USER-123"
```

### 3. Rodar o Benchmark Comparativo (Virtual Threads vs Platform Threads)
```bash
curl -X POST "http://localhost:8081/api/v1/aggregator/benchmark?requests=15"
```

### 4. Executar o Teste de Carga k6
```bash
docker run --rm -i --net=host grafana/k6 run - < k6/load-test.js
```

---

## 🧹 Parando os Serviços
```bash
docker compose down
```
