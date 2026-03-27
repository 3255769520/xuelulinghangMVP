package com.campuspath.common.core;

import com.campuspath.model.dto.RuleSet;

/**
 * Loads a RuleSet from a JSON string.
 * Throws IllegalArgumentException if the JSON is malformed or missing required fields.
 * Requirements: 1.1, 1.2
 */
public interface RuleSetLoader {
    /**
     * Deserializes a JSON string into a validated RuleSet.
     *
     * @throws IllegalArgumentException if JSON is malformed or required fields are missing/invalid
     */
    RuleSet loadFromJson(String json);
}
