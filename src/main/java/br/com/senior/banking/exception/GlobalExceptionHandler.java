package br.com.senior.banking.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

/**
 * 💡 Fala Dev! Tratamento global de exceções para garantir padronização dos contratos HTTP da API.
 *
 * Captura qualquer exceção não tratada na camada de Controller e retorna um JSON legível e estruturado
 * evitando vazamento de stack traces internas para o cliente ou atacantes.
 *
 * @author Geovane Paredes
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        Map<String, Object> errorPayload = Map.of(
                "timestamp", Instant.now().toString(),
                "status", HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "error", "Erro Interno do Servidor",
                "message", ex.getMessage() != null ? ex.getMessage() : "Ocorreu um erro inesperado"
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorPayload);
    }
}
