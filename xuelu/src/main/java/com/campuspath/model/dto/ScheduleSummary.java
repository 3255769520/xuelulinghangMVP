package com.campuspath.model.dto;

import java.util.List;

/**
 * API response DTO returned after a successful pipeline run.
 * Requirements: 5.2
 */
public record ScheduleSummary(
        String termName,
        int totalStudentsScheduled,
        int totalCoursesAssigned,
        List<String> warnings
) {}
