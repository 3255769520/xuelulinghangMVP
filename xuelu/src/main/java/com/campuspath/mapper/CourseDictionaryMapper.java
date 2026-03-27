package com.campuspath.mapper;

import com.campuspath.model.entity.CourseDictionary;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * MyBatis mapper for course_dictionary table.
 * Requirements: 2.5
 */
@Mapper
public interface CourseDictionaryMapper {

    /**
     * Batch insert a list of courses.
     * Uses MyBatis foreach to generate a single multi-row INSERT.
     */
    void insertBatch(@Param("courses") List<CourseDictionary> courses);

    /**
     * Select all non-deleted courses.
     */
    List<CourseDictionary> selectAll();

    /**
     * Select courses by type ("MANDATORY" or "ELECTIVE").
     */
    List<CourseDictionary> selectByType(@Param("courseType") String courseType);
}
