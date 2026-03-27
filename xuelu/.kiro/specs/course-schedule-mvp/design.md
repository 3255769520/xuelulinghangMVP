# Design Document: Course Schedule MVP

## Overview

The system is a Spring Boot REST backend that automates course scheduling for sophomore students. The pipeline has three stages:

1. **Rule Loading** — load scheduling constraints from a `RuleSet` stored in the database or provided as a JSON request body (PDF parsing is out of scope for the MVP)
2. **Data Ingestion** — parse Excel files for courses and students, persist to MySQL
3. **Scheduling Engine** — assign conflict-free courses to each sophomore and persist results (idempotent: delete existing draft then insert new one in a single transaction)

The time-conflict detection algorithm uses an 84-bit **BitSet** (7 days × 12 periods/day). Two courses conflict when `studentScheduleBitSet.intersects(courseBitSet)` returns `true`.

**Grade Calculation:** A student's grade level is computed as `currentAcademicYear - enrollmentYear + 1`. The `currentAcademicYear` is a configurable value (stored in `application.yml` or a DB config table) rather than derived from the system clock, so it remains correct across semester boundaries. Sophomores are students where this formula equals 2.

---

## Architecture

```mermaid
flowchart TD
    API[REST API\nCourseScheduleController] --> SVC[CourseScheduleService]
    SVC --> XLS[ExcelParser]
    SVC --> ENG[SchedulingEngine]
    SVC --> CFG[RuleSet\nJSON / DB config]
    XLS --> DB[(MySQL\ncourse_dictionary\nstudent)]
    ENG --> DB2[(MySQL\nschedule_result\ndelete+insert tx)]
    ENG --> CFG
    ENG --> DB
```

---

## Components and Interfaces

### 1. RuleSetLoader
Loads a `RuleSet` from either a JSON request body or a database config table. No PDF parsing.

```java
public interface RuleSetLoader {
    RuleSet loadFromJson(String json);
    RuleSet loadFromDb(String termName);
}
```

### 2. ExcelParser
Reads `.xlsx` files using Apache POI. Produces lists of domain objects; skips and warns on malformed rows.

```java
public interface ExcelParser {
    List<CourseDictionary> parseCourses(String excelFilePath);
    List<Student> parseStudents(String excelFilePath);
}
```

### 3. TimeSlotEncoder
Converts human-readable time description strings (e.g., `周一1-2节`) to/from `BitSet`. This is the only component that owns the bit-position mapping.

```java
public interface TimeSlotEncoder {
    BitSet encode(String timeDescription);  // parse → BitSet
    String decode(BitSet bitmask);          // BitSet → canonical string (pretty-print)
    String serialize(BitSet bitmask);       // BitSet → 84-char '0'/'1' string for MySQL
    BitSet deserialize(String serialized);  // 84-char string → BitSet
}
```

The bit-position formula:
- 7 days × 12 periods = **84 total bits**
- `bitIndex = (dayIndex * 12) + (periodIndex - 1)`
- `dayIndex`: 0=Mon, 1=Tue, …, 6=Sun
- `periodIndex`: 1–12

### 4. SchedulingEngine
Applies the RuleSet to assign courses to each sophomore student. Scheduling is **idempotent**: the engine wraps the delete-then-insert in a single DB transaction.

```java
public interface SchedulingEngine {
    ScheduleSummary schedule(List<Student> sophomores,
                             List<CourseDictionary> allCourses,
                             RuleSet rules,
                             String termName,
                             int currentAcademicYear);
}
```

Algorithm (per student):
1. Determine grade: `grade = currentAcademicYear - student.enrollmentYear + 1`. Only process students where `grade == 2`.
2. **Idempotency**: within a `@Transactional` method scoped to a single student, DELETE existing `schedule_result` rows for `(studentId, termName)` before inserting new ones. Do NOT wrap the entire cohort in one transaction to avoid table-level locking.
3. Add all mandatory courses (from RuleSet mandatory course codes). Log a warning if any mandatory courses conflict with each other.
4. Compute remaining credit budget = `maxCredits - sum(mandatory credits)`.
5. **Pre-sort** elective candidates in descending order by credit value before iteration, so higher-value courses are considered first and low-credit filler courses do not crowd out important electives.
6. Iterate sorted elective courses; add each if `!studentScheduleBitSet.intersects(course.getBitSetMask())` and credits do not exceed budget.
7. Stop when `electiveCreditsAdded >= minElectiveCredits` or candidates exhausted.
8. If threshold not met, record a warning for the student.

### 5. CourseScheduleService
Orchestrates the full pipeline.

```java
public interface CourseScheduleService {
    ScheduleSummary runPipeline(PipelineRequest request);
    List<CourseVO> getStudentSchedule(String studentNo, String termName);
}
```

### 6. CourseScheduleController
REST entry points.

| Method | Path | Description |
|--------|------|-------------|
| POST | `/api/schedule/run` | Trigger full pipeline (body: PipelineRequest with inline RuleSet JSON) |
| GET | `/api/schedule/result/{studentNo}/{termName}` | Query a student's schedule |

---

## Data Models

### RuleSet
```java
public record RuleSet(
    double maxCredits,
    double minElectiveCredits,
    List<String> mandatoryCourseCodes
) {}
```

### CourseDictionary (maps to `course_dictionary` table)
```java
@Data
public class CourseDictionary {
    private Long id;
    private String courseCode;
    private String courseName;
    private String teacherName;
    private BigDecimal credit;
    private String courseType;        // "MANDATORY" | "ELECTIVE"
    private String timeSlotMaskStr;   // persisted: 84-char binary string in MySQL VARCHAR(84)
    private String timeDescription;   // human-readable, e.g. "周一1-2节"

    // Transient helper — not persisted; converts timeSlotMaskStr → BitSet on demand
    public BitSet getBitSetMask() { ... }
}
```

### Student (maps to `student` table)
```java
@Data
public class Student {
    private Long id;
    private String studentNo;
    private String realName;
    private String major;
    private int enrollmentYear;
}
```

### ScheduleResult (maps to `schedule_result` table)
```java
@Data
public class ScheduleResult {
    private Long id;
    private Long studentId;
    private Long courseId;
    private String termName;
    private String selectStatus;  // "SELECTED"
}
```

### PipelineRequest (API input DTO)
```java
public record PipelineRequest(
    String termName,
    int currentAcademicYear,   // e.g. 2025 for the 2025-2026 academic year
    RuleSet ruleSet,           // provided as JSON; no PDF file needed
    String courseExcelPath,
    String studentExcelPath
) {}
```

### ScheduleSummary (API response DTO)
```java
public record ScheduleSummary(
    String termName,
    int totalStudentsScheduled,
    int totalCoursesAssigned,
    List<String> warnings
) {}
```

---

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system — essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

Property 1: Time slot BitSet round-trip
*For any* canonical time description string, encoding it to a BitSet and then decoding (pretty-printing) the BitSet SHALL produce a string equal to the original input.
**Validates: Requirements 6.2**

Property 2: BitSet re-parse round-trip
*For any* valid BitSet, decoding it to a canonical string and then re-encoding SHALL produce a BitSet equal to the original.
**Validates: Requirements 6.3**

Property 3: No time conflicts in persisted schedules
*For any* student and term, no two courses in the persisted Schedule Result SHALL have intersecting BitSets (i.e., for all pairs `(a, b)` in the result, `a.getBitSetMask().intersects(b.getBitSetMask()) == false`).
**Validates: Requirements 4.4**

Property 4: Mandatory courses always included
*For any* sophomore student scheduled under a given RuleSet, every course code listed in `RuleSet.mandatoryCourseCodes` that exists in the course dictionary SHALL appear in that student's Schedule Result.
**Validates: Requirements 3.2**

Property 5: Credit limit never exceeded
*For any* generated Schedule Result, the sum of credits of all assigned courses SHALL be less than or equal to `RuleSet.maxCredits`.
**Validates: Requirements 3.3**

Property 6: Conflict detection correctness
*For any* pair of courses where `courseA.getBitSetMask().intersects(courseB.getBitSetMask())` is `true`, the scheduling engine SHALL never assign both courses to the same student in the same term.
**Validates: Requirements 4.1, 4.2**

Property 7: Excel parse warning on bad rows
*For any* Excel file containing a row with a missing required field, the parser SHALL skip that row and the returned list SHALL not contain an entry for that row.
**Validates: Requirements 2.4**

Property 8: Only sophomores are scheduled
*For any* list of students with varying enrollment years and a given `currentAcademicYear`, the scheduling engine SHALL only produce Schedule Results for students where `currentAcademicYear - enrollmentYear + 1 == 2`.
**Validates: Requirements 3.1**

Property 9: Idempotent re-run replaces previous result
*For any* student and term, running the scheduling pipeline twice SHALL produce a Schedule Result identical to running it once; no rows from the first run SHALL remain after the second run completes.
**Validates: Requirements 7.1, 7.3**

---

## Error Handling

| Scenario | Behavior |
|----------|----------|
| RuleSet JSON malformed | Throw `IllegalArgumentException`; API returns HTTP 400 |
| Excel row malformed | Skip row, add warning to parse result; continue processing |
| Mandatory course not found in dictionary | Log warning per student; skip missing course |
| All electives exhausted before threshold | Add warning to ScheduleSummary for that student |
| DB write failure | Propagate as `BusinessException`; API returns HTTP 500 with stage=`DB_PERSIST` |
| Idempotent re-run | DELETE existing rows for (studentId, termName) before INSERT; wrapped in a single transaction |

---

## Testing Strategy

### Property-Based Testing Library
**jqwik** (Java property-based testing library, integrates with JUnit 5).
Dependency: `net.jqwik:jqwik:1.8.4`

Each property-based test MUST run a minimum of 100 iterations (jqwik default is 1000, which is sufficient).

Each property-based test MUST be annotated with:
```
// Feature: course-schedule-mvp, Property {N}: {property_text}
```

Each correctness property MUST be implemented by a single `@Property` method.

### Unit Tests
- `RuleSetLoaderTest`: verify correct deserialization of a valid JSON RuleSet; verify HTTP 400 on malformed JSON
- `ExcelParserTest`: verify correct parsing of well-formed rows; verify skip-and-warn on malformed rows
- `TimeSlotEncoderTest`: verify specific known encodings (e.g., `周一1-2节` → bits 0 and 1 set)
- `SchedulingEngineTest`: verify mandatory inclusion, credit cap, conflict avoidance on small fixed inputs; verify idempotent re-run

### Property-Based Tests
| Property | Test class | Generator strategy |
|----------|------------|--------------------|
| P1: encode→decode round-trip | `TimeSlotEncoderPropertyTest` | Generate random valid time description strings from the canonical grammar |
| P2: decode→encode round-trip | `TimeSlotEncoderPropertyTest` | Generate random valid BitSets (bits 0–83) |
| P3: No conflicts in result | `SchedulingEnginePropertyTest` | Generate random course pools and rule sets; run engine; check all pairs via `intersects()` |
| P4: Mandatory courses included | `SchedulingEnginePropertyTest` | Generate random mandatory code lists; verify all appear in result |
| P5: Credit limit not exceeded | `SchedulingEnginePropertyTest` | Generate random credit values and limits; verify sum ≤ max |
| P6: Conflict detection correctness | `SchedulingEnginePropertyTest` | Generate overlapping course pairs; verify engine never co-assigns them |
| P7: Bad row skipped | `ExcelParserPropertyTest` | Generate Excel-like row data with random missing fields; verify list size |
| P8: Only sophomores scheduled | `SchedulingEnginePropertyTest` | Generate students with random enrollment years; verify only grade-2 students appear in results |
| P9: Idempotent re-run | `SchedulingEnginePropertyTest` | Run engine twice on same input; verify result sets are equal and no duplicates exist |
