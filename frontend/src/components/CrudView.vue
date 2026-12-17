<template>
  <div class="page-container">
    <div class="page-card">
      <!-- 页头 -->
      <div class="crud-head">
        <div class="crud-title-wrap">
          <div class="page-title">{{ title }}</div>
          <div v-if="subtitle" class="page-subtitle">{{ subtitle }}</div>
        </div>
        <div class="crud-head-actions">
          <span class="record-count">共 <b>{{ total }}</b> 条记录</span>
          <el-tooltip content="刷新数据" placement="top">
            <el-button :icon="Refresh" circle @click="loadData" />
          </el-tooltip>
          <el-button v-if="!hideAdd" type="primary" :icon="Plus" @click="openCreate">新增</el-button>
        </div>
      </div>

      <!-- 查询区 -->
      <div class="search-bar">
        <el-input
          v-model="query.keyword"
          :placeholder="keywordPlaceholder"
          clearable
          class="keyword-input"
          :prefix-icon="Search"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select
          v-if="showStatusFilter"
          v-model="query.status"
          placeholder="全部状态"
          clearable
          style="width: 150px"
          @change="handleSearch"
        >
          <el-option :label="statusOnText" :value="1" />
          <el-option :label="statusOffText" :value="0" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="RefreshLeft" @click="resetQuery">重置</el-button>
        <slot name="filters" />
      </div>

      <!-- 数据表 -->
      <el-table v-loading="loading" :data="list" stripe row-key="id">
        <el-table-column v-if="showIndex" type="index" label="#" width="56" align="center" :index="indexMethod" />
        <el-table-column
          v-for="col in columns"
          :key="col.prop"
          :prop="col.prop"
          :label="col.label"
          :width="col.width"
          :min-width="col.minWidth"
          :align="col.align || 'left'"
          :show-overflow-tooltip="col.tooltip !== false"
        >
          <template #default="{ row }">
            <slot :name="'col-' + col.prop" :row="row">
              <template v-if="col.type === 'tag'">
                <el-tag :type="tagType(col, row[col.prop])" size="small" effect="light" round disable-transitions>
                  {{ optionText(col, row[col.prop]) }}
                </el-tag>
              </template>
              <template v-else-if="col.type === 'switch'">
                <el-tag :type="row[col.prop] === 1 ? 'success' : 'info'" size="small" effect="light" round disable-transitions>
                  {{ row[col.prop] === 1 ? statusOnText : statusOffText }}
                </el-tag>
              </template>
              <template v-else-if="col.type === 'image'">
                <el-image
                  v-if="row[col.prop]"
                  :src="row[col.prop]"
                  style="width: 52px; height: 36px; border-radius: 6px"
                  fit="cover"
                  :preview-src-list="[row[col.prop]]"
                  preview-teleported
                />
                <span v-else class="text-muted">-</span>
              </template>
              <template v-else-if="col.type === 'option'">
                {{ optionText(col, row[col.prop]) }}
              </template>
              <template v-else>
                <span :class="{ 'text-muted': row[col.prop] === null || row[col.prop] === undefined || row[col.prop] === '' }">
                  {{ row[col.prop] ?? '-' }}
                </span>
              </template>
            </slot>
          </template>
        </el-table-column>
        <el-table-column label="操作" :width="actionWidth" fixed="right" align="center">
          <template #default="{ row }">
            <slot name="actions" :row="row">
              <el-button v-if="!hideEdit" link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="!hideDelete" link type="danger" @click="handleDelete(row)">删除</el-button>
            </slot>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="没有找到符合条件的数据" :image-size="96" />
        </template>
      </el-table>

      <div class="table-pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50]"
          background
          layout="total, sizes, prev, pager, next, jumper"
          @size-change="loadData"
          @current-change="loadData"
        />
      </div>
    </div>

    <!-- 新增 / 编辑 -->
    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? `编辑${title}` : `新增${title}`"
      :width="dialogWidth"
      destroy-on-close
      align-center
      :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="rules" label-width="104px" class="crud-form">
        <el-row :gutter="18">
          <el-col v-for="field in fields" :key="field.prop" :span="field.span || 24">
            <el-form-item :label="field.label" :prop="field.prop">
              <el-input
                v-if="!field.type || field.type === 'input'"
                v-model="form[field.prop]"
                :placeholder="field.placeholder || `请输入${field.label}`"
                clearable
              />
              <el-input
                v-else-if="field.type === 'password'"
                v-model="form[field.prop]"
                type="password"
                show-password
                :placeholder="field.placeholder || `请输入${field.label}`"
              />
              <el-input
                v-else-if="field.type === 'textarea'"
                v-model="form[field.prop]"
                type="textarea"
                :rows="4"
                :placeholder="field.placeholder || `请输入${field.label}`"
              />
              <el-input-number
                v-else-if="field.type === 'number'"
                v-model="form[field.prop]"
                :min="field.min ?? 0"
                :max="field.max"
                :precision="field.precision"
                :step="field.step || 1"
                controls-position="right"
                style="width: 100%"
              />
              <el-select
                v-else-if="field.type === 'select'"
                v-model="form[field.prop]"
                :placeholder="`请选择${field.label}`"
                clearable
                style="width: 100%"
              >
                <el-option v-for="opt in field.options || []" :key="opt.value" :label="opt.label" :value="opt.value" />
              </el-select>
              <el-radio-group v-else-if="field.type === 'radio'" v-model="form[field.prop]">
                <el-radio v-for="opt in field.options || []" :key="opt.value" :value="opt.value">
                  {{ opt.label }}
                </el-radio>
              </el-radio-group>
              <el-switch
                v-else-if="field.type === 'switch'"
                v-model="form[field.prop]"
                :active-value="1"
                :inactive-value="0"
                :active-text="field.activeText || statusOnText"
                :inactive-text="field.inactiveText || statusOffText"
              />
              <el-date-picker
                v-else-if="field.type === 'date'"
                v-model="form[field.prop]"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="请选择日期"
                style="width: 100%"
              />
              <el-date-picker
                v-else-if="field.type === 'datetime'"
                v-model="form[field.prop]"
                type="datetime"
                value-format="YYYY-MM-DD HH:mm:ss"
                placeholder="请选择时间"
                style="width: 100%"
              />
              <el-upload
                v-else-if="field.type === 'image'"
                :show-file-list="false"
                :http-request="(opts) => handleUpload(opts, field.prop)"
                accept="image/*"
              >
                <img v-if="form[field.prop]" :src="form[field.prop]" class="upload-preview" />
                <div v-else class="upload-empty">
                  <el-icon :size="18"><Upload /></el-icon>
                  <span>上传图片</span>
                </div>
              </el-upload>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh, RefreshLeft, Search, Upload } from '@element-plus/icons-vue'
import { uploadFile } from '@/api/auth'

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  columns: { type: Array, default: () => [] },
  fields: { type: Array, default: () => [] },
  api: { type: Object, required: true },
  defaults: { type: Object, default: () => ({}) },
  extraQuery: { type: Object, default: () => ({}) },
  keywordPlaceholder: { type: String, default: '输入关键字搜索' },
  showStatusFilter: { type: Boolean, default: false },
  statusOnText: { type: String, default: '启用' },
  statusOffText: { type: String, default: '禁用' },
  hideAdd: { type: Boolean, default: false },
  hideEdit: { type: Boolean, default: false },
  hideDelete: { type: Boolean, default: false },
  showIndex: { type: Boolean, default: true },
  actionWidth: { type: [String, Number], default: 150 },
  dialogWidth: { type: String, default: '680px' },
  useUpdateApi: { type: Boolean, default: true }
})

const emit = defineEmits(['saved'])

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const total = ref(0)
const dialogVisible = ref(false)
const formRef = ref()
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '', status: null })
const form = ref({})

const rules = computed(() => {
  const result = {}
  props.fields.forEach((field) => {
    if (field.rules) {
      result[field.prop] = field.rules
    } else if (field.required) {
      result[field.prop] = [{ required: true, message: `请填写${field.label}`, trigger: 'blur' }]
    }
  })
  return result
})

function indexMethod(index) {
  return (query.pageNum - 1) * query.pageSize + index + 1
}

function optionText(col, value) {
  const opt = (col.options || []).find((item) => item.value === value)
  return opt ? opt.label : value ?? '-'
}

function tagType(col, value) {
  const opt = (col.options || []).find((item) => item.value === value)
  return opt?.type || 'info'
}

async function loadData() {
  loading.value = true
  try {
    const params = { ...props.extraQuery }
    Object.keys(query).forEach((key) => {
      const value = query[key]
      if (value !== '' && value !== null && value !== undefined) {
        params[key] = value
      }
    })
    const res = await props.api.page(params)
    list.value = res.data?.records || []
    total.value = res.data?.total || 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  loadData()
}

function resetQuery() {
  query.keyword = ''
  query.status = null
  query.pageNum = 1
  loadData()
}

function openCreate() {
  form.value = { ...props.defaults }
  dialogVisible.value = true
}

function openEdit(row) {
  form.value = { ...row }
  dialogVisible.value = true
}

async function submit() {
  await formRef.value.validate()
  saving.value = true
  try {
    if (form.value.id) {
      await (props.useUpdateApi ? props.api.update(form.value) : props.api.save(form.value))
      ElMessage.success('修改成功')
    } else {
      await props.api.save(form.value)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
    emit('saved')
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  await ElMessageBox.confirm('删除后不可恢复，确定继续吗？', '删除确认', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
  await props.api.remove(row.id)
  ElMessage.success('删除成功')
  if (list.value.length === 1 && query.pageNum > 1) query.pageNum -= 1
  loadData()
  emit('saved')
}

async function handleUpload(options, prop) {
  const res = await uploadFile(options.file)
  form.value[prop] = res.data.url
  ElMessage.success('上传成功')
}

onMounted(loadData)

defineExpose({ loadData, openEdit, openCreate })
</script>

<style scoped>
.crud-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 14px;
}

.crud-head-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}

.record-count {
  font-size: 12.5px;
  color: var(--text-3);
}

.record-count b {
  color: var(--brand-600);
  font-size: 14px;
  font-variant-numeric: tabular-nums;
}

.keyword-input {
  width: 240px;
}

.crud-form :deep(.el-form-item__label) {
  color: var(--text-2);
}

.upload-preview {
  width: 128px;
  height: 76px;
  object-fit: cover;
  border-radius: 8px;
  border: 1px solid var(--line-strong);
  cursor: pointer;
}

.upload-empty {
  width: 128px;
  height: 76px;
  border: 1px dashed var(--line-strong);
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
  color: var(--text-3);
  font-size: 12px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.upload-empty:hover {
  border-color: var(--brand-400);
  color: var(--brand-600);
  background: #f7fbff;
}

@media (max-width: 768px) {
  .keyword-input {
    width: 100%;
  }

  .crud-head {
    flex-direction: column;
  }
}
</style>
