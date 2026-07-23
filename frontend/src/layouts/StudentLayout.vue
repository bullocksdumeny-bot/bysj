<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()

async function logout() {
  await auth.logout()
  await router.replace('/login')
}
</script>

<template>
  <el-container class="shell">
    <el-header class="student-header">
      <span class="brand">校园事务平台</span>
      <span>{{ auth.user?.displayName }} · 学生端</span>
      <el-button link @click="logout">退出</el-button>
    </el-header>
    <el-main><router-view /></el-main>
  </el-container>
</template>

