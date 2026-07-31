package br.com.senior.banking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 💡 Fala Dev! Ponto de entrada da aplicação Bank Aggregator Service.
 *
 * Esta aplicação roda sobre o Spring Boot 3.3.0 e Java 21.
 * Toda a infraestrutura de servlets (Tomcat embutido) está configurada para utilizar Virtual Threads nativamente
 * através do parâmetro `spring.threads.virtual.enabled=true` no arquivo application.yml.
 *
 * @author Geovane Paredes
 */
@SpringBootApplication
public class BankAggregatorApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankAggregatorApplication.class, args);
    }
}
