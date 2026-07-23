import { createRouter, createWebHistory } from 'vue-router'
import LoginView from '../views/LoginView.vue'
import AdminLayout from '../layouts/AdminLayout.vue'
import StudentLayout from '../layouts/StudentLayout.vue'
import EmptyWorkspace from '../views/EmptyWorkspace.vue'
import IdentityAdminView from '../views/IdentityAdminView.vue'
import FormDefinitionsView from '../views/FormDefinitionsView.vue'
import FormCenterView from '../views/FormCenterView.vue'
import ProcessDefinitionsView from '../views/ProcessDefinitionsView.vue'
import ProcessValidationReportView from '../views/ProcessValidationReportView.vue'
import TaskInboxView from '../views/TaskInboxView.vue'
import { useAuthStore } from '../stores/auth'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', name: 'login', component: LoginView, meta: { public: true } },
    {
      path: '/admin',
      component: AdminLayout,
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'admin-home',
          component: EmptyWorkspace,
          props: { title: '管理端工作台', description: '请选择身份与权限管理功能。' },
        },
        {
          path: 'identity',
          name: 'admin-identity',
          component: IdentityAdminView,
          meta: { permission: 'identity:user:read' },
        },
        {
          path: 'forms',
          name: 'admin-forms',
          component: FormDefinitionsView,
          meta: { permission: 'form:definition:read' },
        },
        {
          path: 'processes',
          name: 'admin-processes',
          component: ProcessDefinitionsView,
          meta: { permission: 'workflow:design' },
        },
        {
          path: 'processes/:id/validation',
          name: 'admin-process-validation',
          component: ProcessValidationReportView,
          meta: { anyPermission: ['workflow:design', 'workflow:review'] },
        },
        {
          path: 'tasks',
          name: 'admin-tasks',
          component: TaskInboxView,
          meta: { permission: 'workflow:task:handle' },
        },
      ],
    },
    {
      path: '/student',
      component: StudentLayout,
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          name: 'student-home',
          component: FormCenterView,
        },
      ],
    },
    { path: '/:pathMatch(.*)*', redirect: '/login' },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (to.meta.public) return true
  if (!auth.authenticated && !(await auth.refresh())) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  const permission = to.meta.permission as string | undefined
  if (permission && !auth.hasPermission(permission)) {
    return auth.user?.roles.includes('STUDENT') ? '/student' : '/admin'
  }
  const anyPermission = to.meta.anyPermission as string[] | undefined
  if (anyPermission && !anyPermission.some((item) => auth.hasPermission(item))) {
    return auth.user?.roles.includes('STUDENT') ? '/student' : '/admin'
  }
  return true
})

export default router
