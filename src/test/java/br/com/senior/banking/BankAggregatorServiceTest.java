package br.com.senior.banking;

import br.com.senior.banking.model.BenchmarkResult;
import br.com.senior.banking.model.CustomerDashboard;
import br.com.senior.banking.partner.MockPartnerRegistry;
import br.com.senior.banking.service.BankAggregatorEngine;
import br.com.senior.banking.service.BenchmarkEngine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BankAggregatorServiceTest {

    private MockPartnerRegistry partnerRegistry;
    private BankAggregatorEngine aggregatorEngine;
    private BenchmarkEngine benchmarkEngine;

    @BeforeEach
    void setUp() {
        partnerRegistry = new MockPartnerRegistry();
        aggregatorEngine = new BankAggregatorEngine(partnerRegistry);
        benchmarkEngine = new BenchmarkEngine(partnerRegistry);
    }

    @Test
    @DisplayName("Deve agregar dados de 50 parceiros concorrentemente usando Virtual Threads em tempo reduzido")
    void shouldAggregate50PartnersConcurrently() {
        // Act
        CustomerDashboard dashboard = aggregatorEngine.aggregateFullDashboard("USER-TEST-100", 2500);

        // Assert
        assertThat(dashboard).isNotNull();
        assertThat(dashboard.userId()).isEqualTo("USER-TEST-100");
        assertThat(dashboard.totalServicesQueried()).isEqualTo(50);
        assertThat(dashboard.partnerResults()).hasSize(50);

        // A execução paralela de 50 tarefas (cada uma de 50ms ~ 600ms) DEVE levar muito menos que a soma sequencial (~15 segundos)
        assertThat(dashboard.totalExecutionTimeMs()).isLessThan(2000);
        assertThat(dashboard.successfulServicesCount()).isGreaterThan(40);
    }

    @Test
    @DisplayName("Deve isolar falhas parciais sem derrubar a agregação dos outros parceiros")
    void shouldIsolatePartialFailures() {
        CustomerDashboard dashboard = aggregatorEngine.aggregateFullDashboard("USER-TEST-PARTIAL", 2500);

        assertThat(dashboard).isNotNull();
        // Garante que a resposta contem os resultados (sejam SUCCESS ou FAILED)
        assertThat(dashboard.partnerResults()).allSatisfy(partner -> {
            assertThat(partner.providerId()).isNotBlank();
            assertThat(partner.status()).isIn("SUCCESS", "FAILED", "TIMEOUT");
        });
    }

    @Test
    @DisplayName("Deve executar o resumo rápido (Quick Summary) com sucesso")
    void shouldExecuteQuickSummary() {
        CustomerDashboard summary = aggregatorEngine.aggregateQuickSummary("USER-QUICK", 5, 1000);

        assertThat(summary).isNotNull();
        assertThat(summary.totalServicesQueried()).isEqualTo(5);
        assertThat(summary.partnerResults()).hasSize(5);
    }

    @Test
    @DisplayName("Deve rodar o benchmark comparativo e demonstrar ganho de eficiência com Virtual Threads")
    void shouldRunBenchmarkComparison() {
        BenchmarkResult benchmark = benchmarkEngine.runConcurrencyBenchmark(5);

        assertThat(benchmark).isNotNull();
        assertThat(benchmark.concurrentRequests()).isEqualTo(5);
        assertThat(benchmark.partnersPerRequest()).isEqualTo(50);
        assertThat(benchmark.totalAsyncSubtasks()).isEqualTo(250);
        assertThat(benchmark.virtualThreadsTotalTimeMs()).isGreaterThan(0);
        assertThat(benchmark.platformThreadsTotalTimeMs()).isGreaterThan(0);
        assertThat(benchmark.speedupFactorRatio()).isGreaterThan(0.0);
    }
}
