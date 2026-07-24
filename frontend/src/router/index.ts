import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const LoginView = () => import('../views/LoginView.vue')
const AdminLayout = () => import('../layouts/AdminLayout.vue')
const StudentLayout = () => import('../layouts/StudentLayout.vue')
const EmptyWorkspace = () => import('../views/EmptyWorkspace.vue')
const IdentityAdminView = () => import('../views/IdentityAdminView.vue')
const FormDefinitionsView = () => import('../views/FormDefinitionsView.vue')
const FormCenterView = () => import('../views/FormCenterView.vue')
const ProcessDefinitionsView = () => import('../views/ProcessDefinitionsView.vue')
const ProcessValidationReportView = () => import('../views/ProcessValidationReportView.vue')
const TaskInboxView = () => import('../views/TaskInboxView.vue')
const AiWorkflowView = () => import('../views/AiWorkflowView.vue')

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
        {
          path: 'ai-workflow',
          name: 'admin-ai-workflow',
          component: AiWorkflowView,
          meta: { permission: 'workflow:design' },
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
