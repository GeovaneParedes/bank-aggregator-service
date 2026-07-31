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

/**
 * 💡 Fala Dev! Este é o CORAÇÃO do Bank Aggregator Service.
 *
 * Arquitetura e Decisão de Design:
 * Quando um cliente abre o aplicativo bancário, precisamos carregar todo o seu ecossistema financeiro (50 APIs parceiras).
 * Se fizéssemos isso de forma sequencial, com cada API levando ~300ms, o tempo total seria 50 * 300ms = 15 SEGUNDOS! O usuário fecharia o app.
 *
 * Como resolvemos isso aqui?
 * 1. Padrão Scatter-Gather (Fan-Out / Fan-In):
 *    - **Scatter (Fan-Out):** Disparamos 50 chamadas assíncronas simultâneas, uma para cada parceiro bancário.
 *    - **Fan-In:** Aguardamos e consolidamos todos os resultados em um único DTO (`CustomerDashboard`).
 *
 * 2. Por que Java 21 Virtual Threads (`Executors.newVirtualThreadPerTaskExecutor()`)?
 *    - Em um ThreadPool clássico de 50 Threads do SO, se recebermos 100 requisições simultâneas de clientes,
 *      precisaríamos de 100 * 50 = 5.000 Threads do SO! A JVM estouraria a memória RAM (OOM) rapidamente.
 *    - Com Virtual Threads do Java 21, criar 5.000 ou 50.000 Virtual Threads custa apenas alguns megabytes de RAM!
 *    - Não precisamos escrever código reativo complexo e difícil de debugar (WebFlux / RxJava / Mono / Flux).
 *      Escrevemos código imperativo simples, síncrono e fácil de manter, mantendo a performance reativa!
 *
 * 3. SLA Budget & Resilience (Resiliência de Borda):
 *    - Não deixamos uma API parceira travada prender a requisição do usuário infinitamente.
 *    - Utilizamos `CompletableFuture.allOf(...).get(maxSlaTimeoutMs, TimeUnit.MILLISECONDS)` para impor um orçamento rígido de tempo.
 *
 * @author Geovane Paredes
 */
@Service
public class BankAggregatorEngine {

    private static final Logger log = LoggerFactory.getLogger(BankAggregatorEngine.class);

    private final MockPartnerRegistry partnerRegistry;

    public BankAggregatorEngine(MockPartnerRegistry partnerRegistry) {
        this.partnerRegistry = partnerRegistry;
    }

    /**
     * Agrega o portfólio completo do cliente consultando os 50 parceiros bancários em paralelo.
     *
     * @param userId ID do cliente.
     * @param maxSlaTimeoutMs Tempo máximo limite em ms (SLA Budget).
     * @return Dashboard com todos os parceiros consultados e métricas de execução.
     */
    public CustomerDashboard aggregateFullDashboard(String userId, long maxSlaTimeoutMs) {
        List<PartnerMetadata> partners = partnerRegistry.getAllPartners();
        return executeScatterGather(userId, partners, maxSlaTimeoutMs);
    }

    /**
     * Agrega apenas os N principais parceiros de maior prioridade (ex: resumo rápido para tela inicial).
     *
     * @param userId ID do cliente.
     * @param topCount Número de parceiros prioritários (ex: 5).
     * @param maxSlaTimeoutMs SLA em ms.
     * @return Dashboard consolidado dos parceiros prioritários.
     */
    public CustomerDashboard aggregateQuickSummary(String userId, int topCount, long maxSlaTimeoutMs) {
        List<PartnerMetadata> partners = partnerRegistry.getTopPartners(topCount);
        return executeScatterGather(userId, partners, maxSlaTimeoutMs);
    }

    /**
     * Executa o padrão Fan-Out / Fan-In utilizando Virtual Threads.
     */
    private CustomerDashboard executeScatterGather(String userId, List<PartnerMetadata> partners, long maxSlaTimeoutMs) {
        long startTime = System.currentTimeMillis();
        log.info("Iniciando Fan-Out para {} parceiros do usuário [{}] utilizando Java 21 Virtual Threads...", partners.size(), userId);

        // Instancia um Executor leve baseado em Virtual Threads para este bloco de processamento
        try (ExecutorService vThreadExecutor = Executors.newVirtualThreadPerTaskExecutor()) {
            
            // 1. SCATTER (Fan-Out): Mapeia cada parceiro em uma tarefa executada em sua própria Virtual Thread
            List<CompletableFuture<PartnerResponse>> futures = partners.stream()
                    .map(partner -> CompletableFuture.supplyAsync(
                            () -> safeInvokePartner(partner, userId),
                            vThreadExecutor
                    ))
                    .toList();

            // 2. Aguarda a conclusão paralela de todas as Virtual Threads respeitando o orçamento de SLA
            CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));

            try {
                allOf.get(maxSlaTimeoutMs, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                log.warn("SLA Timeout ({}ms) atingido na agregação para o usuário {}", maxSlaTimeoutMs, userId);
            } catch (Exception e) {
                log.error("Exceção inesperada durante espera da agregação paralela: {}", e.getMessage());
            }

            // 3. FAN-IN: Coleta os resultados finalizados sem travar a requisição
            List<PartnerResponse> results = futures.stream()
                    .map(f -> {
                        if (f.isDone() && !f.isCompletedExceptionally()) {
                            try {
                                return f.getNow(null);
                            } catch (Exception ignored) {}
                        }
                        return new PartnerResponse(
                                "UNKNOWN",
                                "SLA_TIMEOUT",
                                "TIMEOUT",
                                maxSlaTimeoutMs,
                                Map.of("error", "Estouro de SLA global da requisição")
                        );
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

    /**
     * Invoca o parceiro de forma segura capturando exceções runtime sem quebrar as demais Virtual Threads.
     */
    private PartnerResponse safeInvokePartner(PartnerMetadata partner, String userId) {
        long start = System.currentTimeMillis();
        try {
            return partnerRegistry.invokePartner(partner, userId);
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - start;
            return new PartnerResponse(partner.id(), partner.category(), "FAILED", duration, Map.of("error", e.getMessage()));
        }
    }
}
