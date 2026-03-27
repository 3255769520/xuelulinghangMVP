package com.campuspath.exception;

import com.campuspath.common.core.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Centralised exception → HTTP response mapping.
 *
 * | Exception               | HTTP | Body fields                        |
 * |-------------------------|------|------------------------------------|
 * | IllegalArgumentException| 400  | code, message                      |
 * | BusinessException       | 500  | code, message, stage               |
 * | Exception (catch-all)   | 500  | code, message                      |
 *
 * Requirements: 1.2, 5.3
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles validation failures from RuleSetLoader and any other
     * IllegalArgumentException thrown in the pipeline.
     * Returns HTTP 400 with the exception message.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Result<Void>> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Bad request: {}", ex.getMessage());
        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(Result.badRequest(ex.getMessage()));
    }

    /**
     * Handles pipeline stage failures (DB writes, scheduling errors, etc.).
     * Returns HTTP 500 with the stage name and error message so the caller
     * knows exactly where the pipeline broke.
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> handleBusinessException(BusinessException ex) {
        log.error("Pipeline failure at stage [{}]: {}", ex.getStage(), ex.getMessage(), ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.serverError(ex.getStage(), ex.getMessage()));
    }

    /**
     * Catch-all for unexpected exceptions — prevents stack traces leaking to clients.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> handleGeneral(Exception ex) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Result.serverError(null, "An unexpected error occurred"));
    }
}
