# Requirements Document

## Introduction

This feature implements an MVP course scheduling tool for a Spring Boot backend system. The system parses course selection rules from a PDF document (e.g., 2025-2026学年秋季学期课程选课规则及选课注意事项.pdf), reads pre-scheduled course data and student lists from Excel files, and automatically generates conflict-free course schedules for sophomore students. The scheduling engine enforces the parsed rules (credit limits, course type quotas, time-slot conflict detection) and persists results to a MySQL database.

## Glossary

- **System**: The CampusPath course scheduling backend (Spring Boot application)
- **PDF Rule Document**: A PDF file containing course selection rules and precautions for a given academic term
- **Excel Course Table**: An Excel (.xlsx) file listing available courses with time slots, teachers, credits, and course types
- **Excel Student List**: An Excel (.xlsx) file listing students eligible for scheduling (pre-batch selection list)
- **Grade Level**: Computed as `currentAcademicYear - enrollmentYear + 1`, where `currentAcademicYear` is a configurable value. Sophomores are students where this value equals 2.
- **Current Academic Year**: A configurable integer (e.g., 2025 for the 2025-2026 academic year) stored in application configuration or a database config table; not derived from the system clock.
- **Course**: An academic offering identified by a course code, name, teacher, credit value, type, and time slot
- **Time Slot**: A specific period in the weekly schedule, encoded as a bitmask for efficient conflict detection
- **Time Slot Bitmask**: A 64-bit integer where each bit represents one class period; two courses conflict when their bitmasks share a set bit
- **Credit Limit**: The maximum total credits a student may select in one term, as defined in the PDF Rule Document
- **Mandatory Course**: A course of type MANDATORY that students are required to take
- **Elective Course**: A course of type ELECTIVE that students may optionally select within credit limits
- **Schedule Result**: The final set of courses assigned to a student for a given term, stored in the schedule_result table
- **Conflict**: A scheduling state where two or more courses assigned to the same student share at least one time slot bit
- **Rule Parser**: The component responsible for extracting scheduling rules from the PDF Rule Document
- **Excel Parser**: The component responsible for reading course and student data from Excel files
- **Scheduling Engine**: The component that applies parsed rules to produce conflict-free schedule results
- **Term**: An academic semester identifier (e.g., 2025-Fall)

## Requirements

### Requirement 1

**User Story:** As a scheduling administrator, I want to provide course selection rules as a JSON structure, so that scheduling is governed by the official term policies without requiring PDF parsing.

#### Acceptance Criteria

1. WHEN a RuleSet JSON object is provided in the pipeline request, THE System SHALL deserialize it into a RuleSet containing the maximum credit limit, minimum elective credit threshold, and list of mandatory course codes.
2. IF the RuleSet JSON is malformed or missing required fields, THEN THE System SHALL return an HTTP 400 response with a description of the validation error.
3. WHEN the RuleSet is loaded, THE System SHALL make it available to the Scheduling Engine for the duration of the pipeline execution.

---

### Requirement 2

**User Story:** As a scheduling administrator, I want to upload Excel files containing course timetables and student lists, so that the system has accurate input data for scheduling.

#### Acceptance Criteria

1. WHEN an Excel course table file is provided to the Excel Parser, THE System SHALL read each row and produce a CourseDictionary record containing course code, course name, teacher name, credit value, course type, and time description.
2. WHEN an Excel student list file is provided to the Excel Parser, THE System SHALL read each row and produce a Student record containing student number, real name, major, and enrollment year.
3. WHEN a time description string is parsed, THE System SHALL convert it into a Time Slot Bitmask using a deterministic mapping from day-of-week and period number to bit position.
4. IF an Excel row contains missing or malformed required fields, THEN THE System SHALL skip that row and record a warning with the row number and field name.
5. WHEN Excel parsing completes, THE System SHALL persist all valid CourseDictionary records to the course_dictionary table and all valid Student records to the student table.

---

### Requirement 3

**User Story:** As a scheduling administrator, I want the system to automatically generate course schedules for sophomore students, so that I do not need to assign courses manually.

#### Acceptance Criteria

1. WHEN the scheduling process is triggered for a given term, THE System SHALL identify all students where `currentAcademicYear - enrollmentYear + 1 = 2` as sophomore students, using the `currentAcademicYear` value supplied in the pipeline request.
2. WHEN generating a schedule for a sophomore student, THE System SHALL include all mandatory courses defined in the RuleSet for that student's schedule.
3. WHEN generating a schedule for a sophomore student, THE System SHALL add elective courses until the total selected credits reach the minimum elective credit threshold defined in the RuleSet, without exceeding the maximum credit limit.
4. WHEN selecting elective courses, THE System SHALL verify that the candidate course's Time Slot Bitmask does not share any set bit with the bitmasks of already-selected courses for that student.
5. WHEN the scheduling process completes for all sophomore students, THE System SHALL persist each student's Schedule Result to the schedule_result table with term name and status SELECTED.

---

### Requirement 4

**User Story:** As a scheduling administrator, I want the system to detect and prevent time conflicts, so that no student is assigned two courses that overlap in time.

#### Acceptance Criteria

1. WHEN two courses are evaluated for conflict, THE System SHALL compute the bitwise AND of their Time Slot Bitmasks and treat a non-zero result as a conflict.
2. WHEN a conflict is detected during scheduling, THE System SHALL skip the conflicting course and continue evaluating remaining candidates.
3. WHEN all elective candidates are exhausted without meeting the minimum elective credit threshold, THE System SHALL record a warning for that student indicating insufficient non-conflicting electives.
4. THE System SHALL guarantee that no two courses in any persisted Schedule Result for the same student and term share a set bit in their Time Slot Bitmasks.

---

### Requirement 5

**User Story:** As a scheduling administrator, I want to trigger the full scheduling pipeline via a REST API, so that I can integrate the tool into existing workflows.

#### Acceptance Criteria

1. WHEN a POST request is sent to /api/schedule/run with a term name, PDF file path, course Excel file path, and student Excel file path, THE System SHALL execute the full pipeline: parse rules, parse Excel data, run scheduling engine, and persist results.
2. WHEN the pipeline completes successfully, THE System SHALL return an HTTP 200 response with a JSON body containing the term name, total students scheduled, and total courses assigned.
3. IF any pipeline stage fails, THEN THE System SHALL return an HTTP 500 response with a JSON body containing the stage name and error message.
4. WHEN a GET request is sent to /api/schedule/result/{studentNo}/{termName}, THE System SHALL return the Schedule Result for that student and term as a JSON array of course objects.

---

### Requirement 7

**User Story:** As a scheduling administrator, I want the system to support idempotent schedule regeneration, so that students can adjust preferences and re-run scheduling without causing duplicate or conflicting records.

#### Acceptance Criteria

1. WHEN the scheduling pipeline is triggered for a student and term that already has a Schedule Result, THE System SHALL delete the existing Schedule Result for that student and term before inserting the new one.
2. WHEN the delete-then-insert operation is performed, THE System SHALL execute both operations within a single database transaction so that no partial state is persisted on failure.
3. WHEN a re-run completes successfully, THE System SHALL return a Schedule Result that reflects only the newly generated schedule, with no rows from the previous run.

---

### Requirement 6

**User Story:** As a developer, I want the time description string to be parsed and printed in a consistent format, so that the bitmask encoding is verifiable and reversible.

#### Acceptance Criteria

1. WHEN a time description string is converted to a Time Slot Bitmask, THE System SHALL support a pretty-print operation that converts the bitmask back to a canonical time description string.
2. WHEN a canonical time description string is parsed to a bitmask and then pretty-printed, THE System SHALL produce a string equal to the original canonical input.
3. WHEN a bitmask is pretty-printed and then re-parsed, THE System SHALL produce a bitmask equal to the original bitmask.
