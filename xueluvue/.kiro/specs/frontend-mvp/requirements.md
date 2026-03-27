# Requirements Document — Frontend MVP

## Introduction

本前端是 CampusPath 排课系统的管理操作界面，基于 Vue 3 + Vite + Element Plus 构建。
管理员通过界面填写排课规则、上传 Excel 文件路径、触发排课流水线，并查询学生课表结果。
前端通过 HTTP 调用后端 REST API（Spring Boot，端口 8080）完成所有操作。

## Glossary

- **System**: CampusPath 前端 Vue 3 单页应用
- **Pipeline**: 后端排课流水线，由 POST /api/schedule/run 触发
- **RuleSet**: 排课规则 JSON 对象，包含最大学分、最低选修学分、必修课代码列表
- **ScheduleSummary**: 排课完成后后端返回的汇总信息（学生数、课程数、警告列表）
- **CourseVO**: 单门课程视图对象，包含课程代码、名称、教师、学分、类型、时间描述
- **Term**: 学期标识符，如 "2025-Fall"
- **Warning**: 排课过程中产生的数据质量提示，显示在结果面板中

## Requirements

### Requirement 1

**User Story:** As a scheduling administrator, I want a pipeline trigger form, so that I can configure and run the full scheduling pipeline from the browser.

#### Acceptance Criteria

1. WHEN the administrator opens the application, THE System SHALL display a pipeline configuration form as the default view.
2. WHEN the form is submitted, THE System SHALL send a POST request to /api/schedule/run with the form data serialized as PipelineRequest JSON.
3. WHEN the pipeline completes successfully, THE System SHALL display the ScheduleSummary (term name, student count, course count) in a result panel.
4. IF the backend returns HTTP 400, THEN THE System SHALL display the error message in a visible alert component.
5. IF the backend returns HTTP 500, THEN THE System SHALL display the stage name and error message in a visible alert component.
6. WHILE the pipeline request is in-flight, THE System SHALL display a loading indicator and disable the submit button.

---

### Requirement 2

**User Story:** As a scheduling administrator, I want to view warnings produced during the pipeline run, so that I can identify and fix data quality issues.

#### Acceptance Criteria

1. WHEN the ScheduleSummary contains a non-empty warnings list, THE System SHALL display all warnings in a scrollable list below the summary.
2. WHEN the warnings list is empty, THE System SHALL display a "no warnings" success message.
3. WHEN a warning item is displayed, THE System SHALL show the full warning text with row-level detail.

---

### Requirement 3

**User Story:** As a scheduling administrator, I want to query a student's generated schedule, so that I can verify the scheduling result for any individual student.

#### Acceptance Criteria

1. WHEN the administrator enters a student number and term name and submits the query, THE System SHALL send a GET request to /api/schedule/result/{studentNo}/{termName}.
2. WHEN the response contains course data, THE System SHALL display the courses in a table with columns: course code, course name, teacher, credit, type, time description.
3. WHEN the response data list is empty, THE System SHALL display a "no schedule found" empty state.
4. IF the request fails, THEN THE System SHALL display the error message.

---

### Requirement 4

**User Story:** As a scheduling administrator, I want a consistent and clean UI layout, so that the tool is easy to navigate.

#### Acceptance Criteria

1. THE System SHALL use a top navigation bar with the application name and two navigation items: "排课管理" and "课表查询".
2. WHEN a navigation item is clicked, THE System SHALL switch the main content area to the corresponding view without a full page reload.
3. THE System SHALL apply a consistent color theme using Element Plus default theme.
