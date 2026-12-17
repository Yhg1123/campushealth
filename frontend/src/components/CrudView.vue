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
            <el-button :icon="Refresh" circle :loading="loading" @click="load" />
          </el-tooltip>
          <el-button v-if="!hideAdd" type="primary" :icon="Plus" @click="openCreate">新增</el-button>
        </div>
      </div>

      <!-- 查询区 -->
      <SearchToolbar
        v-model:keyword="query.keyword"
        :placeholder="keywordPlaceholder"
        :loading="loading"
        @search="search"
        @reset="resetQuery"
      >
        <el-select
          v-if="showStatusFilter"
          v-model="query.status"
          placeholder="全部状态"
          clearable
          class="status-select"
          @change="search"
        >
          <el-option :label="statusOnText" :value="1" />
          <el-option :label="statusOffText" :value="0" />
        </el-select>
        <slot name="filters" />
        <template #actions>
          <slot name="toolbar-actions" />
        </template>
      </SearchToolbar>

      <!-- 数据表 -->
      <DataTable
        :loading="loading"
        :error="error"
        :row-count="list.length"
        :filtered="hasFilter"
        :empty-text="`还没有${title}数据`"
        @retry="load"
      >
        <template #empty-action>
          <el-button v-if="!hideAdd" type="primary" plain size="small" @click="openCreate">新增第一条</el-button>
        </template>

        <el-table :data="list" stripe row-key="id">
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
                  <span :class="{ 'text-muted': isEmpty(row[col.prop]) }">
                    {{ isEmpty(row[col.prop]) ? '-' : row[col.prop] }}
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
        </el-table>

        <template #footer>
          <PaginationBar
            v-model:page-num="query.pageNum"
            v-model:page-size="query.pageSize"
            :total="total"
            :loading="loading"
            @change="load"
          />
        </template>
      </DataTable>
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
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="104px"
        class="crud-form"
        scroll-to-error
        :validate-on-rule-change="false"
      >
        <el-row :gutter="18">
          <el-col v-for="field in fields" :key="field.prop" :span="field.span || 24">
            <el-form-item :label="field.label" :prop="field.prop">
              <el-input
                v-if="!field.type || field.type === 'input'"
                v-model="form[field.prop]"
                :placeholder="field.placeholder || `请输入${field.label}`"
                :maxlength="field.maxlength"
                show-word-limit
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
                :rows="field.rows || 4"
                :maxlength="field.maxlength || 200"
                show-word-limit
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
                filterable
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
                :shortcuts="field.shortcuts ? futureShortcuts() : undefined"
                :disabled-date="field.disabledPast ? disabledPastDate : undefined"
                :clearable="field.clearable !== false"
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
              <div v-if="field.tip" class="field-tip">{{ field.tip }}</div>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">
          {{ saving ? '保存中…' : '保存' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh, Upload } from '@element-plus/icons-vue'
import { uploadFile } from '@/api/auth'
import DataTable from '@/components/data/DataTable.vue'
import PaginationBar from '@/components/data/PaginationBar.vue'
import SearchToolbar from '@/components/data/SearchToolbar.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useTable } from '@/composables/useTable'
import { disabledPastDate, futureShortcuts } from '@/utils/date'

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
  useUpdateApi: { type: Boolean, default: true },
  /** 删除确认里展示的记录名称字段 */
  nameProp: { type: String, default: 'name' }
})

const emit = defineEmits(['saved'])

const { confirmDelete } = useConfirm()

const saving = ref(false)
const dialogVisible = ref(false)
const formRef = ref()
const form = ref({})

const { loading, error, list, total, query, load, search, reset, afterRemove } = useTable({
  fetcher: (params) => props.api.page({ ...props.extraQuery, ...params }),
  defaultQuery: { keyword: '', status: null }
})

const hasFilter = computed(() => {
  const keyword = String(query.keyword || '').trim()
  return Boolean(keyword) || query.status !== null
})

const rules = computed(() => {
  const result = {}
  props.fields.forEach((field) => {
    if (field.rules) {
      result[field.prop] = field.rules
    } else if (field.required) {
      result[field.prop] = [{ required: true, message: `请填写${field.label}`, trigger: field.type === 'input' || !field.type ? 'blur' : 'change' }]
    }
  })
  return result
})

function isEmpty(value) {
  return value === null || value === undefined || value === ''
}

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

function resetQuery() {
  reset({ keyword: '', status: null })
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
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请检查表单中标红的必填项')
    return
  }

  saving.value = true
  try {
    await (form.value.id
      ? props.useUpdateApi
        ? props.api.update(form.value)
        : props.api.save(form.value)
      : props.api.save(form.value))
    ElMessage.success(form.value.id ? '修改成功' : '新增成功')
    dialogVisible.value = false
    load()
    emit('saved')
  } catch {
    // 错误提示已由请求层统一弹出，这里只保证弹窗不关闭、数据不丢
  } finally {
    saving.value = false
  }
}

async function handleDelete(row) {
  const name = row[props.nameProp] || row.name || row.title
  const ok = await confirmDelete(name)
  if (!ok) return
  try {
    await props.api.remove(row.id)
    ElMessage.success('删除成功')
    afterRemove(1)
    emit('saved')
  } catch {
    // 已统一提示
  }
}

async function handleUpload(options, prop) {
  try {
    const res = await uploadFile(options.file)
    form.value[prop] = res.data.url
    ElMessage.success('图片上传成功')
  } catch {
    // 已统一提示
  }
}

defineExpose({ load, loadData: load, openEdit, openCreate })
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

.status-select {
  width: 150px;
}

.crud-form :deep(.el-form-item__label) {
  color: var(--text-2);
}

.field-tip {
  font-size: 12px;
  color: var(--text-3);
  line-height: 1.6;
  margin-top: 2px;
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
  .crud-head {
    flex-direction: column;
  }

  .status-select {
    width: 100%;
  }
}
</style>
