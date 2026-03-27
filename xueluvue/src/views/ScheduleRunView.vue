<template>
  <div>
    <h2 style="margin-bottom: 20px;">排课管理</h2>

    <!-- Pipeline 配置表单 -->
    <el-card style="max-width: 720px; margin-bottom: 24px;">
      <el-form :model="form" label-width="160px" @submit.prevent="handleSubmit">

        <el-form-item label="学期名称">
          <el-input v-model="form.termName" placeholder="例：2025-Fall" />
        </el-form-item>

        <el-form-item label="当前学年">
          <el-input-number v-model="form.currentAcademicYear" :min="2000" :max="2100" />
        </el-form-item>

        <el-form-item label="课程 Excel 路径">
          <el-input v-model="form.courseExcelPath" placeholder="例：D:/data/courses.xlsx" />
          <div style="font-size:12px; color:#909399; margin-top:4px;">
            填写服务器本地绝对路径（MVP 模式）
          </div>
        </el-form-item>

        <el-form-item label="学生 Excel 路径">
          <el-input v-model="form.studentExcelPath" placeholder="例：D:/data/students.xlsx" />
        </el-form-item>

        <el-divider>排课规则 (RuleSet)</el-divider>

        <el-form-item label="最大学分上限">
          <el-input-number v-model="form.maxCredits" :min="1" :max="100" :precision="1" />
        </el-form-item>

        <el-form-item label="最低选修学分">
          <el-input-number v-model="form.minElectiveCredits" :min="0" :max="60" :precision="1" />
        </el-form-item>

        <el-form-item label="必修课代码">
          <el-input
            v-model="form.mandatoryCourseCodes"
            placeholder="例：CS101, MATH201, ENG301（逗号分隔）"
          />
          <div style="font-size:12px; color:#909399; margin-top:4px;">
            多个课程代码用英文逗号分隔，前后空格会自动清除
          </div>
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            native-type="submit"
            :loading="loading"
            :disabled="loading"
          >
            {{ loading ? '排课中...' : '开始排课' }}
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 错误提示 -->
    <el-alert
      v-if="errorMsg"
      :title="errorMsg"
      type="error"
      show-icon
      closable
      style="max-width: 720px; margin-bottom: 16px;"
      @close="errorMsg = ''"
    />

    <!-- 排课结果面板 -->
    <el-card v-if="summary" style="max-width: 720px; margin-bottom: 16px;">
      <template #header>
        <span>排课完成 — {{ summary.termName }}</span>
      </template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="已排学生数">
          {{ summary.totalStudentsScheduled }}
        </el-descriptions-item>
        <el-descriptions-item label="已分配课程数">
          {{ summary.totalCoursesAssigned }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 警告列表 -->
      <div style="margin-top: 16px;">
        <el-alert
          v-if="summary.warnings.length === 0"
          title="排课完成，无数据质量警告"
          type="success"
          show-icon
          :closable="false"
        />
        <template v-else>
          <div style="margin-bottom: 8px; font-weight: 600; color: #e6a23c;">
            数据质量警告（{{ summary.warnings.length }} 条）
          </div>
          <el-scrollbar max-height="240px">
            <div
              v-for="(w, idx) in summary.warnings"
              :key="idx"
              style="margin-bottom: 6px;"
            >
              <el-tag type="warning" size="small" style="margin-right: 6px;">{{ idx + 1 }}</el-tag>
              <span style="font-size: 13px;">{{ w }}</span>
            </div>
          </el-scrollbar>
        </template>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { runPipeline } from '../api/schedule.js'

const form = ref({
  termName: '',
  currentAcademicYear: 2025,
  courseExcelPath: '',
  studentExcelPath: '',
  maxCredits: 30,
  minElectiveCredits: 6,
  mandatoryCourseCodes: ''
})

const loading  = ref(false)
const summary  = ref(null)
const errorMsg = ref('')

async function handleSubmit() {
  errorMsg.value = ''
  summary.value  = null
  loading.value  = true

  // mandatoryCourseCodes 清洗：去空格、去空项
  const codes = form.value.mandatoryCourseCodes
    .split(',')
    .map(s => s.trim())
    .filter(s => s.length > 0)

  const payload = {
    termName:            form.value.termName,
    currentAcademicYear: form.value.currentAcademicYear,
    ruleSet: {
      maxCredits:           form.value.maxCredits,
      minElectiveCredits:   form.value.minElectiveCredits,
      mandatoryCourseCodes: codes
    },
    courseExcelPath:  form.value.courseExcelPath,
    studentExcelPath: form.value.studentExcelPath
  }

  try {
    const res = await runPipeline(payload)
    summary.value = res.data.data
  } catch (err) {
    if (err.response) {
      const body = err.response.data
      if (err.response.status === 400) {
        errorMsg.value = body.message || '请求参数错误'
      } else {
        const stage = body.stage ? `[${body.stage}] ` : ''
        errorMsg.value = stage + (body.message || '服务器内部错误')
      }
    } else {
      errorMsg.value = '网络错误，请检查后端服务是否启动'
    }
  } finally {
    loading.value = false
  }
}
</script>
