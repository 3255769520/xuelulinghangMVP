package com.campuspath.model.dto;

/**
 * Carries a row-level parse warning from ExcelParser back to the caller.
 * Requirements: 2.4
 */
public record ParseWarning(int rowNumber, String fieldName, String reason) {

    @Override
    public String toString() {
        return "Row " + rowNumber + " [" + fieldName + "]: " + reason;
    }
}
