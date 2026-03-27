package com.campuspath.common.core;

import com.campuspath.model.dto.ParseWarning;
import com.campuspath.model.entity.CourseDictionary;
import com.campuspath.model.entity.Student;

import java.util.List;

/**
 * Reads .xlsx files using Apache POI.
 * Produces lists of domain objects; skips and warns on malformed rows.
 * Requirements: 2.1, 2.2, 2.4
 */
public interface ExcelParser {

    /**
     * Parses a course timetable Excel file into CourseDictionary records.
     * Skips rows with missing/malformed required fields; warnings are accessible via getLastWarnings().
     */
    List<CourseDictionary> parseCourses(String excelFilePath);

    /**
     * Parses a student list Excel file into Student records.
     * Skips rows with missing/malformed required fields; warnings are accessible via getLastWarnings().
     */
    List<Student> parseStudents(String excelFilePath);

    /**
     * Returns the list of ParseWarnings produced by the most recent parse call.
     * Cleared at the start of each new parse invocation.
     */
    List<ParseWarning> getLastWarnings();
}
