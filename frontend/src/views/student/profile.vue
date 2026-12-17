<template>
  <div class="page-container">
    <el-row :gutter="16">
      <el-col :md="8" :sm="24">
        <div class="page-card profile-card">
          <el-avatar :size="82" :src="form.avatar || ''">
            {{ (form.name || 'S').slice(0, 1) }}
          </el-avatar>
          <div class="profile-name">{{ form.name }}</div>
          <div class="profile-no">{{ form.studentNo }}</div>
          <el-tag size="small" effect="plain" style="margin-top: 8px">{{ form.college }} · {{ form.major }}</el-tag>
          <el-divider />
          <div class="profile-item"><span>班级</span><b>{{ form.className || '-' }}</b></div>
          <div class="profile-item"><span>手机号</span><b>{{ form.phone || '-' }}</b></div>
          <div class="profile-item"><span>邮箱</span><b>{{ form.email || '-' }}</b></div>
          <div class="profile-item"><span>血型</span><b>{{ form.bloodType || '-' }}</b></div>
        </div>
      </el-col>

      <el-col :md="16" :sm="24">
        <div class="page-card">
          <div class="page-header">
            <div>
              <div class="page-title">资料维护</div>
              <div class="page-subtitle">学号、登录账号由管理员维护，可自行修改联系方式与身体基础信息</div>
            </div>
          </div>
          <el-form ref="formRef" :model="form" label-width="100px" style="max-width: 640px">
            <el-row :gutter="16">
              <el-col :span="12">
                <el-form-item label="姓名">
                  <el-input v-model="form.name" disabled />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="性别">
                  <el-input v-model="form.gender" disabled />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="出生日期">
                  <el-date-picker
                    v-model="form.birthday"
                    type="date"
                    value-format="YYYY-MM-DD"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="手机号">
                  <el-input v-model="form.phone" placeholder="请输入手机号" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="邮箱">
                  <el-input v-model="form.email" placeholder="请输入邮箱" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="学院">
                  <el-input v-model="form.college" placeholder="请输入学院" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="专业">
                  <el-input v-model="form.major" placeholder="请输入专业" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="班级">
                  <el-input v-model="form.className" placeholder="请输入班级" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="身高(cm)">
                  <el-input-number v-model="form.height" :min="100" :max="220" :precision="1" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="体重(kg)">
                  <el-input-number v-model="form.weight" :min="25" :max="200" :precision="1" style="width: 100%" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="血型">
                  <el-select v-model="form.bloodType" placeholder="请选择血型" style="width: 100%">
                    <el-option v-for="item in ['A', 'B', 'O', 'AB']" :key="item" :label="item" :value="item" />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="头像">
                  <el-upload :show-file-list="false" :http-request="handleUpload" accept="image/*">
                    <el-avatar :size="48" :src="form.avatar || ''">
                      {{ (form.name || 'S').slice(0, 1) }}
                    </el-avatar>
                  </el-upload>
                </el-form-item>
              </el-col>
            </el-row>
            <el-button type="primary" :loading="saving" @click="save">保存资料</el-button>
          </el-form>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { uploadFile } from '@/api/auth'
import { getProfile, updateProfile } from '@/api/user'
import { useUserStore } from '@/store/user'

const formRef = ref()
const saving = ref(false)
const form = ref({})
const userStore = useUserStore()

async function loadData() {
  const res = await getProfile()
  form.value = res.data || {}
}

async function handleUpload(options) {
  const res = await uploadFile(options.file)
  form.value.avatar = res.data.url
  ElMessage.success('头像上传成功')
}

async function save() {
  saving.value = true
  try {
    await updateProfile(form.value)
    ElMessage.success('资料已更新')
    if (form.value.avatar) {
      userStore.setUser({ ...userStore.state.user, avatar: form.value.avatar })
    }
    loadData()
  } finally {
    saving.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.profile-card {
  text-align: center;
}

.profile-name {
  font-size: 18px;
  font-weight: 600;
  margin-top: 12px;
  color: #1f2d3d;
}

.profile-no {
  font-size: 13px;
  color: #909399;
  margin-top: 4px;
}

.profile-item {
  display: flex;
  justify-content: space-between;
  font-size: 13.5px;
  padding: 7px 0;
  color: #6b7c8f;
}

.profile-item b {
  color: #1f2d3d;
  font-weight: 500;
}
</style>
