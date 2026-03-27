package com.campuspath.controller;

import com.campuspath.common.core.Result;
import com.campuspath.mapper.StudentMapper;
import com.campuspath.model.entity.Student;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Student query endpoints.
 * GET /api/students?enrollmentYear=2024
 */
@RestController
@RequestMapping("/api/students")
@RequiredArgsConstructor
public class StudentController {

    private final StudentMapper studentMapper;

    /**
     * Returns students filtered by enrollment year.
     * Used by the frontend to preview which students will be scheduled.
     */
    @GetMapping
    public Result<List<Student>> listByEnrollmentYear(
            @RequestParam(required = false) Integer enrollmentYear) {
        List<Student> students = enrollmentYear != null
                ? studentMapper.selectByEnrollmentYear(enrollmentYear)
                : List.of();
        return Result.ok(students);
    }
}
