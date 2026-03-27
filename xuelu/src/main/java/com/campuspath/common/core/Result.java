package com.campuspath.common.core;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Unified API response envelope.
 *
 * Success:  { "code": 200, "message": "ok",   "data": <T>   }
 * Failure:  { "code": 4xx/5xx, "message": "...", "data": null }
 *
 * The {@code stage} field is only populated for BusinessException (HTTP 500) responses
 * so the caller knows which pipeline stage failed.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Result<T>(
        int code,
        String message,
        String stage,   // non-null only for BusinessException responses
        T data
) {
    public static <T> Result<T> ok(T data) {
        return new Result<>(200, "ok", null, data);
    }

    public static <T> Result<T> badRequest(String message) {
        return new Result<>(400, message, null, null);
    }

    public static <T> Result<T> serverError(String stage, String message) {
        return new Result<>(500, message, stage, null);
    }
}
