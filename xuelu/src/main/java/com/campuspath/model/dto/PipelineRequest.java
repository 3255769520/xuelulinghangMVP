package com.campuspath.model.dto;

/**
 * API input DTO for triggering the full scheduling pipeline.
 * Requirements: 5.1
 */
public record PipelineRequest(
        String termName,
        int currentAcademicYear,   // e.g. 2025 for the 2025-2026 academic year
        RuleSet ruleSet,           // provided as JSON; no PDF file needed
        String courseExcelPath,
        String studentExcelPath
) {}
