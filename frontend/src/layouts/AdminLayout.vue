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
    <el-aside width="220px" class="sidebar">
      <div class="brand">校园事务平台</div>
      <el-menu router :default-active="$route.path">
        <el-menu-item index="/admin">管理端工作台</el-menu-item>
        <el-menu-item v-if="auth.hasPermission('identity:user:read')" index="/admin/identity">
          身份与权限
        </el-menu-item>
        <el-menu-item v-if="auth.hasPermission('form:definition:read')" index="/admin/forms">
          动态表单
        </el-menu-item>
        <el-menu-item v-if="auth.hasPermission('workflow:design')" index="/admin/processes">
          流程设计
        </el-menu-item>
        <el-menu-item v-if="auth.hasPermission('workflow:task:handle')" index="/admin/tasks">
          我的待办
        </el-menu-item>
        <el-menu-item v-if="auth.hasPermission('workflow:design')" index="/admin/ai-workflow">AI辅助建模</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <span>业务管理端</span>
        <span class="header-user">{{ auth.user?.displayName }}</span>
        <el-button link @click="logout">退出</el-button>
      </el-header>
      <el-main><router-view /></el-main>
    </el-container>
  </el-container>
</template>
