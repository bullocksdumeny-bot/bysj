<template>
  <main class="login-page">
    <el-card class="login-card" shadow="never">
      <template #header>
        <div>
          <h1>校园事务工作流平台</h1>
          <p>统一身份登录</p>
        </div>
      </template>
      <el-form label-position="top">
        <el-form-item label="账号">
          <el-input placeholder="阶段一暂未接入身份认证" disabled />
        </el-form-item>
        <el-form-item label="密码">
          <el-input type="password" placeholder="阶段一暂未接入身份认证" disabled />
        </el-form-item>
        <el-button type="primary" disabled class="full-width">登录</el-button>
      </el-form>
      <p class="stage-note">当前为项目骨架，登录功能将在 identity 模块阶段实现。</p>
    </el-card>
  </main>
</template>

