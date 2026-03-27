# Implementation Plan — Frontend MVP

- [x] 1. 初始化 Vue 3 + Vite 项目并配置依赖


  - 在 xueluvue/ 目录下执行 `npm create vite@latest . -- --template vue`
  - 安装依赖：`npm install element-plus axios vue-router`
  - 配置 `vite.config.js`：添加 `/api` → `http://localhost:8080` 代理，解决开发期跨域
  - 在 `main.js` 中全局注册 Element Plus
  - _Requirements: 4.3_

- [x] 2. 搭建路由和 App 骨架


  - 创建 `src/router/index.js`：定义两条路由 `/run`（ScheduleRunView）和 `/query`（ScheduleQueryView），默认重定向到 `/run`
  - 实现 `App.vue`：`el-menu` 水平导航（排课管理 / 课表查询）+ `<router-view>`，点击菜单项切换路由
  - _Requirements: 4.1, 4.2_

- [x] 3. 实现 API 层


  - 创建 `src/api/schedule.js`
  - 实现 `runPipeline(data)` → `axios.post('/api/schedule/run', data)`
  - 实现 `querySchedule(studentNo, termName)` → `axios.get('/api/schedule/result/${studentNo}/${termName}')`
  - _Requirements: 1.2, 3.1_

- [x] 3.1 为 API 层写 Property 测试 — Property 1: PipelineRequest payload shape


  - **Property 1: PipelineRequest payload shape**
  - **Validates: Requirements 1.2**

- [x] 3.2 为 API 层写 Property 测试 — Property 3: Schedule query URL construction


  - **Property 3: Schedule query URL construction**
  - **Validates: Requirements 3.1**

- [x] 4. 实现 ScheduleRunView（排课管理页）


  - 创建 `src/views/ScheduleRunView.vue`
  - 实现表单字段：termName、currentAcademicYear、courseExcelPath、studentExcelPath
  - 实现 RuleSet 子表单：maxCredits、minElectiveCredits、mandatoryCourseCodes 文本输入
  - mandatoryCourseCodes 提交前 MUST 执行 `.split(',').map(s => s.trim()).filter(s => s.length > 0)` 清洗
  - 提交时调用 `runPipeline()`，绑定 loading 状态，in-flight 期间禁用提交按钮
  - 成功后在结果面板（`el-card`）显示 ScheduleSummary（学期、学生数、课程数）
  - _Requirements: 1.1, 1.2, 1.3, 1.6_

- [x] 4.1 实现警告列表渲染

  - warnings 非空时用 `el-scrollbar` + `el-tag` 逐条展示
  - warnings 为空时显示绿色 "排课完成，无数据质量警告" 提示
  - _Requirements: 2.1, 2.2, 2.3_

- [x] 4.2 为 ScheduleRunView 写 Property 测试 — Property 2: Warnings list renders all items


  - **Property 2: Warnings list renders all items**
  - **Validates: Requirements 2.1**

- [x] 4.3 实现错误处理

  - HTTP 400：从 `error.response.data.message` 取错误信息，显示红色 `el-alert`
  - HTTP 500：显示 `error.response.data.stage + ": " + error.response.data.message`
  - 网络错误（无 response）：显示 "网络错误，请检查后端服务是否启动"
  - _Requirements: 1.4, 1.5_

- [x] 5. 实现 ScheduleQueryView（课表查询页）


  - 创建 `src/views/ScheduleQueryView.vue`
  - 实现查询表单：studentNo、termName 输入框 + 查询按钮
  - 调用 `querySchedule()` 后将结果渲染到 `el-table`
  - 表格列：课程代码、课程名称、教师、学分、类型、上课时间
  - 数据为空时显示 `el-empty` 空状态
  - 请求失败时显示错误 `el-alert`
  - _Requirements: 3.1, 3.2, 3.3, 3.4_

- [x] 5.1 为 ScheduleQueryView 写 Property 测试 — Property 4: Course table columns completeness


  - **Property 4: Course table columns completeness**
  - **Validates: Requirements 3.2**

- [x] 6. Checkpoint — 确保所有功能正常，启动开发服务器验证两个页面可正常访问



  - Ensure all tests pass, ask the user if questions arise.
