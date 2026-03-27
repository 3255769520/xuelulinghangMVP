package com.campuspath.common.core;

import com.campuspath.model.dto.CourseView;
import com.campuspath.model.dto.RuleSet;
import com.campuspath.model.dto.ScheduleSummary;
import com.campuspath.model.entity.Student;

import java.util.List;

/**
 * Applies the RuleSet to assign conflict-free courses to each sophomore student.
 *
 * The engine receives pre-computed CourseView objects (BitSets already deserialized)
 * so that zero string parsing occurs inside the scheduling loop.
 * Conflict detection uses BitSet.intersects() exclusively.
 *
 * Scheduling is idempotent: wraps delete-then-insert in a @Transactional method
 * scoped per student to avoid table-level locking.
 *
 * Requirements: 3.1, 3.2, 3.3, 3.4, 4.1, 4.2, 7.1, 7.2
 */
public interface SchedulingEngine {

    /**
     * Schedules courses for all students where grade == 2
     * (currentAcademicYear - enrollmentYear + 1 == 2).
     *
     * @param students            all students (engine filters to sophomores internally)
     * @param courseViews         pre-computed course views with cached BitSets
     * @param rules               scheduling constraints
     * @param termName            e.g. "2025-Fall"
     * @param currentAcademicYear e.g. 2025 for the 2025-2026 academic year
     * @return summary with counts and any warnings
     */
    ScheduleSummary schedule(List<Student> students,
                             List<CourseView> courseViews,
                             RuleSet rules,
                             String termName,
                             int currentAcademicYear);
}
