<template>
  <div class="page-container">
    <div class="page-card">
      <div class="page-header">
        <div>
          <div class="page-title">体检预约</div>
          <div class="page-subtitle">选择体检套餐、医院与日期后提交，校医院或医生审核通过后按约定时间前往</div>
        </div>
        <el-button type="primary" :icon="Plus" @click="openBook">发起预约</el-button>
      </div>

      <el-row :gutter="14">
        <el-col v-for="item in types" :key="item.id" :xs="24" :sm="12" :md="6">
          <div
            class="type-card"
            :class="{ active: bookForm.checkupTypeId === item.id }"
            @click="selectType(item)"
          >
            <div class="type-head">
              <span class="type-name">{{ item.name }}</span>
              <span v-if="bookForm.checkupTypeId === item.id" class="type-badge">已选</span>
            </div>
            <div class="type-price">￥{{ item.price }}<span class="type-unit">/次</span></div>
            <div class="type-items">{{ item.items }}</div>
            <div class="type-crowd">适宜人群：{{ item.suitableCrowd || '全体学生' }}</div>
          </div>
        </el-col>
      </el-row>
    </div>

    <div class="page-card" style="margin-top: 16px">
      <div class="page-header">
        <div>
          <div class="page-title">我的预约记录</div>
        </div>
        <el-button :icon="Refresh" :loading="loading" @click="load">刷新</el-button>
      </div>

      <DataTable
        :loading="loading"
        :error="error"
        :row-count="list.length"
        empty-text="还没有预约记录"
        empty-hint="选择上方体检套餐即可发起第一次预约。"
        @retry="load"
      >
        <el-table :data="list" stripe row-key="id">
          <el-table-column prop="checkupTypeName" label="体检套餐" min-width="150" />
          <el-table-column prop="hospitalName" label="医院" min-width="170" show-overflow-tooltip />
          <el-table-column prop="appointmentDate" label="预约日期" width="120" />
          <el-table-column prop="timeSlot" label="时段" width="130" />
          <el-table-column prop="statusText" label="状态" width="100">
            <template #default="{ row }">
              <el-tag :type="['warning', 'success', 'danger', 'info', 'info'][row.status]" size="small" effect="light" round>
                {{ row.statusText }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="auditRemark" label="审核意见" min-width="160" show-overflow-tooltip>
            <template #default="{ row }">
              <span :class="{ 'text-muted': !row.auditRemark }">{{ row.auditRemark || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="remark" label="我的备注" min-width="140" show-overflow-tooltip>
            <template #default="{ row }">
              <span :class="{ 'text-muted': !row.remark }">{{ row.remark || '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提交时间" width="170" />
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 0 || row.status === 1" link type="warning" @click="cancel(row)">
                取消预约
              </el-button>
              <span v-else class="text-muted">-</span>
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

    <el-dialog v-model="bookVisible" title="发起体检预约" width="560px">
      <el-form ref="formRef" :model="bookForm" :rules="rules" label-width="100px">
        <el-form-item label="体检套餐" prop="checkupTypeId">
          <el-select v-model="bookForm.checkupTypeId" placeholder="请选择套餐" style="width: 100%">
            <el-option v-for="item in types" :key="item.id" :label="`${item.name}（￥${item.price}）`" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="体检医院" prop="hospitalId">
          <el-select v-model="bookForm.hospitalId" placeholder="请选择医院" style="width: 100%" @change="onHospitalChange">
            <el-option v-for="item in hospitals" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="预约日期" prop="appointmentDate">
          <el-date-picker
            v-model="bookForm.appointmentDate"
            type="date"
            value-format="YYYY-MM-DD"
            :shortcuts="futureShortcuts()"
            :disabled-date="disabledPastDate"
            placeholder="请选择日期（可点右侧快捷项）"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="预约时段" prop="timeSlot">
          <el-select v-model="bookForm.timeSlot" placeholder="请选择时段" style="width: 100%">
            <el-option v-for="slot in slots" :key="slot" :label="slot" :value="slot" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input
            v-model="bookForm.remark"
            type="textarea"
            :rows="3"
            maxlength="100"
            show-word-limit
            placeholder="如有特殊需求可在此说明（选填）"
          />
        </el-form-item>
      </el-form>
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="体检前一天请清淡饮食，体检当天需空腹 8 小时以上，并携带学生证。"
      />
      <template #footer>
        <el-button :disabled="saving" @click="bookVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">
          {{ saving ? '提交中…' : '提交预约' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import { checkupTypeList, hospitalList } from '@/api/basic'
import { appointmentCancel, appointmentCreate, appointmentPage } from '@/api/service'
import DataTable from '@/components/data/DataTable.vue'
import PaginationBar from '@/components/data/PaginationBar.vue'
import { useConfirm } from '@/composables/useConfirm'
import { useTable } from '@/composables/useTable'
import { disabledPastDate, futureShortcuts } from '@/utils/date'

const { confirm } = useConfirm()
const { loading, error, list, total, query, load, afterRemove } = useTable({
  fetcher: appointmentPage,
  defaultQuery: {},
  pageSize: 10
})

const saving = ref(false)
const types = ref([])
const hospitals = ref([])
const slots = ref([])
const bookVisible = ref(false)
const formRef = ref()

const bookForm = reactive({
  checkupTypeId: null,
  hospitalId: null,
  appointmentDate: '',
  timeSlot: '',
  remark: ''
})

const rules = {
  checkupTypeId: [{ required: true, message: '请选择体检套餐', trigger: 'change' }],
  hospitalId: [{ required: true, message: '请选择医院', trigger: 'change' }],
  appointmentDate: [{ required: true, message: '请选择预约日期', trigger: 'change' }],
  timeSlot: [{ required: true, message: '请选择预约时段', trigger: 'change' }]
}

function selectType(item) {
  bookForm.checkupTypeId = item.id
  openBook()
}

function onHospitalChange(id) {
  const hospital = hospitals.value.find((item) => item.id === id)
  slots.value = hospital?.timeSlots ? hospital.timeSlots.split(',').filter(Boolean) : []
  bookForm.timeSlot = ''
}

function openBook() {
  bookForm.appointmentDate = ''
  bookForm.timeSlot = ''
  bookForm.remark = ''
  if (!bookForm.hospitalId && hospitals.value.length) {
    bookForm.hospitalId = hospitals.value[0].id
    onHospitalChange(bookForm.hospitalId)
  }
  bookVisible.value = true
}

async function submit() {
  try {
    await formRef.value.validate()
  } catch {
    ElMessage.warning('请把带 * 的项目填写完整')
    return
  }
  saving.value = true
  try {
    await appointmentCreate({ ...bookForm })
    ElMessage.success('预约已提交，请等待审核')
    bookVisible.value = false
    load()
  } catch {
    // 错误提示已统一处理，弹窗保持打开便于修改
  } finally {
    saving.value = false
  }
}

async function cancel(row) {
  const ok = await confirm(`确定取消 ${row.appointmentDate} ${row.timeSlot} 的体检预约吗？`, {
    title: '取消预约',
    confirmText: '取消预约',
    cancelText: '再想想',
    danger: true
  })
  if (!ok) return
  try {
    await appointmentCancel(row.id)
    ElMessage.success('已取消该预约')
    afterRemove(1)
  } catch {
    // 错误提示已统一处理
  }
}

onMounted(async () => {
  const [t, h] = await Promise.all([checkupTypeList(), hospitalList()])
  types.value = t.data || []
  hospitals.value = h.data || []
  if (hospitals.value.length) {
    bookForm.hospitalId = hospitals.value[0].id
    onHospitalChange(bookForm.hospitalId)
  }
})
</script>

<style scoped>
.type-card {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 168px;
  padding: 16px 18px;
  margin-bottom: 12px;
  border: 1px solid #e7ecf3;
  border-radius: var(--radius, 12px);
  background: #fff;
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease, background 0.18s ease;
  overflow: hidden;
}

.type-card::before {
  content: '';
  position: absolute;
  left: 0;
  top: 0;
  bottom: 0;
  width: 3px;
  background: var(--brand-500, #2f7ae5);
  opacity: 0;
  transition: opacity 0.18s ease;
}

.type-card:hover {
  border-color: #c9dbf7;
  box-shadow: var(--shadow-md, 0 8px 22px rgba(24, 46, 84, 0.1));
  transform: translateY(-3px);
}

.type-card:hover::before {
  opacity: 0.45;
}

.type-card.active {
  border-color: var(--brand-500, #2f7ae5);
  background: linear-gradient(180deg, #f3f8ff 0%, #ffffff 62%);
  box-shadow: 0 8px 22px rgba(47, 122, 229, 0.16);
  transform: translateY(-3px);
}

.type-card.active::before {
  opacity: 1;
}

.type-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.type-badge {
  flex: none;
  padding: 0 8px;
  height: 20px;
  line-height: 20px;
  font-size: 12px;
  border-radius: 10px;
  color: #fff;
  background: linear-gradient(135deg, #2f7ae5, #4f95f2);
}

.type-unit {
  margin-left: 2px;
  font-size: 12px;
  font-weight: 500;
  color: #98a4b5;
}

.type-price {
  color: #e35b5b;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.3px;
  margin: 8px 0 10px;
}

.type-items {
  font-size: 12.5px;
  color: #6b7c8f;
  line-height: 1.7;
  min-height: 44px;
}

.type-crowd {
  font-size: 12px;
  color: #a0a4ab;
  margin-top: 6px;
}
</style>
