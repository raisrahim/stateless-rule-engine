package com.raisrahim.statelessruleengine.api;

import com.raisrahim.statelessruleengine.api.dto.RuleRequest;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger logger = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, String>> handleApiException(ApiException exception) {
        logClientError(exception.getStatus(), exception.getErrorCode());
        return ResponseEntity.status(exception.getStatus())
                .body(Map.of("errorCode", exception.getErrorCode(), "message", exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException exception) {
        boolean ruleRequest = exception.getBindingResult().getTarget() instanceof RuleRequest;
        HttpStatus status = ruleRequest ? HttpStatus.UNPROCESSABLE_ENTITY : HttpStatus.BAD_REQUEST;
        String errorCode = ruleRequest ? "RULE_VALIDATION_FAILED" : "INVALID_REQUEST";
        String message = exception.getBindingResult().getAllErrors().stream()
                .map(ObjectError::getDefaultMessage)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("Request validation failed");
        logClientError(status, errorCode);
        return ResponseEntity.status(status).body(Map.of("errorCode", errorCode, "message", message));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, String>> handleBadRequest(Exception exception) {
        logClientError(HttpStatus.BAD_REQUEST, "INVALID_REQUEST");
        return ResponseEntity.badRequest()
                .body(Map.of("errorCode", "INVALID_REQUEST", "message", "The request is invalid"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception exception) {
        logger.error("Unhandled API error", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("errorCode", "INTERNAL_ERROR", "message", "An unexpected error occurred"));
    }

    private void logClientError(HttpStatus status, String errorCode) {
        logger.info("Handled client error: status={} errorCode={}", status.value(), errorCode);
    }
}
