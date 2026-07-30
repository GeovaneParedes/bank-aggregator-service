package br.com.senior.banking.model;

import java.util.Map;

public record PartnerResponse(
        String providerId,
        String category,
        String status, // "SUCCESS", "FAILED", "TIMEOUT"
        long latencyMs,
        Map<String, Object> payload
) {}
