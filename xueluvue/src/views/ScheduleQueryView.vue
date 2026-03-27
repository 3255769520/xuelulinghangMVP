<template>
  <div>
    <h2 style="margin-bottom: 20px;">课表查询</h2>

    <!-- 查询表单 -->
    <el-card style="max-width: 600px; margin-bottom: 24px;">
      <el-form :model="form" inline @submit.prevent="handleQuery">
        <el-form-item label="学号">
          <el-input v-model="form.studentNo" placeholder="例：202409001" style="width: 180px;" />
        </el-form-item>
        <el-form-item label="学期">
          <el-input v-model="form.termName" placeholder="例：2025-Fall" style="width: 140px;" />
        </el-form-item>
        <el-form-item>
          <el-button
            type="primary"
            native-type="submit"
            :loading="loading"
            :disabled="loading"
          >
            查询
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
      style="max-width: 900px; margin-bottom: 16px;"
      @close="errorMsg = ''"
    />

    <!-- 课程表格 -->
    <template v-if="queried">
      <el-empty
        v-if="courses.length === 0"
        description="未找到该学生的课表，请确认学号和学期是否正确"
        style="max-width: 900px;"
      />
      <el-table
        v-else
        :data="courses"
        border
        stripe
        style="max-width: 900px;"
      >
        <el-table-column prop="courseCode"    label="课程代码"  width="120" />
        <el-table-column prop="courseName"    label="课程名称"  min-width="160" />
        <el-table-column prop="teacherName"   label="授课教师"  width="120" />
        <el-table-column prop="credit"        label="学分"      width="80" />
        <el-table-column prop="courseType"    label="课程类型"  width="110">
          <template #default="{ row }">
            <el-tag :type="row.courseType === 'MANDATORY' ? 'danger' : 'info'" size="small">
              {{ row.courseType === 'MANDATORY' ? '必修' : '选修' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="timeDescription" label="上课时间" min-width="160" />
      </el-table>
    </template>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { querySchedule } from '../api/schedule.js'

const form = ref({ studentNo: '', termName: '' })

const loading  = ref(false)
const courses  = ref([])
const queried  = ref(false)
const errorMsg = ref('')

async function handleQuery() {
  errorMsg.value = ''
  queried.value  = false
  courses.value  = []
  loading.value  = true

  try {
    const res = await querySchedule(form.value.studentNo, form.value.termName)
    courses.value = res.data.data ?? []
    queried.value = true
  } catch (err) {
    if (err.response) {
      errorMsg.value = err.response.data?.message || '查询失败'
    } else {
      errorMsg.value = '网络错误，请检查后端服务是否启动'
    }
  } finally {
    loading.value = false
  }
}
</script>
