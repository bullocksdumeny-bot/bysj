<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const loading = ref(false)
const form = reactive({ username: 'admin', password: 'Campus123!' })

async function submit() {
  loading.value = true
  try {
    await auth.login(form.username, form.password)
    const fallback = auth.user?.roles.includes('STUDENT') ? '/student' : '/admin'
    await router.replace((route.query.redirect as string) || fallback)
  } catch (error: any) {
    ElMessage.error(error.response?.data?.message || '登录失败，请检查账号和密码')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="login-page">
    <el-card class="login-card" shadow="never">
      <template #header>
        <div>
          <h1>校园事务工作流平台</h1>
          <p>统一身份登录</p>
        </div>
      </template>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="账号">
          <el-input v-model="form.username" autocomplete="username" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" autocomplete="current-password"
                    show-password @keyup.enter="submit" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="loading" class="full-width">
          登录
        </el-button>
      </el-form>
      <p class="stage-note">开发账号见 README；演示密码不得用于生产环境。</p>
    </el-card>
  </main>
</template>

