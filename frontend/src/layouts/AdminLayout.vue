<template>
  <el-container class="shell">
    <el-aside width="220px" class="sidebar">
      <div class="brand">校园事务平台</div>
      <el-menu default-active="/admin" router>
        <el-menu-item index="/admin">管理端工作台</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">业务管理端</el-header>
      <el-main><router-view /></el-main>
    </el-container>
  </el-container>
</template>

