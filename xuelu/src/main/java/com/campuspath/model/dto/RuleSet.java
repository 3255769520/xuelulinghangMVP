package com.campuspath.model.dto;

import java.util.List;

/**
 * Scheduling constraints loaded from a JSON request body.
 * Requirements: 1.1
 */
public record RuleSet(
        double maxCredits,
        double minElectiveCredits,
        List<String> mandatoryCourseCodes
) {}
