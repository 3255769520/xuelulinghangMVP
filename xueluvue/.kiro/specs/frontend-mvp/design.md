# Design Document — Frontend MVP

## Overview

基于 Vue 3 + Vite + Element Plus 的单页管理应用，对接 CampusPath Spring Boot 后端（localhost:8080）。
两个核心视图通过顶部导航切换：排课管理（触发 pipeline）和课表查询（查询学生课表）。

---

## Architecture

```mermaid
flowchart TD
    App[App.vue\n顶部导航 + router-view] --> R1[ScheduleRunView\n排课管理]
    App --> R2[ScheduleQueryView\n课表查询]
    R1 --> API1[api/schedule.js\nPOST /api/schedule/run]
    R2 --> API2[api/schedule.js\nGET /api/schedule/result]
    API1 --> BE[Spring Boot :8080]
    API2 --> BE
```

---

## Components and Interfaces

### 目录结构

```
xueluvue/
├── index.html
├── vite.config.js          # 代理 /api → localhost:8080
├── package.json
└── src/
    ├── main.js
    ├── App.vue              # 顶部导航 + <router-view>
    ├── router/index.js      # 两条路由
    ├── api/
    │   └── schedule.js      # 所有 axios 调用
    └── views/
        ├── ScheduleRunView.vue    # 排课管理页
        └── ScheduleQueryView.vue  # 课表查询页
```

### App.vue
- `el-menu` 水平导航，两个 `el-menu-item`：排课管理 / 课表查询
- `<router-view>` 渲染当前视图

### ScheduleRunView.vue
- `el-form`：termName、currentAcademicYear、courseExcelPath、studentExcelPath
  - courseExcelPath / studentExcelPath 为普通文本输入框，用户填写服务器本地绝对路径（MVP Local Path Hack）
  - 技术债务：生产环境需重构为真实 multipart 文件上传
- RuleSet 子表单：maxCredits、minElectiveCredits、mandatoryCourseCodes（逗号分隔输入）
  - mandatoryCourseCodes 转换时 MUST 执行 `.split(',').map(s => s.trim()).filter(s => s.length > 0)` 清洗脏空格
- 提交按钮：loading 状态绑定，in-flight 时禁用
- 结果面板（`el-card`）：显示 ScheduleSummary
- 警告列表（`el-alert` + `el-scrollbar`）：逐条展示 warnings

### ScheduleQueryView.vue
- `el-form`：studentNo、termName
- 查询按钮
- `el-table`：courseCode、courseName、teacherName、credit、courseType、timeDescription
- 空状态：`el-empty`

### api/schedule.js
```js
import axios from 'axios'

export const runPipeline = (data) =>
  axios.post('/api/schedule/run', data)

export const querySchedule = (studentNo, termName) =>
  axios.get(`/api/schedule/result/${studentNo}/${termName}`)
```

### vite.config.js 代理
```js
server: {
  proxy: {
    '/api': 'http://localhost:8080'
  }
}
```

---

## Data Models

### PipelineRequest（发送给后端）
```js
{
  termName: String,
  currentAcademicYear: Number,
  ruleSet: {
    maxCredits: Number,
    minElectiveCredits: Number,
    mandatoryCourseCodes: String[]
  },
  courseExcelPath: String,
  studentExcelPath: String
}
```

### ScheduleSummary（后端返回，包在 Result.data 里）
```js
{
  termName: String,
  totalStudentsScheduled: Number,
  totalCoursesAssigned: Number,
  warnings: String[]
}
```

### CourseVO（后端返回，包在 Result.data 里）
```js
{
  courseCode: String,
  courseName: String,
  teacherName: String,
  credit: Number,
  courseType: String,
  timeDescription: String,
  selectStatus: String
}
```

---

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system — essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

Property 1: PipelineRequest payload shape
*For any* form state with valid inputs, the object passed to `runPipeline()` SHALL contain all required fields: `termName`, `currentAcademicYear`, `ruleSet.maxCredits`, `ruleSet.minElectiveCredits`, `ruleSet.mandatoryCourseCodes` (as array), `courseExcelPath`, `studentExcelPath`.
**Validates: Requirements 1.2**

Property 2: Warnings list renders all items
*For any* ScheduleSummary where `warnings.length == N`, the rendered warnings list SHALL contain exactly N visible items.
**Validates: Requirements 2.1**

Property 3: Schedule query URL construction
*For any* studentNo and termName strings, the GET request URL SHALL equal `/api/schedule/result/${studentNo}/${termName}` with no extra encoding or path segments.
**Validates: Requirements 3.1**

Property 4: Course table columns completeness
*For any* array of CourseVO objects returned by the API, the rendered table SHALL display all six required columns (courseCode, courseName, teacherName, credit, courseType, timeDescription) for every row.
**Validates: Requirements 3.2**

---

## Error Handling

| Scenario | Behavior |
|----------|----------|
| HTTP 400 from /run | 显示 `result.message` 在红色 el-alert |
| HTTP 500 from /run | 显示 `result.stage + ": " + result.message` 在红色 el-alert |
| Network error | 显示 "网络错误，请检查后端服务是否启动" |
| Empty schedule result | 显示 el-empty 空状态组件 |

---

## Testing Strategy

### 单元测试（Vitest）
- `api/schedule.js`：mock axios，验证 URL 和 payload
- `ScheduleRunView`：验证表单提交逻辑、loading 状态、错误处理
- `ScheduleQueryView`：验证查询逻辑、表格渲染

### Property-Based Tests（fast-check + Vitest）
每个属性测试最少运行 100 次。

每个属性测试 MUST 标注：
```
// Feature: frontend-mvp, Property {N}: {property_text}
```

| Property | 测试文件 | Generator 策略 |
|----------|---------|---------------|
| P1: PipelineRequest payload shape | `schedule.api.test.js` | 生成随机合法表单对象，验证序列化结果包含所有字段 |
| P2: Warnings list renders all items | `ScheduleRunView.test.js` | 生成随机长度 warnings 数组，验证渲染数量 |
| P3: Schedule query URL construction | `schedule.api.test.js` | 生成随机 studentNo/termName，验证 URL 拼接 |
| P4: Course table columns completeness | `ScheduleQueryView.test.js` | 生成随机 CourseVO 数组，验证所有列存在 |
