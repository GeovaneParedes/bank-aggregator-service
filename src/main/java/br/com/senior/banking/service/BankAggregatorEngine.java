package br.com.senior.banking.service;

import br.com.senior.banking.model.CustomerDashboard;
import br.com.senior.banking.model.PartnerResponse;
import br.com.senior.banking.partner.MockPartnerRegistry;
import br.com.senior.banking.partner.MockPartnerRegistry.PartnerMetadata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.stream.Collectors;

@Service
public class BankAggregatorEngine {

    private static final Logger log = LoggerFactory.getLogger(BankAggregatorEngine.class);

    private final MockPartnerRegistry partnerRegistry;

    public BankAggregatorEngine(MockPartnerRegistry partnerRegistry) {
        this.partnerRegistry = partnerRegistry;
    }

    /**
     * Agrega dados de 50 microsserviços bancários em paralelo utilizando Java 21 Virtual Threads.
     * Aplica controle de SLA (Timeout máximo global) para resiliência de borda.
     */
    public CustomerDashboard aggregateFullDashboard(String userId, long maxSlaTimeoutMs) {
        List<PartnerMetadata> partners = partnerRegistry.getAllPartners();
        return executeScatterGather(userId, partners, maxSlaTimeoutMs);
    }

    /**
     * Agrega apenas os N principais parceiros de alta prioridade.
     */
    public CustomerDashboard aggregateQuickSummary(String userId, int topCount, long maxSlaTimeoutMs) {
        List<PartnerMetadata> partners = partnerRegistry.getTopPartners(topCount);
        return executeScatterGather(userId, partners, maxSlaTimeoutMs);
    }

    private CustomerDashboard executeScatterGather(String userId, List<PartnerMetadata> partners, long maxSlaTimeoutMs) {
        long startTime = System.currentTimeMillis();
        log.info("Iniciando Fan-Out para {} parceiros do usuário [{}] usando Virtual Threads...", partners.size(), userId);

        // Executor baseado em Java 21 Virtual Threads (uma Virtual Thread leve por sub-tarefa de I/O)
        try (ExecutorService vThreadExecutor = Executors.newVirtualThreadPerTaskExecutor()) {
            
            // Dispara requisições paralelas (Scatter)
            List<CompletableFuture<PartnerResponse>> futures = partners.stream()
                    .map(partner -> CompletableFuture.supplyAsync(
                            () -> safeInvokePartner(partner, userId, maxSlaTimeoutMs),
                            vThreadExecutor
                    ))
                    .toList();

            // Aguarda a conclusão de todos ou até estourar o SLA global
            CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

            try {
                allOf.get(maxSlaTimeoutMs, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                log.warn("SLA Timeout ({}) ms atingido durante agregação para o usuário {}", maxSlaTimeoutMs, userId);
            } catch (Exception e) {
                log.error("Erro durante espera da agregação paralela: {}", e.getMessage());
            }

            // Coleta os resultados já concluídos (Fan-In)
            List<PartnerResponse> results = futures.stream()
                    .map(f -> {
                        if (f.isDone() && !f.isCompletedExceptionally()) {
                            try {
                                return f.getNow(null);
                            } catch (Exception ignored) {}
                        }
                        return new PartnerResponse("UNKNOWN", "SLA_TIMEOUT", "TIMEOUT", maxSlaTimeoutMs, Map.of("error", "Estouro de SLA global da requisição"));
                    })
                    .filter(r -> r != null)
                    .collect(Collectors.toList());

            long totalTime = System.currentTimeMillis() - startTime;

            int successCount = (int) results.stream().filter(r -> "SUCCESS".equalsIgnoreCase(r.status())).count();
            int failedCount = results.size() - successCount;

            log.info("Agregação concluída em {}ms | Sucessos: {} | Falhas/Timeouts: {}", totalTime, successCount, failedCount);

            return new CustomerDashboard(
                    userId,
                    Instant.now(),
                    totalTime,
                    partners.size(),
                    successCount,
                    failedCount,
                    results
            );
        }
    }

    private PartnerResponse safeInvokePartner(PartnerMetadata partner, String userId, long timeoutMs) {
        long start = System.currentTimeMillis();
        try {
            return partnerRegistry.invokePartner(partner, userId);
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            return new PartnerResponse(partner.id(), partner.category(), "FAILED", duration, Map.of("error", e.getMessage()));
        }
    }
}
