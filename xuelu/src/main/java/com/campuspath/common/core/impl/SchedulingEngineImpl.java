package com.campuspath.common.core.impl;

import com.campuspath.common.core.SchedulingEngine;
import com.campuspath.mapper.ScheduleResultMapper;
import com.campuspath.model.dto.CourseView;
import com.campuspath.model.dto.RuleSet;
import com.campuspath.model.dto.ScheduleSummary;
import com.campuspath.model.entity.ScheduleResult;
import com.campuspath.model.entity.Student;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Class-grouped greedy scheduling engine.
 *
 * Algorithm overview:
 *
 * Phase 1 — Sophomore filter & group by major (administrative class)
 *   Only students where (currentAcademicYear - enrollmentYear + 1 == 2) are processed.
 *   Students are grouped by major so that mandatory-course templates are computed once
 *   per class rather than once per student.
 *
 * Phase 2 — Pre-compute class-level mandatory template
 *   For each class group, match RuleSet.mandatoryCourseCodes against the course pool.
 *   Build baseMandatoryCourses list and baseMandatoryBitSet.
 *   Log warnings for missing mandatory courses or intra-class conflicts.
 *
 * Phase 3 — Per-student scheduling
 *   Clone the class BitSet template (O(1) copy).
 *   Greedy elective fill: pre-sorted descending by credit; use `continue` (not `break`)
 *   when a course would exceed maxCredits so smaller courses can still fill gaps.
 *   Conflict check: BitSet.intersects() — O(n/64).
 *
 * Phase 4 — Idempotent persist (per-student @Transactional)
 *   deleteByStudentAndTerm → insertBatch within a single transaction.
 *
 * Requirements: 3.1, 3.2, 3.3, 3.4, 4.1, 4.2, 4.3, 7.1, 7.2, 7.3
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SchedulingEngineImpl implements SchedulingEngine {

    private final ScheduleResultMapper scheduleResultMapper;

    // ── Public entry point ────────────────────────────────────────────────────

    @Override
    public ScheduleSummary schedule(List<Student> students,
                                    List<CourseView> courseViews,
                                    RuleSet rules,
                                    String termName,
                                    int currentAcademicYear) {

        List<String> warnings = new ArrayList<>();
        AtomicInteger totalCoursesAssigned = new AtomicInteger(0);

        // ── Phase 1: Filter sophomores (grade == 2) ───────────────────────────
        // Requirements: 3.1
        List<Student> sophomores = students.stream()
                .filter(s -> (currentAcademicYear - s.getEnrollmentYear() + 1) == 2)
                .toList();

        log.info("Scheduling: {} sophomores found out of {} total students (academicYear={})",
                sophomores.size(), students.size(), currentAcademicYear);

        if (sophomores.isEmpty()) {
            warnings.add("No sophomore students found for academicYear=" + currentAcademicYear);
            return new ScheduleSummary(termName, 0, 0, warnings);
        }

        // Partition course pool once — avoids repeated stream filtering per class
        List<CourseView> electivePool = courseViews.stream()
                .filter(c -> "ELECTIVE".equals(c.courseType()))
                .sorted(Comparator.comparing(CourseView::credit).reversed()) // descending credit
                .toList();

        // Build a fast lookup map: courseCode → CourseView for mandatory matching
        Map<String, CourseView> courseByCode = courseViews.stream()
                .collect(Collectors.toMap(CourseView::courseCode, c -> c, (a, b) -> a));

        // ── Phase 2: Group sophomores by major (administrative class) ─────────
        Map<String, List<Student>> classBuckets = sophomores.stream()
                .collect(Collectors.groupingBy(Student::getMajor));

        // ── Phase 3: Process each class group ────────────────────────────────
        for (Map.Entry<String, List<Student>> entry : classBuckets.entrySet()) {
            String className = entry.getKey();
            List<Student> classStudents = entry.getValue();

            // Build class-level mandatory template
            ClassTemplate template = buildClassTemplate(
                    className, rules.mandatoryCourseCodes(), courseByCode, warnings);

            // Schedule each student in this class
            for (Student student : classStudents) {
                int assigned = scheduleStudent(
                        student, template, electivePool, rules, termName, warnings);
                totalCoursesAssigned.addAndGet(assigned);
            }
        }

        return new ScheduleSummary(
                termName,
                sophomores.size(),
                totalCoursesAssigned.get(),
                warnings);
    }

    // ── Phase 2 helper: build class-level mandatory template ─────────────────

    /**
     * Matches mandatory course codes against the course pool for one administrative class.
     * Logs warnings for missing codes and intra-class time conflicts.
     *
     * Requirements: 3.2
     */
    private ClassTemplate buildClassTemplate(String className,
                                             List<String> mandatoryCodes,
                                             Map<String, CourseView> courseByCode,
                                             List<String> warnings) {
        List<CourseView> baseMandatory = new ArrayList<>();
        BitSet baseBitSet = new BitSet(84);

        for (String code : mandatoryCodes) {
            CourseView course = courseByCode.get(code);
            if (course == null) {
                String msg = "Class [" + className + "]: mandatory course not found in dictionary: " + code;
                log.warn(msg);
                warnings.add(msg);
                continue;
            }

            // Detect intra-mandatory conflicts within the same class template
            if (baseBitSet.intersects(course.bitSetMask())) {
                String msg = "Class [" + className + "]: mandatory course " + code
                        + " conflicts with another mandatory course — included anyway";
                log.warn(msg);
                warnings.add(msg);
            }

            baseMandatory.add(course);
            baseBitSet.or(course.bitSetMask());
        }

        log.debug("Class [{}]: {} mandatory courses in template, bitSet={}",
                className, baseMandatory.size(), baseBitSet);

        return new ClassTemplate(baseMandatory, baseBitSet);
    }

    // ── Phase 3 helper: schedule one student ─────────────────────────────────

    /**
     * Assigns mandatory courses (from class template) then greedily fills electives.
     * Persists the result idempotently.
     *
     * Requirements: 3.2, 3.3, 3.4, 4.1, 4.2
     *
     * @return number of courses assigned to this student
     */
    private int scheduleStudent(Student student,
                                ClassTemplate template,
                                List<CourseView> sortedElectives,
                                RuleSet rules,
                                String termName,
                                List<String> warnings) {

        // Clone the class BitSet — O(1), safe per-student mutation
        BitSet studentBitSet = (BitSet) template.baseBitSet().clone();

        List<CourseView> selected = new ArrayList<>(template.baseMandatory());

        // Running credit totals
        double totalCredits = template.baseMandatory().stream()
                .mapToDouble(c -> c.credit().doubleValue())
                .sum();
        double electiveCredits = 0.0;

        // ── Greedy elective fill ──────────────────────────────────────────────
        // Requirements: 3.3, 3.4, 4.1, 4.2
        for (CourseView elective : sortedElectives) {

            // Stop early only when elective threshold is already met
            if (electiveCredits >= rules.minElectiveCredits()) {
                break;
            }

            // MUST use continue (not break) when over budget so smaller courses can fill gaps
            if (totalCredits + elective.credit().doubleValue() > rules.maxCredits()) {
                continue;
            }

            // Conflict check via BitSet.intersects() — Requirements: 4.1
            if (studentBitSet.intersects(elective.bitSetMask())) {
                continue; // skip conflicting course — Requirements: 4.2
            }

            // Accept this elective
            selected.add(elective);
            studentBitSet.or(elective.bitSetMask());
            totalCredits    += elective.credit().doubleValue();
            electiveCredits += elective.credit().doubleValue();
        }

        // Warn if elective threshold was not met — Requirements: 4.3
        if (electiveCredits < rules.minElectiveCredits()) {
            String msg = "Student [" + student.getStudentNo() + "]: insufficient non-conflicting electives"
                    + " (achieved=" + electiveCredits + ", required=" + rules.minElectiveCredits() + ")";
            log.warn(msg);
            warnings.add(msg);
        }

        // ── Idempotent persist ────────────────────────────────────────────────
        // Requirements: 7.1, 7.2, 7.3
        persistStudentSchedule(student, selected, termName);

        return selected.size();
    }

    // ── Phase 4: idempotent persist (per-student transaction) ────────────────

    /**
     * Deletes any existing schedule for (studentId, termName) then inserts the new one.
     * Scoped to a single student to avoid table-level locking across the entire cohort.
     *
     * Requirements: 7.1, 7.2
     */
    @Transactional
    public void persistStudentSchedule(Student student,
                                       List<CourseView> selected,
                                       String termName) {
        // Step 1: delete previous result for this student+term (idempotency)
        scheduleResultMapper.deleteByStudentAndTerm(student.getId(), termName);

        if (selected.isEmpty()) {
            return;
        }

        // Step 2: build ScheduleResult rows
        List<ScheduleResult> rows = selected.stream()
                .map(course -> {
                    ScheduleResult r = new ScheduleResult();
                    r.setStudentId(student.getId());
                    r.setCourseId(course.id());
                    r.setTermName(termName);
                    r.setSelectStatus("SELECTED");
                    return r;
                })
                .toList();

        // Step 3: batch insert — both steps are within the same @Transactional boundary
        scheduleResultMapper.insertBatch(rows);

        log.debug("Persisted {} courses for student [{}] term [{}]",
                rows.size(), student.getStudentNo(), termName);
    }

    // ── Inner record: class-level mandatory template ──────────────────────────

    /**
     * Immutable snapshot of the mandatory course skeleton for one administrative class.
     * Shared (read-only) across all students in the same class; each student clones the BitSet.
     */
    private record ClassTemplate(
            List<CourseView> baseMandatory,
            BitSet baseBitSet
    ) {}
}
