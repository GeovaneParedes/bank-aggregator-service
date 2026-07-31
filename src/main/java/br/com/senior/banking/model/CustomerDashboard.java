package br.com.senior.banking.model;

import java.time.Instant;
import java.util.List;

/**
 * 💡 DTO consolidado do Dashboard Financeiro do Cliente.
 *
 * Contém o portfólio completo agregado em paralelo, além de métricas de telemetria
 * em tempo real para permitir observabilidade no frontend e em gateways API.
 *
 * @param userId ID do cliente consultado.
 * @param timestamp Instante ISO-8601 da agregação.
 * @param totalExecutionTimeMs Tempo total de execução do Fan-Out/Fan-In (medido na borda).
 * @param totalServicesQueried Quantidade total de parceiros consultados (ex: 50).
 * @param successfulServicesCount Quantidade de parceiros que responderam com SUCCESS.
 * @param failedServicesCount Quantidade de parceiros que falharam ou estouraram SLA.
 * @param partnerResults Lista imutável dos resultados individuais por parceiro.
 *
 * @author Geovane Paredes
 */
public record CustomerDashboard(
        String userId,
        Instant timestamp,
        long totalExecutionTimeMs,
        int totalServicesQueried,
        int successfulServicesCount,
        int failedServicesCount,
        List<PartnerResponse> partnerResults
) {}
