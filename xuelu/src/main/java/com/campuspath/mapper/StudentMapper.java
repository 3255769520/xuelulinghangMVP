package com.campuspath.mapper;

import com.campuspath.model.entity.Student;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * MyBatis mapper for student table.
 * Requirements: 2.5, 3.1
 */
@Mapper
public interface StudentMapper {

    /**
     * Batch insert a list of students.
     * Uses MyBatis foreach to generate a single multi-row INSERT.
     * Duplicate student_no rows are ignored via INSERT IGNORE.
     */
    void insertBatch(@Param("students") List<Student> students);

    /**
     * Select students whose enrollment year matches the sophomore filter:
     * currentAcademicYear - enrollmentYear + 1 == 2  →  enrollmentYear == currentAcademicYear - 1
     */
    List<Student> selectByEnrollmentYear(@Param("enrollmentYear") int enrollmentYear);
}
