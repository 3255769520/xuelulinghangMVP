package com.campuspath.model.entity;

import lombok.Data;

/**
 * Maps to the schedule_result table.
 * Requirements: 3.5, 7.1
 */
@Data
public class ScheduleResult {
    private Long id;
    private Long studentId;
    private Long courseId;
    private String termName;
    private String selectStatus;  // "SELECTED"
}
