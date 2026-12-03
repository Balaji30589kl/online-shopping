package com.balaji.shoppinghub_backend.exception;

import java.time.LocalDateTime;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * The single JSON shape for every error the API returns, e.g.
 * <pre>{"timestamp":"...","status":400,"error":"Bad Request","message":"Validation failed",
 *  "path":"/api/products","fieldErrors":{"price":"must be greater than or equal to 0.01"}}</pre>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors) {
}
