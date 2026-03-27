package com.campuspath.model.entity;

import lombok.Data;

/**
 * Maps to the student table.
 * Requirements: 2.2
 */
@Data
public class Student {
    private Long id;
    private String studentNo;
    private String realName;
    private String major;
    private int enrollmentYear;
}
