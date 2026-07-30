package br.com.senior.banking.model;

/**
 * Result Pattern utilizando Java 21 Sealed Interfaces & Records.
 * Permite pattern matching exaustivo e tratamento funcional de falhas parciais.
 */
public sealed interface FetchResult<T> permits FetchResult.Success, FetchResult.Failure {

    record Success<T>(T data, long durationMs) implements FetchResult<T> {}

    record Failure<T>(String providerName, String errorMessage, long durationMs, Throwable cause) implements FetchResult<T> {}

    default boolean isSuccess() {
        return this instanceof Success;
    }

    default boolean isFailure() {
        return this instanceof Failure;
    }
}
