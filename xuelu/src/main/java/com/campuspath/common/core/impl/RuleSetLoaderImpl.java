package com.campuspath.common.core.impl;

import com.campuspath.common.core.RuleSetLoader;
import com.campuspath.model.dto.RuleSet;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Deserializes a RuleSet from a JSON string and applies strict defensive validation.
 *
 * Validation rules (Requirements: 1.1, 1.2):
 *   - json must not be null or blank
 *   - maxCredits must be > 0
 *   - minElectiveCredits must be >= 0
 *   - mandatoryCourseCodes: null is normalized to empty list (never passed as null downstream)
 *
 * Any violation throws IllegalArgumentException, which the GlobalExceptionHandler
 * maps to HTTP 400.
 */
@Component
public class RuleSetLoaderImpl implements RuleSetLoader {

    private final ObjectMapper objectMapper;

    public RuleSetLoaderImpl(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public RuleSet loadFromJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Invalid rule parameters: ruleSet JSON must not be null or blank");
        }

        RuleSet raw;
        try {
            raw = objectMapper.readValue(json, RuleSet.class);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "Invalid rule parameters: failed to parse ruleSet JSON — " + e.getMessage(), e);
        }

        // Validate maxCredits
        if (raw.maxCredits() <= 0) {
            throw new IllegalArgumentException(
                    "Invalid rule parameters: maxCredits must be > 0, got " + raw.maxCredits());
        }

        // Validate minElectiveCredits
        if (raw.minElectiveCredits() < 0) {
            throw new IllegalArgumentException(
                    "Invalid rule parameters: minElectiveCredits must be >= 0, got " + raw.minElectiveCredits());
        }

        // Defensive null-guard: normalize null mandatoryCourseCodes to empty list
        List<String> mandatoryCodes = raw.mandatoryCourseCodes() != null
                ? raw.mandatoryCourseCodes()
                : Collections.emptyList();

        // Return a clean, validated RuleSet — safe to pass to the scheduling engine
        return new RuleSet(raw.maxCredits(), raw.minElectiveCredits(), mandatoryCodes);
    }
}
