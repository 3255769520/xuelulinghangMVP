package com.campuspath.common.core.impl;

import com.campuspath.common.core.ExcelParser;
import com.campuspath.common.core.TimeSlotEncoder;
import com.campuspath.model.dto.ParseWarning;
import com.campuspath.model.entity.CourseDictionary;
import com.campuspath.model.entity.Student;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.FileInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses .xlsx files using Apache POI with two key safety guarantees:
 *
 * 1. DataFormatter — all cell values are read via DataFormatter.formatCellValue(cell)
 *    to avoid IllegalStateException when numeric cells are read as strings.
 *
 * 2. try-with-resources — both FileInputStream and Workbook are declared in the
 *    try-with-resources block, guaranteeing file handle release even on exceptions.
 *
 * Expected column order (0-indexed):
 *
 * Course Excel:
 *   0: courseCode, 1: courseName, 2: teacherName, 3: credit,
 *   4: courseType (MANDATORY/ELECTIVE), 5: timeDescription
 *
 * Student Excel:
 *   0: studentNo, 1: realName, 2: major, 3: enrollmentYear
 *
 * Requirements: 2.1, 2.2, 2.3, 2.4
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExcelParserImpl implements ExcelParser {

    private final TimeSlotEncoder timeSlotEncoder;

    /** Warnings from the most recent parse call. */
    private final List<ParseWarning> lastWarnings = new ArrayList<>();

    // ── parseCourses ──────────────────────────────────────────────────────────

    @Override
    public List<CourseDictionary> parseCourses(String excelFilePath) {
        lastWarnings.clear();
        List<CourseDictionary> results = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();

        try (FileInputStream fis = new FileInputStream(excelFilePath);
             Workbook workbook = new XSSFWorkbook(fis)) {

            Sheet sheet = workbook.getSheetAt(0);

            // Row 0 is the header — start from row 1
            for (int rowIdx = 1; rowIdx <= sheet.getLastRowNum(); rowIdx++) {
                Row row = sheet.getRow(rowIdx);
                if (row == null) continue;

                String courseCode    = cell(formatter, row, 0);
                String courseName    = cell(formatter, row, 1);
                String teacherName   = cell(formatter, row, 2);
                String creditStr     = cell(formatter, row, 3);
                String courseType    = cell(formatter, row, 4);
                String timeDesc      = cell(formatter, row, 5);

                // Validate required fields
                if (isBlank(courseCode)) {
                    warn(rowIdx, "courseCode", "missing or blank"); continue;
                }
                if (isBlank(courseName)) {
                    warn(rowIdx, "courseName", "missing or blank"); continue;
                }
                if (isBlank(creditStr)) {
                    warn(rowIdx, "credit", "missing or blank"); continue;
                }
                if (isBlank(courseType)) {
                    warn(rowIdx, "courseType", "missing or blank"); continue;
                }
                if (!courseType.equals("MANDATORY") && !courseType.equals("ELECTIVE")) {
                    warn(rowIdx, "courseType", "must be MANDATORY or ELECTIVE, got: " + courseType); continue;
                }

                BigDecimal credit;
                try {
                    credit = new BigDecimal(creditStr.trim());
                } catch (NumberFormatException e) {
                    warn(rowIdx, "credit", "not a valid number: " + creditStr); continue;
                }

                // Encode time description → BitSet → serialize to 84-char string
                String timeSlotMaskStr;
                if (isBlank(timeDesc)) {
                    timeSlotMaskStr = "0".repeat(84);
                    timeDesc = "";
                } else {
                    try {
                        timeSlotMaskStr = timeSlotEncoder.serialize(
                                timeSlotEncoder.encode(timeDesc.trim()));
                    } catch (IllegalArgumentException e) {
                        warn(rowIdx, "timeDescription", "unparseable: " + e.getMessage());
                        timeSlotMaskStr = "0".repeat(84);
                    }
                }

                CourseDictionary course = new CourseDictionary();
                course.setCourseCode(courseCode.trim());
                course.setCourseName(courseName.trim());
                course.setTeacherName(isBlank(teacherName) ? null : teacherName.trim());
                course.setCredit(credit);
                course.setCourseType(courseType.trim());
                course.setTimeDescription(timeDesc.trim());
                course.setTimeSlotMaskStr(timeSlotMaskStr);
                results.add(course);
            }

        } catch (IOException e) {
            throw new RuntimeException("Failed to read course Excel file: " + excelFilePath, e);
        }

        log.info("parseCourses: {} valid rows, {} warnings from {}",
                results.size(), lastWarnings.size(), excelFilePath);
        return results;
    }

    // ── parseStudents ─────────────────────────────────────────────────────────

    @Override
    public List<Student> parseStudents(String excelFilePath) {
        lastWarnings.clear();
        List<Student> results = new ArrayList<>();
        DataFormatter formatter = new DataFormatter();

        try (FileInputStream fis = new FileInputStream(excelFilePath);
             Workbook workbook = new XSSFWorkbook(fis)) {

            Sheet sheet = workbook.getSheetAt(0);

            for (int rowIdx = 1; rowIdx <= sheet.getLastRowNum(); rowIdx++) {
                Row row = sheet.getRow(rowIdx);
                if (row == null) continue;

                String studentNo     = cell(formatter, row, 0);
                String realName      = cell(formatter, row, 1);
                String major         = cell(formatter, row, 2);
                String enrollYearStr = cell(formatter, row, 3);

                if (isBlank(studentNo)) {
                    warn(rowIdx, "studentNo", "missing or blank"); continue;
                }
                if (isBlank(realName)) {
                    warn(rowIdx, "realName", "missing or blank"); continue;
                }
                if (isBlank(major)) {
                    warn(rowIdx, "major", "missing or blank"); continue;
                }
                if (isBlank(enrollYearStr)) {
                    warn(rowIdx, "enrollmentYear", "missing or blank"); continue;
                }

                int enrollmentYear;
                try {
                    // DataFormatter may return "2024.0" for numeric cells — strip decimals
                    enrollmentYear = Integer.parseInt(enrollYearStr.trim().replaceAll("\\..*", ""));
                } catch (NumberFormatException e) {
                    warn(rowIdx, "enrollmentYear", "not a valid integer: " + enrollYearStr); continue;
                }

                Student student = new Student();
                student.setStudentNo(studentNo.trim());
                student.setRealName(realName.trim());
                student.setMajor(major.trim());
                student.setEnrollmentYear(enrollmentYear);
                results.add(student);
            }

        } catch (IOException e) {
            throw new RuntimeException("Failed to read student Excel file: " + excelFilePath, e);
        }

        log.info("parseStudents: {} valid rows, {} warnings from {}",
                results.size(), lastWarnings.size(), excelFilePath);
        return results;
    }

    // ── getLastWarnings ───────────────────────────────────────────────────────

    @Override
    public List<ParseWarning> getLastWarnings() {
        return List.copyOf(lastWarnings);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /** Safely reads a cell as a trimmed String using DataFormatter (handles numeric/formula cells). */
    private String cell(DataFormatter formatter, Row row, int colIdx) {
        var cell = row.getCell(colIdx);
        if (cell == null) return "";
        return formatter.formatCellValue(cell).trim();
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private void warn(int rowIdx, String field, String reason) {
        ParseWarning w = new ParseWarning(rowIdx, field, reason);
        lastWarnings.add(w);
        log.warn("Excel parse warning — {}", w);
    }
}
