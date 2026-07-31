package br.com.senior.banking.partner;

import br.com.senior.banking.model.PartnerResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 💡 Fala Dev! Este componente simula um ecossistema de 50 microsserviços parceiros no ecossistema Open Banking / Financial Aggregation.
 *
 * Conceito Importante de Engenharia:
 * Em um ambiente real de agregação (ex: Guiabolso, Serasa, Nubank Open Finance), cada consulta a um parceiro terceiro
 * é uma chamada HTTP/REST que envolve latência de rede e tempos imprevisíveis de resposta.
 *
 * Como simulamos isso no Java 21?
 * 1. Latência realista: Cada provedor possui uma faixa de latência (de 40ms a 700ms).
 * 2. Virtual Thread Unmounting: Quando invocamos `Thread.sleep(latency)`, no Java 21 com Virtual Threads,
 *    a thread virtual NÃO trava a thread do Sistema Operacional (Carrier Thread). Ela é simplesmente "desanexada" (unmounted),
 *    liberando a thread da CPU para processar outras tarefas enquanto o timer de sleep aguarda no relógio de eventos da JVM!
 * 3. ThreadLocalRandom: Utilizamos `ThreadLocalRandom.current()` em vez de `java.util.Random` global, evitando contenção
 *    de sincronização e travamentos de lock entre milhares de threads concorrentes.
 *
 * @author Geovane Paredes
 */
@Component
public class MockPartnerRegistry {

    private static final Logger log = LoggerFactory.getLogger(MockPartnerRegistry.class);

    /**
     * Metadados configuráveis de um parceiro bancário simulado.
     */
    public record PartnerMetadata(String id, String category, int minLatencyMs, int maxLatencyMs, double failureRate) {}

    private final List<PartnerMetadata> registeredPartners = new ArrayList<>();

    public MockPartnerRegistry() {
        initialize50Partners();
    }

    /**
     * Inicializa os 50 microsserviços distribuídos em 10 categorias financeiras distintas:
     * Contas, Cartões, Empréstimos, Investimentos, Cripto, Credit Score, Open Banking, Seguros, Milhas e Auditoria Fiscal.
     */
    private void initialize50Partners() {
        String[] categories = {
                "ACCOUNTS", "CARDS", "LOANS", "INVESTMENTS", "CRYPTO",
                "CREDIT_SCORE", "OPEN_BANKING", "INSURANCE", "LOYALTY", "TAX_AUDIT"
        };
        
        for (int i = 1; i <= 50; i++) {
            String category = categories[(i - 1) % categories.length];
            String id = String.format("PARTNER-%02d-%s", i, category);
            
            // Simulação de latências heterogêneas: do serviço rápido ao legado COBOL mais lento
            int minLatency = 40 + (i * 5);
            int maxLatency = minLatency + 150 + (i * 8);
            
            // 5% dos provedores possuem instabilidade simulada para testar o isolamento de falha
            double failureRate = (i % 10 == 0) ? 0.20 : 0.02;

            registeredPartners.add(new PartnerMetadata(id, category, minLatency, maxLatency, failureRate));
        }
        log.info("Registrados 50 microserviços/provedores bancários fictícios no MockPartnerRegistry com sucesso.");
    }

    public List<PartnerMetadata> getAllPartners() {
        return List.copyOf(registeredPartners);
    }

    public List<PartnerMetadata> getTopPartners(int count) {
        return registeredPartners.subList(0, Math.min(count, registeredPartners.size()));
    }

    /**
     * Invoca um parceiro bancário simulando latência de rede e taxa de erro.
     *
     * @param partner Metadados do parceiro a ser consultado.
     * @param userId ID do usuário para o qual a consulta está sendo feita.
     * @return Resposta padronizada em PartnerResponse.
     */
    public PartnerResponse invokePartner(PartnerMetadata partner, String userId) {
        long start = System.currentTimeMillis();
        int latency = ThreadLocalRandom.current().nextInt(partner.minLatencyMs(), partner.maxLatencyMs() + 1);

        try {
            // Em Virtual Threads, este sleep DESMONTA a Virtual Thread sem bloquear NENHUMA Thread do SO!
            Thread.sleep(latency);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            long duration = System.currentTimeMillis() - start;
            return new PartnerResponse(partner.id(), partner.category(), "TIMEOUT", duration, Map.of("error", "Interrompido por Timeout de SLA"));
        }

        long duration = System.currentTimeMillis() - start;

        // Simula falha esporádica de serviço externo para validar resiliência do agregador
        if (ThreadLocalRandom.current().nextDouble() < partner.failureRate()) {
            log.warn("Simulando falha de comunicação com [{}] para o usuário {}", partner.id(), userId);
            return new PartnerResponse(
                    partner.id(),
                    partner.category(),
                    "FAILED",
                    duration,
                    Map.of("error", "Falha HTTP 503 / Timeout de conexão com o parceiro bancário")
            );
        }

        // Payload simulado rico em dados financeiros
        Map<String, Object> payload = Map.of(
                "userId", userId,
                "provider", partner.id(),
                "status", "ACTIVE",
                "balanceOrValue", Math.round(1000 + ThreadLocalRandom.current().nextDouble() * 50000),
                "currency", "BRL",
                "lastUpdated", System.currentTimeMillis()
        );

        return new PartnerResponse(partner.id(), partner.category(), "SUCCESS", duration, payload);
    }
}
