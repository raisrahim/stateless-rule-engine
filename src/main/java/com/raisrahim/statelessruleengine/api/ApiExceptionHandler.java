package com.raisrahim.statelessruleengine.api;

import com.raisrahim.statelessruleengine.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
@Slf4j
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String PROP_ERROR_CODE = "errorCode";

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(ApiException exception) {
        logClientError(exception.getStatus(), exception.getErrorCode(), exception);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.getStatus(), exception.getMessage());
        problem.setProperty(PROP_ERROR_CODE, exception.getErrorCode());
        return ResponseEntity.status(exception.getStatus()).body(problem);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (body instanceof ProblemDetail problem) {
            problem.setProperty(PROP_ERROR_CODE, HttpStatus.valueOf(status.value()).name());
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    private void logClientError(HttpStatus status, String errorCode, Exception exception) {
        log.info("Handled client error: status={} errorCode={} rootCauseMessage={}", status.value(), errorCode,
                ExceptionUtils.getRootCauseMessage(exception));
    }
}
