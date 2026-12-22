package com.insectwood.devflow.web;

import java.util.List;

import com.insectwood.devflow.auth.InvalidSignupException;
import com.insectwood.devflow.auth.LoginFailedException;
import com.insectwood.devflow.auth.LoginIdTakenException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Maps every error to the common body. Request values are never logged or echoed. */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    record FieldError(String field, String messageKey) {
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> invalidSignup(InvalidSignupException e) {
        List<FieldError> details = e.getFields().stream()
                .map(field -> new FieldError(field, "error.field." + field))
                .toList();
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("VALIDATION_ERROR", "error.validation", details));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> loginIdTaken(LoginIdTakenException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of("LOGIN_ID_TAKEN", "error.login_id_taken"));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> loginFailed(LoginFailedException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.of("UNAUTHENTICATED", "error.login_failed"));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> unexpected(Exception e) {
        log.error("Unexpected error", e);
        return ResponseEntity.internalServerError()
                .body(ErrorResponse.forStatus(HttpStatus.INTERNAL_SERVER_ERROR));
    }

    /** Spring MVC's own errors (404, 405, 415, malformed JSON) keep their status. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return ResponseEntity.status(status).headers(headers).body(ErrorResponse.forStatus(status));
    }
}
