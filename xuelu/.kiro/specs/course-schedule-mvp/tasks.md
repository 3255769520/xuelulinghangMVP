# Implementation Plan

- [x] 1. Set up project dependencies and core interfaces



  - Add Apache POI (`poi-ooxml`) and jqwik to `pom.xml`
  - Add MyBatis-Spring-Boot-Starter and configure `application.yml` with DB connection and `currentAcademicYear` config property
  - Define Java interfaces: `ExcelParser`, `TimeSlotEncoder`, `SchedulingEngine`, `RuleSetLoader`
  - Define record/DTO classes: `RuleSet`, `PipelineRequest`, `ScheduleSummary`, `CourseVO`
  - _Requirements: 1.1, 2.1, 3.1, 5.1_

- [ ] 2. Implement TimeSlotEncoder
- [x] 2.1 Implement `TimeSlotEncoderImpl`



  - Implement `encode(String timeDescription) → long` using the formula `bit = (dayIndex * 9) + (periodIndex - 1)`
  - Implement `decode(long bitmask) → String` (pretty-print back to canonical form, e.g., `周一1-2节`)
  - Support multi-period and multi-day descriptions
  - _Requirements: 2.3, 6.1, 6.2, 6.3_

- [ ]* 2.2 Write unit tests for TimeSlotEncoder
  - Verify `周一1-2节` encodes to bits 0 and 1 set
  - Verify known bitmask decodes to expected canonical string
  - _Requirements: 6.1_

- [ ]* 2.3 Write property test for TimeSlotEncoder — Property 1: encode→decode round-trip
  - **Property 1: Time slot bitmask round-trip**
  - **Validates: Requirements 6.2**

- [ ]* 2.4 Write property test for TimeSlotEncoder — Property 2: decode→encode round-trip
  - **Property 2: Bitmask re-parse round-trip**
  - **Validates: Requirements 6.3**

- [ ] 3. Implement ExcelParser
- [x] 3.1 Implement `ExcelParserImpl` for course data


  - Read `.xlsx` rows using Apache POI; map to `CourseDictionary` objects
  - Call `TimeSlotEncoder.encode()` on the time description column to populate `timeSlotMask`
  - Skip rows with missing required fields; collect warnings with row number and field name
  - _Requirements: 2.1, 2.3, 2.4_




- [x] 3.2 Implement `ExcelParserImpl` for student data

  - Read `.xlsx` rows; map to `Student` objects
  - Skip rows with missing required fields; collect warnings
  - _Requirements: 2.2, 2.4_

- [ ]* 3.3 Write unit tests for ExcelParser
  - Verify well-formed rows produce correct `CourseDictionary` and `Student` objects
  - Verify malformed rows are skipped and warnings are recorded
  - _Requirements: 2.1, 2.2, 2.4_

- [ ]* 3.4 Write property test for ExcelParser — Property 7: bad rows are skipped
  - **Property 7: Excel parse warning on bad rows**
  - **Validates: Requirements 2.4**

- [ ] 4. Implement data persistence (MyBatis mappers and XML)
- [x] 4.1 Implement `CourseDictionaryMapper` with batch insert and select-all methods


  - Write MyBatis XML for `insertBatch`, `selectAll`, `selectByType`
  - _Requirements: 2.5_

- [x] 4.2 Implement `StudentMapper` with batch insert and select-by-enrollment-year method

  - Write MyBatis XML for `insertBatch`, `selectByEnrollmentYear`
  - _Requirements: 2.5, 3.1_

- [x] 4.3 Implement `ScheduleResultMapper` with delete-by-student-term and batch insert


  - Write MyBatis XML for `deleteByStudentAndTerm`, `insertBatch`, `selectByStudentAndTerm`
  - _Requirements: 3.5, 7.1, 7.2_

- [x] 5. Implement RuleSetLoader



  - Implement `loadFromJson(String json)` using Jackson `ObjectMapper`
  - Validate that `maxCredits > 0`, `minElectiveCredits >= 0`, and `mandatoryCourseCodes` is non-null
  - Throw `IllegalArgumentException` with a descriptive message on validation failure
  - _Requirements: 1.1, 1.2_



- [ ] 6. Implement SchedulingEngine
- [x] 6.1 Implement sophomore filter

  - Filter students where `currentAcademicYear - enrollmentYear + 1 == 2`
  - _Requirements: 3.1_

- [ ] 6.2 Implement per-student scheduling logic
  - Assign mandatory courses first; log warnings for missing mandatory courses
  - Pre-sort elective candidates descending by credit value


  - Greedily add electives using bitmask AND conflict check
  - Stop when elective credit threshold met or candidates exhausted; log warning if threshold not met
  - _Requirements: 3.2, 3.3, 3.4, 4.1, 4.2, 4.3_

- [ ] 6.3 Implement idempotent persist with `@Transactional` per student
  - Call `ScheduleResultMapper.deleteByStudentAndTerm` then `insertBatch` within a single `@Transactional` method
  - _Requirements: 7.1, 7.2, 7.3_

- [ ]* 6.4 Write unit tests for SchedulingEngine
  - Verify mandatory courses appear in result on small fixed input
  - Verify credit cap is respected
  - Verify conflicting courses are never co-assigned
  - Verify idempotent re-run produces same result
  - _Requirements: 3.2, 3.3, 4.4, 7.3_

- [ ]* 6.5 Write property test for SchedulingEngine — Property 3: no conflicts in result
  - **Property 3: No time conflicts in persisted schedules**
  - **Validates: Requirements 4.4**

- [ ]* 6.6 Write property test for SchedulingEngine — Property 4: mandatory courses always included
  - **Property 4: Mandatory courses always included**
  - **Validates: Requirements 3.2**

- [ ]* 6.7 Write property test for SchedulingEngine — Property 5: credit limit never exceeded
  - **Property 5: Credit limit never exceeded**
  - **Validates: Requirements 3.3**

- [ ]* 6.8 Write property test for SchedulingEngine — Property 6: conflict detection correctness
  - **Property 6: Conflict detection correctness**
  - **Validates: Requirements 4.1, 4.2**

- [ ]* 6.9 Write property test for SchedulingEngine — Property 8: only sophomores scheduled
  - **Property 8: Only sophomores are scheduled**



  - **Validates: Requirements 3.1**




- [ ]* 6.10 Write property test for SchedulingEngine — Property 9: idempotent re-run
  - **Property 9: Idempotent re-run replaces previous result**
  - **Validates: Requirements 7.1, 7.3**




- [ ] 7. Implement CourseScheduleService and wire pipeline
  - Implement `runPipeline(PipelineRequest)`: load RuleSet → parse Excel → persist courses/students → run engine → return ScheduleSummary
  - Implement `getStudentSchedule(studentNo, termName)`: query schedule_result joined with course_dictionary → return List<CourseVO>
  - _Requirements: 5.1, 5.2, 5.4_

- [ ] 8. Implement CourseScheduleController and GlobalExceptionHandler
  - Implement `POST /api/schedule/run` — deserialize `PipelineRequest`, call service, return HTTP 200 with `ScheduleSummary`
  - Implement `GET /api/schedule/result/{studentNo}/{termName}` — call service, return HTTP 200 with course list
  - Implement `GlobalExceptionHandler`: map `IllegalArgumentException` → HTTP 400, `BusinessException` → HTTP 500 with stage field
  - Implement `BusinessException` with `stage` and `message` fields
  - _Requirements: 5.1, 5.2, 5.3, 5.4, 1.2_

- [ ] 9. Checkpoint — Ensure all tests pass, ask the user if questions arise.
