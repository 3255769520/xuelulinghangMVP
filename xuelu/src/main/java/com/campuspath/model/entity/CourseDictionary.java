package com.campuspath.model.entity;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Maps to the course_dictionary table.
 * Pure DB entity — no BitSet conversion here.
 *
 * DB persistence strategy for time slots:
 *   timeSlotMaskStr — VARCHAR(84) column storing a binary '0'/'1' string (MyBatis-mapped).
 *   BitSet conversion is done once in the service layer and cached in CourseView.
 *
 * Requirements: 2.1, 2.3
 */
@Data
public class CourseDictionary {
    private Long id;
    private String courseCode;
    private String courseName;
    private String teacherName;
    private BigDecimal credit;
    private String courseType;        // "MANDATORY" | "ELECTIVE"
    private String timeSlotMaskStr;   // persisted: 84-char binary string, e.g. "110000..."
    private String timeDescription;   // human-readable, e.g. "周一1-2节"
}
