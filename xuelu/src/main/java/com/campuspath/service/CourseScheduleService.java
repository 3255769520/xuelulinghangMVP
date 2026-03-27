package com.campuspath.service;

import com.campuspath.model.dto.PipelineRequest;
import com.campuspath.model.dto.ScheduleSummary;
import com.campuspath.model.vo.CourseVO;

import java.util.List;

/**
 * Orchestrates the full scheduling pipeline.
 * Requirements: 5.1, 5.2, 5.4
 */
public interface CourseScheduleService {
    /**
     * Runs the full pipeline: load RuleSet → parse Excel → persist → schedule → return summary.
     */
    ScheduleSummary runPipeline(PipelineRequest request);

    /**
     * Returns the schedule for a given student and term.
     */
    List<CourseVO> getStudentSchedule(String studentNo, String termName);
}
