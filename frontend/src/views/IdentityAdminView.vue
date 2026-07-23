<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { http } from '../api/http'
import type { ApiResponse } from '../types/auth'

interface UserRow {
  id: number
  username: string
  displayName: string
  email?: string
  enabled: boolean
  roleIds: number[]
  departmentIds: number[]
}
interface DepartmentRow {
  id: number
  parentId?: number
  code: string
  name: string
  leaderUserId?: number
  enabled: boolean
}
interface RoleRow {
  id: number
  code: string
  name: string
  description?: string
  builtIn: boolean
  enabled: boolean
  permissionIds: number[]
}
interface PermissionRow { id: number; code: string; name: string }

const users = ref<UserRow[]>([])
const departments = ref<DepartmentRow[]>([])
const roles = ref<RoleRow[]>([])
const permissions = ref<PermissionRow[]>([])
const userDialog = ref(false)
const departmentDialog = ref(false)
const roleDialog = ref(false)
const userForm = reactive({
  id: 0, username: '', password: '', displayName: '', email: '',
  enabled: true, roleIds: [] as number[], departmentIds: [] as number[],
})
const departmentForm = reactive({
  id: 0, parentId: undefined as number | undefined, code: '', name: '',
  leaderUserId: undefined as number | undefined, enabled: true,
})
const roleForm = reactive({
  id: 0, code: '', name: '', description: '', enabled: true, permissionIds: [] as number[],
})

async function loadAll() {
  const [userResult, departmentResult, roleResult, permissionResult] = await Promise.all([
    http.get<ApiResponse<UserRow[]>>('/admin/users'),
    http.get<ApiResponse<DepartmentRow[]>>('/admin/departments'),
    http.get<ApiResponse<RoleRow[]>>('/admin/roles'),
    http.get<ApiResponse<PermissionRow[]>>('/admin/permissions'),
  ])
  users.value = userResult.data.data
  departments.value = departmentResult.data.data
  roles.value = roleResult.data.data
  permissions.value = permissionResult.data.data
}

function editUser(row?: UserRow) {
  Object.assign(userForm, row
    ? { ...row, password: '' }
    : { id: 0, username: '', password: '', displayName: '', email: '', enabled: true, roleIds: [], departmentIds: [] })
  userDialog.value = true
}

async function saveUser() {
  if (userForm.id) {
    await http.put(`/admin/users/${userForm.id}`, {
      displayName: userForm.displayName, email: userForm.email || null, enabled: userForm.enabled,
      newPassword: userForm.password || null, roleIds: userForm.roleIds, departmentIds: userForm.departmentIds,
    })
  } else {
    await http.post('/admin/users', {
      username: userForm.username, password: userForm.password, displayName: userForm.displayName,
      email: userForm.email || null, roleIds: userForm.roleIds, departmentIds: userForm.departmentIds,
    })
  }
  userDialog.value = false
  ElMessage.success('用户已保存')
  await loadAll()
}

function editDepartment(row?: DepartmentRow) {
  Object.assign(departmentForm, row || {
    id: 0, parentId: undefined, code: '', name: '', leaderUserId: undefined, enabled: true,
  })
  departmentDialog.value = true
}

async function saveDepartment() {
  const payload = { ...departmentForm, parentId: departmentForm.parentId || null,
    leaderUserId: departmentForm.leaderUserId || null }
  if (departmentForm.id) await http.put(`/admin/departments/${departmentForm.id}`, payload)
  else await http.post('/admin/departments', payload)
  departmentDialog.value = false
  ElMessage.success('部门已保存')
  await loadAll()
}

function editRole(row?: RoleRow) {
  Object.assign(roleForm, row || {
    id: 0, code: '', name: '', description: '', enabled: true, permissionIds: [],
  })
  roleDialog.value = true
}

async function saveRole() {
  if (roleForm.id) {
    await http.put(`/admin/roles/${roleForm.id}`, {
      name: roleForm.name, description: roleForm.description, enabled: roleForm.enabled,
      permissionIds: roleForm.permissionIds,
    })
  } else {
    await http.post('/admin/roles', roleForm)
  }
  roleDialog.value = false
  ElMessage.success('角色已保存')
  await loadAll()
}

onMounted(() => loadAll().catch(() => ElMessage.error('加载身份数据失败')))
</script>

<template>
  <section>
    <div class="page-heading">
      <div><h1>身份与权限</h1><p>维护用户、部门、角色及其关系。</p></div>
    </div>
    <el-tabs>
      <el-tab-pane label="用户">
        <el-button v-permission="'identity:user:write'" type="primary" @click="editUser()">新增用户</el-button>
        <el-table :data="users">
          <el-table-column prop="username" label="账号" />
          <el-table-column prop="displayName" label="姓名" />
          <el-table-column prop="email" label="邮箱" />
          <el-table-column label="状态"><template #default="{ row }">{{ row.enabled ? '启用' : '停用' }}</template></el-table-column>
          <el-table-column label="操作"><template #default="{ row }">
            <el-button v-permission="'identity:user:write'" link type="primary" @click="editUser(row)">编辑</el-button>
          </template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="部门">
        <el-button v-permission="'identity:department:write'" type="primary" @click="editDepartment()">新增部门</el-button>
        <el-table :data="departments">
          <el-table-column prop="code" label="编码" /><el-table-column prop="name" label="名称" />
          <el-table-column prop="leaderUserId" label="负责人用户 ID" />
          <el-table-column label="操作"><template #default="{ row }">
            <el-button v-permission="'identity:department:write'" link type="primary" @click="editDepartment(row)">编辑</el-button>
          </template></el-table-column>
        </el-table>
      </el-tab-pane>
      <el-tab-pane label="角色">
        <el-button v-permission="'identity:role:write'" type="primary" @click="editRole()">新增角色</el-button>
        <el-table :data="roles">
          <el-table-column prop="code" label="编码" /><el-table-column prop="name" label="名称" />
          <el-table-column label="类型"><template #default="{ row }">{{ row.builtIn ? '内置' : '自定义' }}</template></el-table-column>
          <el-table-column label="操作"><template #default="{ row }">
            <el-button v-permission="'identity:role:write'" link type="primary" @click="editRole(row)">编辑</el-button>
          </template></el-table-column>
        </el-table>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="userDialog" :title="userForm.id ? '编辑用户' : '新增用户'" width="560px">
      <el-form label-position="top">
        <el-form-item label="账号"><el-input v-model="userForm.username" :disabled="Boolean(userForm.id)" /></el-form-item>
        <el-form-item :label="userForm.id ? '新密码（留空不修改）' : '密码'"><el-input v-model="userForm.password" type="password" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="userForm.displayName" /></el-form-item>
        <el-form-item label="邮箱"><el-input v-model="userForm.email" /></el-form-item>
        <el-form-item label="角色"><el-select v-model="userForm.roleIds" multiple>
          <el-option v-for="role in roles" :key="role.id" :label="role.name" :value="role.id" />
        </el-select></el-form-item>
        <el-form-item label="部门（第一项为主部门）"><el-select v-model="userForm.departmentIds" multiple>
          <el-option v-for="department in departments" :key="department.id" :label="department.name" :value="department.id" />
        </el-select></el-form-item>
        <el-switch v-if="userForm.id" v-model="userForm.enabled" active-text="启用" />
      </el-form>
      <template #footer><el-button @click="userDialog = false">取消</el-button><el-button type="primary" @click="saveUser">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="departmentDialog" :title="departmentForm.id ? '编辑部门' : '新增部门'" width="520px">
      <el-form label-position="top">
        <el-form-item label="编码"><el-input v-model="departmentForm.code" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="departmentForm.name" /></el-form-item>
        <el-form-item label="上级部门"><el-select v-model="departmentForm.parentId" clearable>
          <el-option v-for="department in departments.filter(item => item.id !== departmentForm.id)" :key="department.id" :label="department.name" :value="department.id" />
        </el-select></el-form-item>
        <el-form-item label="负责人"><el-select v-model="departmentForm.leaderUserId" clearable>
          <el-option v-for="user in users" :key="user.id" :label="user.displayName" :value="user.id" />
        </el-select></el-form-item>
        <el-switch v-model="departmentForm.enabled" active-text="启用" />
      </el-form>
      <template #footer><el-button @click="departmentDialog = false">取消</el-button><el-button type="primary" @click="saveDepartment">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="roleDialog" :title="roleForm.id ? '编辑角色' : '新增角色'" width="560px">
      <el-form label-position="top">
        <el-form-item label="编码"><el-input v-model="roleForm.code" :disabled="Boolean(roleForm.id)" /></el-form-item>
        <el-form-item label="名称"><el-input v-model="roleForm.name" /></el-form-item>
        <el-form-item label="说明"><el-input v-model="roleForm.description" /></el-form-item>
        <el-form-item label="权限"><el-select v-model="roleForm.permissionIds" multiple>
          <el-option v-for="item in permissions" :key="item.id" :label="`${item.name} (${item.code})`" :value="item.id" />
        </el-select></el-form-item>
        <el-switch v-if="roleForm.id" v-model="roleForm.enabled" active-text="启用" />
      </el-form>
      <template #footer><el-button @click="roleDialog = false">取消</el-button><el-button type="primary" @click="saveRole">保存</el-button></template>
    </el-dialog>
  </section>
</template>
