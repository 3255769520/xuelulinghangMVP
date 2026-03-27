package com.campuspath.controller;

import com.campuspath.common.core.Result;
import com.campuspath.model.dto.PipelineRequest;
import com.campuspath.model.dto.ScheduleSummary;
import com.campuspath.model.vo.CourseVO;
import com.campuspath.service.CourseScheduleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST entry points for the course scheduling pipeline.
 *
 * All responses are wrapped in {@link Result} for a consistent envelope:
 *   { "code": 200, "message": "ok", "data": <payload> }
 *
 * Error responses are produced by {@link com.campuspath.exception.GlobalExceptionHandler}:
 *   HTTP 400 → IllegalArgumentException (bad RuleSet JSON, missing fields)
 *   HTTP 500 → BusinessException        (pipeline stage failure, with stage name)
 *
 * Endpoints:
 *   POST /api/schedule/run                          — trigger full pipeline
 *   GET  /api/schedule/result/{studentNo}/{termName} — query a student's schedule
 *
 * Requirements: 5.1, 5.2, 5.3, 5.4
 */
@Slf4j
@RestController
@RequestMapping("/api/schedule")
@RequiredArgsConstructor
public class CourseScheduleController {

    private final CourseScheduleService courseScheduleService;

    // ── POST /api/schedule/run ────────────────────────────────────────────────

    /**
     * Triggers the full scheduling pipeline.
     *
     * Request body (JSON):
     * {
     *   "termName": "2025-Fall",
     *   "currentAcademicYear": 2025,
     *   "ruleSet": {
     *     "maxCredits": 30,
     *     "minElectiveCredits": 6,
     *     "mandatoryCourseCodes": ["CS101", "MATH201"]
     *   },
     *   "courseExcelPath": "/data/courses.xlsx",
     *   "studentExcelPath": "/data/students.xlsx"
     * }
     *
     * Success response (HTTP 200):
     * {
     *   "code": 200,
     *   "message": "ok",
     *   "data": {
     *     "termName": "2025-Fall",
     *     "totalStudentsScheduled": 120,
     *     "totalCoursesAssigned": 480,
     *     "warnings": [...]
     *   }
     * }
     *
     * Requirements: 5.1, 5.2
     */
    @PostMapping("/run")
    public ResponseEntity<Result<ScheduleSummary>> runPipeline(
            @RequestBody PipelineRequest request) {

        log.info("POST /api/schedule/run — term={}, academicYear={}",
                request.termName(), request.currentAcademicYear());

        ScheduleSummary summary = courseScheduleService.runPipeline(request);
        return ResponseEntity.ok(Result.ok(summary));
    }

    // ── GET /api/schedule/result/{studentNo}/{termName} ───────────────────────

    /**
     * Returns the persisted schedule for a given student and term.
     *
     * Path variables:
     *   studentNo — e.g. "202409001"
     *   termName  — e.g. "2025-Fall"
     *
     * Success response (HTTP 200):
     * {
     *   "code": 200,
     *   "message": "ok",
     *   "data": [
     *     { "courseCode": "CS101", "courseName": "...", "credit": 3.0, ... },
     *     ...
     *   ]
     * }
     *
     * Requirements: 5.4
     */
    @GetMapping("/result/{studentNo}/{termName}")
    public ResponseEntity<Result<List<CourseVO>>> getStudentSchedule(
            @PathVariable String studentNo,
            @PathVariable String termName) {

        log.info("GET /api/schedule/result/{}/{}", studentNo, termName);

        List<CourseVO> schedule = courseScheduleService.getStudentSchedule(studentNo, termName);
        return ResponseEntity.ok(Result.ok(schedule));
    }
}
