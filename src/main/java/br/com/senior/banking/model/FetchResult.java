package br.com.senior.banking.model;

/**
 * 💡 Fala Dev! Aqui no Bank Aggregator Service, nós abandonamos a prática de lançar exceções para fluxo de controle.
 * Lançar exceções em chamadas de I/O em massa (como consultar 50 parceiros bancários) é extremamente custoso para a JVM,
 * pois exige a captura e preenchimento da stack trace (fillInStackTrace).
 *
 * Em vez disso, adotamos o Result Pattern estritamente tipado utilizando Java 21 Sealed Interfaces e Records.
 *
 * Por que Sealed Interface?
 * 1. Garantia em Tempo de Compilação: O compilador Java sabe que APENAS 'Success' e 'Failure' podem implementar esta interface.
 * 2. Pattern Matching Exaustivo: Permite utilizar chamadas switch funcionais onde o compilador valida se tratamos todos os casos.
 * 3. Imutabilidade Absoluta: Records são imutáveis por padrão, garantindo thread-safety total quando repassados entre Virtual Threads.
 *
 * @param <T> Tipo do dado retornado em caso de sucesso.
 * @author Geovane Paredes
 */
public sealed interface FetchResult<T> permits FetchResult.Success, FetchResult.Failure {

    /**
     * Representa o retorno bem-sucedido de uma consulta a um parceiro bancário.
     *
     * @param data Conteúdo ou DTO retornado pelo parceiro.
     * @param durationMs Tempo de execução em milissegundos.
     */
    record Success<T>(T data, long durationMs) implements FetchResult<T> {}

    /**
     * Representa a falha ou timeout isolado de um parceiro bancário.
     *
     * @param providerName Identificador do parceiro (ex: PARTNER-01-ACCOUNTS).
     * @param errorMessage Mensagem explicativa da falha/SLA.
     * @param durationMs Tempo decorrido até a falha ser decretada.
     * @param cause Exceção original capturada (opcional).
     */
    record Failure<T>(String providerName, String errorMessage, long durationMs, Throwable cause) implements FetchResult<T> {}

    /**
     * Helper de conveniência para checar sucesso sem necessidade de casting.
     */
    default boolean isSuccess() {
        return this instanceof Success;
    }

    /**
     * Helper de conveniência para checar falha.
     */
    default boolean isFailure() {
        return this instanceof Failure;
    }
}
