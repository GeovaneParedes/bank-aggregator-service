package br.com.senior.banking.partner;

import br.com.senior.banking.model.PartnerResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Component
public class MockPartnerRegistry {

    private static final Logger log = LoggerFactory.getLogger(MockPartnerRegistry.class);

    public record PartnerMetadata(String id, String category, int minLatencyMs, int maxLatencyMs, double failureRate) {}

    private final List<PartnerMetadata> registeredPartners = new ArrayList<>();

    public MockPartnerRegistry() {
        initialize50Partners();
    }

    private void initialize50Partners() {
        String[] categories = {"ACCOUNTS", "CARDS", "LOANS", "INVESTMENTS", "CRYPTO", "CREDIT_SCORE", "OPEN_BANKING", "INSURANCE", "LOYALTY", "TAX_AUDIT"};
        
        for (int i = 1; i <= 50; i++) {
            String category = categories[(i - 1) % categories.length];
            String id = String.format("PARTNER-%02d-%s", i, category);
            
            // Simula variabilidade de latência: de 50ms (rápido) até 600ms (legado mais lento)
            int minLatency = 40 + (i * 5);
            int maxLatency = minLatency + 150 + (i * 8);
            
            // 5% dos provedores têm instabilidade simulada para testar resiliência
            double failureRate = (i % 10 == 0) ? 0.20 : 0.02;

            registeredPartners.add(new PartnerMetadata(id, category, minLatency, maxLatency, failureRate));
        }
        log.info("Registrados 50 microserviços/provedores bancários fictícios no MockPartnerRegistry.");
    }

    public List<PartnerMetadata> getAllPartners() {
        return List.copyOf(registeredPartners);
    }

    public List<PartnerMetadata> getTopPartners(int count) {
        return registeredPartners.subList(0, Math.min(count, registeredPartners.size()));
    }

    public PartnerResponse invokePartner(PartnerMetadata partner, String userId) {
        long start = System.currentTimeMillis();
        int latency = ThreadLocalRandom.current().nextInt(partner.minLatencyMs(), partner.maxLatencyMs() + 1);

        try {
            // Em Virtual Threads, o Thread.sleep desmonta a Virtual Thread do Carrier Thread sem bloquear nenhuma thread do SO!
            Thread.sleep(latency);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            long duration = System.currentTimeMillis() - start;
            return new PartnerResponse(partner.id(), partner.category(), "TIMEOUT", duration, Map.of("error", "Interrompido por Timeout SLA"));
        }

        long duration = System.currentTimeMillis() - start;

        // Simula falha aleatória se atingir a taxa de erro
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

        // Mock Payload rico por categoria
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
