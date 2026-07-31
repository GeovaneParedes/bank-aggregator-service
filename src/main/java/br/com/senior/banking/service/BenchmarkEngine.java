package br.com.senior.banking.service;

import br.com.senior.banking.model.BenchmarkResult;
import br.com.senior.banking.partner.MockPartnerRegistry;
import br.com.senior.banking.partner.MockPartnerRegistry.PartnerMetadata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/**
 * 💡 Fala Dev! Este componente de Benchmark serve para PROVAR na prática a diferença de performance.
 *
 * Como ele funciona?
 * Ele executa o exato mesmo cenário de estresse (ex: N requisições simultâneas consultando 50 parceiros de I/O) sob duas abordagens:
 *
 * 1. Abordagem Tradicional: Platform Threads (`Executors.newFixedThreadPool(50)`).
 *    - O sistema cria um pool limitado de 50 Threads reais do SO.
 *    - Quando chegam múltiplas requisições, as threads do pool entram em contenção e filas de espera.
 *
 * 2. Abordagem Java 21 Project Loom: Virtual Threads (`Executors.newVirtualThreadPerTaskExecutor()`).
 *    - Cada sub-tarefa de I/O ganha sua própria Virtual Thread leve.
 *    - As Virtual Threads se desmontam do Carrier Thread quando aguardam resposta de rede, liberando o processador.
 *
 * O resultado retorna métricas comparativas em milissegundos e o fator de aceleração (speedup ratio).
 *
 * @author Geovane Paredes
 */
@Service
public class BenchmarkEngine {

    private static final Logger log = LoggerFactory.getLogger(BenchmarkEngine.class);

    private final MockPartnerRegistry partnerRegistry;

    public BenchmarkEngine(MockPartnerRegistry partnerRegistry) {
        this.partnerRegistry = partnerRegistry;
    }

    /**
     * Executa o benchmark comparativo de concorrência.
     *
     * @param concurrentRequests Número de requisições simultâneas no teste (ex: 15).
     * @return Resultado detalhado do benchmark com comparações empíricas.
     */
    public BenchmarkResult runConcurrencyBenchmark(int concurrentRequests) {
        List<PartnerMetadata> partners = partnerRegistry.getAllPartners(); // 50 parceiros por requisição
        int totalSubtasks = concurrentRequests * partners.size();

        log.info("=== INICIANDO BENCHMARK DE CONCORRÊNCIA ===");
        log.info("Requisições Simultâneas: {} | Parceiros por req: {} | Subtarefas I/O totais: {}",
                concurrentRequests, partners.size(), totalSubtasks);

        // 1. Benchmark com Platform Threads (ThreadPool tradicional com 50 Threads do SO)
        ExecutorService platformPool = Executors.newFixedThreadPool(50);
        long platformStartTime = System.currentTimeMillis();
        long platformThreadsCountBefore = getActiveThreadCount();

        runTasksOnExecutor(concurrentRequests, partners, platformPool);
        platformPool.shutdown();

        long platformDurationMs = System.currentTimeMillis() - platformStartTime;
        double platformAvgTimeMs = (double) platformDurationMs / concurrentRequests;

        // 2. Benchmark com Virtual Threads (Project Loom - 1 Virtual Thread por I/O)
        long virtualStartTime = System.currentTimeMillis();
        long virtualThreadsCarrierCount;

        try (ExecutorService virtualPool = Executors.newVirtualThreadPerTaskExecutor()) {
            virtualThreadsCarrierCount = getActiveThreadCount();
            runTasksOnExecutor(concurrentRequests, partners, virtualPool);
        }

        long virtualDurationMs = System.currentTimeMillis() - virtualStartTime;
        double virtualAvgTimeMs = (double) virtualDurationMs / concurrentRequests;

        double speedupRatio = (double) platformDurationMs / Math.max(1, virtualDurationMs);

        String summary = String.format(
                "Virtual Threads executaram %d subtarefas de I/O em %dms (vs %dms das Platform Threads). Ganho de performance: %.2fx!",
                totalSubtasks, virtualDurationMs, platformDurationMs, speedupRatio
        );

        log.info("=== FIM DO BENCHMARK: {} ===", summary);

        return new BenchmarkResult(
                concurrentRequests,
                partners.size(),
                totalSubtasks,
                platformDurationMs,
                platformAvgTimeMs,
                platformThreadsCountBefore,
                virtualDurationMs,
                virtualAvgTimeMs,
                virtualThreadsCarrierCount,
                Math.round(speedupRatio * 100.0) / 100.0,
                summary
        );
    }

    private void runTasksOnExecutor(int concurrentRequests, List<PartnerMetadata> partners, ExecutorService executor) {
        List<Callable<Void>> tasks = new ArrayList<>();

        for (int req = 0; req < concurrentRequests; req++) {
            final String userId = "USER-BENCHMARK-" + req;
            tasks.add(() -> {
                List<Future<?>> subFutures = new ArrayList<>();
                for (PartnerMetadata partner : partners) {
                    subFutures.add(executor.submit(() -> partnerRegistry.invokePartner(partner, userId)));
                }
                for (Future<?> f : subFutures) {
                    try {
                        f.get();
                    } catch (Exception ignored) {}
                }
                return null;
            });
        }

        try {
            executor.invokeAll(tasks);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private long getActiveThreadCount() {
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();
        return threadBean.getThreadCount();
    }
}
