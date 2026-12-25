package com.insectwood.devflow.web;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.insectwood.devflow.agent.AgentException;
import com.insectwood.devflow.agent.analysis.AnalysisException;
import com.insectwood.devflow.auth.InvalidSignupException;
import com.insectwood.devflow.auth.LoginFailedException;
import com.insectwood.devflow.auth.LoginIdTakenException;
import com.insectwood.devflow.common.InvalidFieldsException;
import com.insectwood.devflow.project.ProjectException;
import com.insectwood.devflow.requirement.RequirementLimitException;
import com.insectwood.devflow.workflow.ApprovalException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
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
    ResponseEntity<ErrorResponse> invalidFields(InvalidFieldsException e) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("VALIDATION_ERROR", "error.validation", e.getViolations()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> project(ProjectException e) {
        String code = e.getReason().name();
        HttpStatus status = switch (e.getReason()) {
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case ROLE_ALREADY_ASSIGNED, LAST_PM, DELIVERABLE_LOCKED, ROUTE_LOCKED, RUN_IN_PROGRESS ->
                    HttpStatus.CONFLICT;
        };
        return ResponseEntity.status(status)
                .body(ErrorResponse.of(code, "error." + code.toLowerCase(Locale.ROOT)));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> approval(ApprovalException e) {
        String code = e.getReason().name();
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(code, "error." + code.toLowerCase(Locale.ROOT), e.getDetails()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> agent(AgentException e) {
        String code = e.getCode().name();
        HttpStatus status = switch (e.getCode()) {
            case INPUT_TOO_LARGE -> HttpStatus.BAD_REQUEST;
            case GATE_NOT_PASSED, RUN_DISCARDED -> HttpStatus.CONFLICT;
            case LIMIT_EXCEEDED -> HttpStatus.TOO_MANY_REQUESTS;
            case AGENT_FAILED -> HttpStatus.BAD_GATEWAY;
            case LLM_NOT_CONFIGURED -> HttpStatus.SERVICE_UNAVAILABLE;
        };
        return ResponseEntity.status(status)
                .body(new ErrorResponse(code, "error." + code.toLowerCase(Locale.ROOT), e.getDetails()));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> analysis(AnalysisException e) {
        String code = e.getReason().name();
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.of(code, "error." + code.toLowerCase(Locale.ROOT)));
    }

    @ExceptionHandler
    ResponseEntity<ErrorResponse> requirementLimit(RequirementLimitException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse("REQUIREMENT_LIMIT", "error.requirement_limit",
                        Map.of("limit", e.getLimit())));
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

    /** A malformed ID or name in the URL points at nothing, so it is NOT_FOUND. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException e, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (e instanceof MethodArgumentTypeMismatchException mismatch
                && mismatch.getParameter().hasParameterAnnotation(PathVariable.class)) {
            return handleExceptionInternal(e, null, headers, HttpStatus.NOT_FOUND, request);
        }
        return super.handleTypeMismatch(e, headers, status, request);
    }

    /** Spring MVC's own errors (404, 405, 415, malformed JSON) keep their status. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return ResponseEntity.status(status).headers(headers).body(ErrorResponse.forStatus(status));
    }
}
