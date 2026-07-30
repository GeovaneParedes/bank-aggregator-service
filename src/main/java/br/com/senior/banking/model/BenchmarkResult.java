package br.com.senior.banking.model;

public record BenchmarkResult(
        int concurrentRequests,
        int partnersPerRequest,
        int totalAsyncSubtasks,

        // Platform Threads Metrics
        long platformThreadsTotalTimeMs,
        double platformThreadsAvgRequestTimeMs,
        long platformThreadsCarrierOrActiveThreads,

        // Virtual Threads Metrics
        long virtualThreadsTotalTimeMs,
        double virtualThreadsAvgRequestTimeMs,
        long virtualThreadsCarrierOrActiveThreads,

        // Performance Improvement
        double speedupFactorRatio,
        String efficiencySummary
) {}
