package com.campuspath.model.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * View object returned when querying a student's schedule.
 * Requirements: 5.4
 */
@Data
public class CourseVO {
    private String courseCode;
    private String courseName;
    private String teacherName;
    private BigDecimal credit;
    private String courseType;
    private String timeDescription;
    private String selectStatus;
}
