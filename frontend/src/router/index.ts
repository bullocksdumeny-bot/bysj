import { createRouter, createWebHistory } from 'vue-router'
import LoginView from '../views/LoginView.vue'
import AdminLayout from '../layouts/AdminLayout.vue'
import StudentLayout from '../layouts/StudentLayout.vue'
import EmptyWorkspace from '../views/EmptyWorkspace.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', name: 'login', component: LoginView },
    {
      path: '/admin',
      component: AdminLayout,
      children: [
        {
          path: '',
          name: 'admin-home',
          component: EmptyWorkspace,
          props: { title: '管理端工作台', description: '阶段一仅建立路由与布局骨架。' },
        },
      ],
    },
    {
      path: '/student',
      component: StudentLayout,
      children: [
        {
          path: '',
          name: 'student-home',
          component: EmptyWorkspace,
          props: { title: '学生端工作台', description: '阶段一仅建立路由与布局骨架。' },
        },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/login' },
  ],
})

export default router

