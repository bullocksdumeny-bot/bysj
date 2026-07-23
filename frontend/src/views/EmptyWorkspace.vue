<script setup lang="ts">
defineProps<{
  title: string
  description: string
}>()
</script>

<template>
  <el-empty :description="description">
    <template #image>
      <div class="placeholder-mark">W</div>
    </template>
    <h2>{{ title }}</h2>
  </el-empty>
</template>

