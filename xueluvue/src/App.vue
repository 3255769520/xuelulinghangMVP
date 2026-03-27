<template>
  <div>
    <el-menu
      mode="horizontal"
      :default-active="activeMenu"
      @select="handleMenuSelect"
      style="padding: 0 24px;"
    >
      <el-menu-item index="/run">排课管理</el-menu-item>
      <el-menu-item index="/query">课表查询</el-menu-item>
    </el-menu>

    <div style="padding: 24px;">
      <router-view />
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'

const router = useRouter()
const route  = useRoute()

const activeMenu = computed(() => route.path)

function handleMenuSelect(path) {
  router.push(path)
}
</script>
