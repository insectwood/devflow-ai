package com.insectwood.devflow.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatusCode;

/** Common error body {@code {code, message_key, details?}} (basic design 8). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String messageKey, Object details) {

    static ErrorResponse of(String code, String messageKey) {
        return new ErrorResponse(code, messageKey, null);
    }

    static ErrorResponse forStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> of("UNAUTHENTICATED", "error.unauthenticated");
            case 403 -> of("FORBIDDEN", "error.forbidden");
            case 404 -> of("NOT_FOUND", "error.not_found");
            case 405 -> of("METHOD_NOT_ALLOWED", "error.method_not_allowed");
            case 415 -> of("UNSUPPORTED_MEDIA_TYPE", "error.unsupported_media_type");
            default -> status.is5xxServerError()
                    ? of("INTERNAL_ERROR", "error.internal")
                    : of("VALIDATION_ERROR", "error.validation");
        };
    }
}
