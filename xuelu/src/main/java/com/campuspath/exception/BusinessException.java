package com.campuspath.exception;

/**
 * Thrown when a recoverable pipeline stage fails (e.g. DB write error).
 * Carries a {@code stage} identifier so the API response can tell the caller
 * exactly which stage failed.
 *
 * Stage constants (use these to avoid magic strings):
 *   RULE_VALIDATION, EXCEL_PARSE, DB_PERSIST, SCHEDULING
 *
 * Requirements: 5.3
 */
public class BusinessException extends RuntimeException {

    private final String stage;

    public BusinessException(String stage, String message) {
        super(message);
        this.stage = stage;
    }

    public BusinessException(String stage, String message, Throwable cause) {
        super(message, cause);
        this.stage = stage;
    }

    public String getStage() {
        return stage;
    }

    // ── Stage name constants ──────────────────────────────────────────────────

    public static final String STAGE_RULE_VALIDATION = "RULE_VALIDATION";
    public static final String STAGE_EXCEL_PARSE     = "EXCEL_PARSE";
    public static final String STAGE_DB_PERSIST      = "DB_PERSIST";
    public static final String STAGE_SCHEDULING      = "SCHEDULING";
}
