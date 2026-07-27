package br.com.dti.drones.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException exception) {
        return response(exception.status(), exception.codigo(), exception.getMessage(), List.of());
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ErrorResponse> handleInvalid(Exception exception) {
        List<String> detalhes = exception instanceof MethodArgumentNotValidException validationException
                ? validationException.getBindingResult().getFieldErrors().stream().map(this::fieldMessage).toList()
                : List.of();
        String mensagem = exception instanceof HttpMessageNotReadableException
                ? "Corpo da requisição inválido."
                : exception instanceof MethodArgumentNotValidException ? "Campos obrigatórios ausentes ou inválidos." : exception.getMessage();
        return response(HttpStatus.BAD_REQUEST, "ENTRADA_INVALIDA", mensagem, detalhes);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception exception) {
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO", "Ocorreu um erro inesperado.", List.of());
    }

    private String fieldMessage(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus status, String codigo, String mensagem, List<String> detalhes) {
        return ResponseEntity.status(status).body(new ErrorResponse(status.value(), codigo, mensagem, detalhes));
    }

    public record ErrorResponse(int status, String codigo, String mensagem, List<String> detalhes) {
    }
}
