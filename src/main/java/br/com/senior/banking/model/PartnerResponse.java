package br.com.senior.banking.model;

import java.util.Map;

/**
 * 💡 Modelo imutável de resposta individual de um parceiro bancário agregador.
 *
 * Decisão de Engenharia:
 * Usar `Map<String, Object>` no payload permite que este microsserviço agregue desde saldos de conta corrente
 * até cotações de criptomoedas e scores do Serasa de forma heterogênea sem acoplamento estrito a esquemas de terceiros.
 *
 * @param providerId Identificador único do parceiro (ex: PARTNER-01-ACCOUNTS).
 * @param category Categoria funcional (ACCOUNTS, CARDS, INVESTMENTS, etc).
 * @param status Estado final da chamada (SUCCESS, FAILED, TIMEOUT).
 * @param latencyMs Latência real da requisição em milissegundos.
 * @param payload Dados serializáveis retornados pela API parceira.
 *
 * @author Geovane Paredes
 */
public record PartnerResponse(
        String providerId,
        String category,
        String status,
        long latencyMs,
        Map<String, Object> payload
) {}
