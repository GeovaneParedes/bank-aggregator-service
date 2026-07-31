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

/**
 * 💡 Fala Dev! Este REST Controller expõe as capacidades de agregação concorrente do Bank Aggregator Service.
 *
 * Como o Spring Boot 3.3 está configurado com `spring.threads.virtual.enabled=true` (no `application.yml`),
 * CADA REQUISIÇÃO HTTP recebida pelo servidor Tomcat embutido é atendida por uma Virtual Thread dedicada!
 *
 * Isso significa que a thread do Servlet container já é uma Virtual Thread leve antes mesmo de entrar nos métodos desta classe.
 *
 * @author Geovane Paredes
 */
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
     * Agregação completa de portfólio consultando os 50 parceiros bancários em paralelo via Virtual Threads.
     *
     * @param userId ID do cliente consultado.
     * @param timeoutMs Limite rígido de SLA em milissegundos (padrão 1500ms).
     * @return Dashboard consolidado contendo as 50 respostas ou falhas tratadas.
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
     *
     * @param userId ID do cliente.
     * @param topCount Número de parceiros de alta prioridade (padrão 5).
     * @param timeoutMs Limite de SLA em milissegundos.
     * @return Resumo simplificado do portfólio.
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
     * Dispara o benchmark ao vivo comparando Platform Threads vs Virtual Threads sob carga paralela.
     *
     * @param requests Quantidade de requisições simultâneas para o teste (padrão 15).
     * @return DTO com o resumo de performance e fator de ganho.
     */
    @PostMapping("/benchmark")
    public ResponseEntity<BenchmarkResult> runBenchmark(
            @RequestParam(defaultValue = "15") int requests
    ) {
        BenchmarkResult result = benchmarkEngine.runConcurrencyBenchmark(requests);
        return ResponseEntity.ok(result);
    }

    /**
     * Lista os metadados dos 50 microsserviços/provedores bancários fictícios cadastrados.
     *
     * @return Lista com id, categoria, faixa de latência e taxa de erro simulada.
     */
    @GetMapping("/partners")
    public ResponseEntity<List<PartnerMetadata>> listPartners() {
        return ResponseEntity.ok(partnerRegistry.getAllPartners());
    }
}
