package com.campuspath.mapper;

import com.campuspath.model.entity.ScheduleResult;
import com.campuspath.model.vo.CourseVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * MyBatis mapper for schedule_result table.
 * Requirements: 3.5, 7.1, 7.2
 */
@Mapper
public interface ScheduleResultMapper {

    /**
     * Delete all schedule results for a given student and term.
     * Called before re-inserting to ensure idempotency.
     * Requirements: 7.1
     */
    void deleteByStudentAndTerm(@Param("studentId") Long studentId,
                                @Param("termName") String termName);

    /**
     * Batch insert schedule results.
     * Requirements: 3.5
     */
    void insertBatch(@Param("results") List<ScheduleResult> results);

    /**
     * Select schedule results joined with course_dictionary for a given student and term.
     * Returns CourseVO objects ready for the API response.
     * Requirements: 5.4
     */
    List<CourseVO> selectByStudentAndTerm(@Param("studentNo") String studentNo,
                                          @Param("termName") String termName);
}
