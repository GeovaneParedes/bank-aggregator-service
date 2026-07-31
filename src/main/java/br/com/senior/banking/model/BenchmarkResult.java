package br.com.senior.banking.model;

/**
 * 💡 Modelo de resultado do Benchmark Live comparando Platform Threads vs Virtual Threads.
 *
 * Fornece evidência empírica das vantagens do Project Loom no Java 21 em cenários de I/O intensivo.
 *
 * @param concurrentRequests Número de requisições simultâneas disparadas no teste.
 * @param partnersPerRequest Número de parceiros bancários consultados por requisição (50).
 * @param totalAsyncSubtasks Total acumulado de sub-tarefas de I/O em paralelo.
 * @param platformThreadsTotalTimeMs Tempo total levado utilizando ThreadPool tradicional de OS Threads.
 * @param platformThreadsAvgRequestTimeMs Média por requisição nas Platform Threads.
 * @param platformThreadsCarrierOrActiveThreads Threads ativas registradas na JVM (OS Threads).
 * @param virtualThreadsTotalTimeMs Tempo total levado utilizando Java 21 Virtual Threads.
 * @param virtualThreadsAvgRequestTimeMs Média por requisição nas Virtual Threads.
 * @param virtualThreadsCarrierOrActiveThreads Threads ativas na JVM durante as Virtual Threads.
 * @param speedupFactorRatio Fator multiplicador de ganho de performance (ex: 5.47x).
 * @param efficiencySummary Texto explicativo detalhando o ganho de throughput.
 *
 * @author Geovane Paredes
 */
public record BenchmarkResult(
        int concurrentRequests,
        int partnersPerRequest,
        int totalAsyncSubtasks,

        // Métricas das Platform Threads
        long platformThreadsTotalTimeMs,
        double platformThreadsAvgRequestTimeMs,
        long platformThreadsCarrierOrActiveThreads,

        // Métricas das Virtual Threads (Project Loom)
        long virtualThreadsTotalTimeMs,
        double virtualThreadsAvgRequestTimeMs,
        long virtualThreadsCarrierOrActiveThreads,

        // Multiplicador de Desempenho
        double speedupFactorRatio,
        String efficiencySummary
) {}
