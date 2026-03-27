package com.campuspath.service.impl;

import com.campuspath.common.core.ExcelParser;
import com.campuspath.common.core.RuleSetLoader;
import com.campuspath.common.core.SchedulingEngine;
import com.campuspath.common.core.TimeSlotEncoder;
import com.campuspath.mapper.CourseDictionaryMapper;
import com.campuspath.mapper.StudentMapper;
import com.campuspath.model.dto.CourseView;
import com.campuspath.model.dto.PipelineRequest;
import com.campuspath.model.dto.RuleSet;
import com.campuspath.model.dto.ScheduleSummary;
import com.campuspath.model.entity.CourseDictionary;
import com.campuspath.model.entity.Student;
import com.campuspath.model.vo.CourseVO;
import com.campuspath.mapper.ScheduleResultMapper;
import com.campuspath.service.CourseScheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Orchestrates the full scheduling pipeline.
 *
 * Pipeline execution order (Requirements: 5.1):
 *   1. RuleSetLoader.loadFromJson        — validate & deserialize scheduling rules
 *   2. ExcelParser.parseCourses          — parse course Excel → CourseDictionary list
 *   3. CourseDictionaryMapper.insertBatch (chunked, 500/batch) — persist courses
 *   4. ExcelParser.parseStudents         — parse student Excel → Student list
 *   5. StudentMapper.insertBatch         (chunked, 500/batch) — persist students
 *   6. CourseDictionaryMapper.selectAll  — reload from DB (gets auto-generated IDs)
 *   7. CourseView.fromList               — warm-up in-memory domain model (BitSets pre-computed)
 *   8. StudentMapper.selectByEnrollmentYear — fetch sophomore candidates
 *   9. SchedulingEngine.schedule         — greedy class-grouped scheduling + idempotent persist
 *  10. Return ScheduleSummary with aggregated warnings
 *
 * Warning aggregation: all ExcelParser row-level warnings and SchedulingEngine
 * student-level warnings are collected into a single List<String> and returned
 * in the ScheduleSummary so the caller has full visibility.
 *
 * Anti-burst chunking: insertBatch calls are split into chunks of BATCH_SIZE (500)
 * to avoid MySQL max_allowed_packet limits on large imports.
 *
 * Requirements: 5.1, 5.2, 5.4
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseScheduleServiceImpl implements CourseScheduleService {

    /** Maximum rows per INSERT batch — prevents MySQL packet-size errors on large imports. */
    private static final int BATCH_SIZE = 500;

    private final RuleSetLoader          ruleSetLoader;
    private final ExcelParser            excelParser;
    private final SchedulingEngine       schedulingEngine;
    private final TimeSlotEncoder        timeSlotEncoder;
    private final CourseDictionaryMapper courseDictionaryMapper;
    private final StudentMapper          studentMapper;
    private final ScheduleResultMapper   scheduleResultMapper;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    // ── runPipeline ───────────────────────────────────────────────────────────

    @Override
    public ScheduleSummary runPipeline(PipelineRequest request) {

        // Aggregates all warnings from every pipeline stage
        List<String> allWarnings = new ArrayList<>();

        // ── Stage 1: Load & validate RuleSet ─────────────────────────────────
        // Requirements: 1.1, 1.2
        // RuleSetLoaderImpl throws IllegalArgumentException on bad input;
        // GlobalExceptionHandler maps that to HTTP 400.
        log.info("Pipeline [{}]: loading RuleSet", request.termName());
        RuleSet rules = ruleSetLoader.loadFromJson(
                toJson(request.ruleSet()));   // serialize record → JSON string for the loader

        // ── Stage 2: Parse & persist course Excel ────────────────────────────
        // Requirements: 2.1, 2.3, 2.4, 2.5
        log.info("Pipeline [{}]: parsing course Excel from {}", request.termName(), request.courseExcelPath());
        List<CourseDictionary> parsedCourses = excelParser.parseCourses(request.courseExcelPath());
        collectWarnings(excelParser.getLastWarnings(), allWarnings, "CourseExcel");

        log.info("Pipeline [{}]: inserting {} courses (chunk size={})",
                request.termName(), parsedCourses.size(), BATCH_SIZE);
        batchInsertCourses(parsedCourses);

        // ── Stage 3: Parse & persist student Excel ───────────────────────────
        // Requirements: 2.2, 2.4, 2.5
        log.info("Pipeline [{}]: parsing student Excel from {}", request.termName(), request.studentExcelPath());
        List<Student> parsedStudents = excelParser.parseStudents(request.studentExcelPath());
        collectWarnings(excelParser.getLastWarnings(), allWarnings, "StudentExcel");

        log.info("Pipeline [{}]: inserting {} students (chunk size={})",
                request.termName(), parsedStudents.size(), BATCH_SIZE);
        batchInsertStudents(parsedStudents);

        // ── Stage 4: Reload courses from DB (gets auto-generated IDs) ────────
        // We must reload from DB so that CourseDictionary.id is populated;
        // the scheduling engine needs the real PK to build ScheduleResult rows.
        log.info("Pipeline [{}]: reloading courses from DB for domain warm-up", request.termName());
        List<CourseDictionary> dbCourses = courseDictionaryMapper.selectAll();

        // ── Stage 5: Warm-up in-memory domain model ───────────────────────────
        // Convert once: 84-char mask strings → BitSet objects cached in CourseView.
        // The scheduling engine works exclusively with CourseView — zero re-parsing in the loop.
        List<CourseView> courseViews = CourseView.fromList(dbCourses, timeSlotEncoder::deserialize);
        log.info("Pipeline [{}]: {} CourseView objects ready", request.termName(), courseViews.size());

        // ── Stage 6: Fetch sophomore candidates ──────────────────────────────
        // Requirements: 3.1
        // sophomoreYear = currentAcademicYear - 1  (grade == 2 formula)
        int sophomoreEnrollmentYear = request.currentAcademicYear() - 1;
        List<Student> sophomoreCandidates = studentMapper.selectByEnrollmentYear(sophomoreEnrollmentYear);
        log.info("Pipeline [{}]: {} sophomore candidates (enrollmentYear={})",
                request.termName(), sophomoreCandidates.size(), sophomoreEnrollmentYear);

        // ── Stage 7: Run scheduling engine ───────────────────────────────────
        // Requirements: 3.2, 3.3, 3.4, 4.1, 4.2, 7.1, 7.2
        log.info("Pipeline [{}]: starting scheduling engine", request.termName());
        ScheduleSummary engineSummary = schedulingEngine.schedule(
                sophomoreCandidates,
                courseViews,
                rules,
                request.termName(),
                request.currentAcademicYear());

        // Merge engine warnings into the master list
        allWarnings.addAll(engineSummary.warnings());

        log.info("Pipeline [{}]: complete — {} students, {} courses, {} warnings",
                request.termName(),
                engineSummary.totalStudentsScheduled(),
                engineSummary.totalCoursesAssigned(),
                allWarnings.size());

        // ── Stage 8: Return aggregated summary ───────────────────────────────
        // Requirements: 5.2
        return new ScheduleSummary(
                request.termName(),
                engineSummary.totalStudentsScheduled(),
                engineSummary.totalCoursesAssigned(),
                allWarnings);
    }

    // ── getStudentSchedule ────────────────────────────────────────────────────

    /**
     * Returns the persisted schedule for a given student and term.
     * Delegates directly to the mapper's JOIN query.
     * Requirements: 5.4
     */
    @Override
    public List<CourseVO> getStudentSchedule(String studentNo, String termName) {
        return scheduleResultMapper.selectByStudentAndTerm(studentNo, termName);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /**
     * Splits a course list into chunks of BATCH_SIZE and calls insertBatch for each chunk.
     * Prevents MySQL max_allowed_packet errors on large imports.
     */
    private void batchInsertCourses(List<CourseDictionary> courses) {
        for (int i = 0; i < courses.size(); i += BATCH_SIZE) {
            List<CourseDictionary> chunk = courses.subList(i, Math.min(i + BATCH_SIZE, courses.size()));
            courseDictionaryMapper.insertBatch(chunk);
        }
    }

    /**
     * Splits a student list into chunks of BATCH_SIZE and calls insertBatch for each chunk.
     */
    private void batchInsertStudents(List<Student> students) {
        for (int i = 0; i < students.size(); i += BATCH_SIZE) {
            List<Student> chunk = students.subList(i, Math.min(i + BATCH_SIZE, students.size()));
            studentMapper.insertBatch(chunk);
        }
    }

    /**
     * Converts ParseWarning objects to strings and appends them to the master warning list,
     * prefixed with the stage name for easy triage.
     */
    private void collectWarnings(List<com.campuspath.model.dto.ParseWarning> parseWarnings,
                                  List<String> allWarnings,
                                  String stage) {
        parseWarnings.forEach(w -> allWarnings.add("[" + stage + "] " + w));
    }

    /**
     * Serializes a RuleSet record to a JSON string via Jackson so it can be passed to
     * RuleSetLoader.loadFromJson. Re-routing through the loader ensures the same
     * validation path is exercised regardless of how the RuleSet arrived.
     */
    private String toJson(RuleSet ruleSet) {
        if (ruleSet == null) {
            throw new IllegalArgumentException("Invalid rule parameters: ruleSet must not be null");
        }
        try {
            return objectMapper.writeValueAsString(ruleSet);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid rule parameters: failed to serialize ruleSet", e);
        }
    }
}
