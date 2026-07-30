package br.com.senior.banking.model;

import java.time.Instant;
import java.util.List;

public record CustomerDashboard(
        String userId,
        Instant timestamp,
        long totalExecutionTimeMs,
        int totalServicesQueried,
        int successfulServicesCount,
        int failedServicesCount,
        List<PartnerResponse> partnerResults
) {}
