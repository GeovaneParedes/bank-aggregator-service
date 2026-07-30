package br.com.senior.banking.controller;

import br.com.senior.banking.model.BenchmarkResult;
import br.com.senior.banking.model.CustomerDashboard;
import br.com.senior.banking.partner.MockPartnerRegistry;
import br.com.senior.banking.partner.MockPartnerRegistry.PartnerMetadata;
import br.com.senior.banking.service.BankAggregatorEngine;
import br.com.senior.banking.service.BenchmarkEngine;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/aggregator")
public class BankAggregatorController {

    private final BankAggregatorEngine aggregatorEngine;
    private final BenchmarkEngine benchmarkEngine;
    private final MockPartnerRegistry partnerRegistry;

    public BankAggregatorController(
            BankAggregatorEngine aggregatorEngine,
            BenchmarkEngine benchmarkEngine,
            MockPartnerRegistry partnerRegistry
    ) {
        this.aggregatorEngine = aggregatorEngine;
        this.benchmarkEngine = benchmarkEngine;
        this.partnerRegistry = partnerRegistry;
    }

    /**
     * Agregação completa de portfólio consultando 50 parceiros em paralelo via Virtual Threads.
     */
    @GetMapping("/dashboard/{userId}")
    public ResponseEntity<CustomerDashboard> getFullDashboard(
            @PathVariable String userId,
            @RequestParam(defaultValue = "1500") long timeoutMs
    ) {
        CustomerDashboard dashboard = aggregatorEngine.aggregateFullDashboard(userId, timeoutMs);
        return ResponseEntity.ok(dashboard);
    }

    /**
     * Resumo rápido agregando apenas os N parceiros de maior prioridade.
     */
    @GetMapping("/quick-summary/{userId}")
    public ResponseEntity<CustomerDashboard> getQuickSummary(
            @PathVariable String userId,
            @RequestParam(defaultValue = "5") int topCount,
            @RequestParam(defaultValue = "1000") long timeoutMs
    ) {
        CustomerDashboard summary = aggregatorEngine.aggregateQuickSummary(userId, topCount, timeoutMs);
        return ResponseEntity.ok(summary);
    }

    /**
     * Endpoint de Benchmark: Compara o desempenho entre Platform Threads (Pool Fixo) vs Virtual Threads (Project Loom).
     */
    @PostMapping("/benchmark")
    public ResponseEntity<BenchmarkResult> runBenchmark(
            @RequestParam(defaultValue = "15") int requests
    ) {
        BenchmarkResult result = benchmarkEngine.runConcurrencyBenchmark(requests);
        return ResponseEntity.ok(result);
    }

    /**
     * Lista os 50 microsserviços/provedores fictícios configurados.
     */
    @GetMapping("/partners")
    public ResponseEntity<List<PartnerMetadata>> listPartners() {
        return ResponseEntity.ok(partnerRegistry.getAllPartners());
    }
}
