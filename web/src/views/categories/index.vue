<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Rank, Plus, ArrowRight } from '@element-plus/icons-vue'
import draggable from 'vuedraggable'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getCategories, createCategory, updateCategory, deleteCategory, batchSortCategories } from '@/api/category'
import type { Category, CategoryKind } from '@/types'

const route = useRoute()
const router = useRouter()
const kind = ref<CategoryKind>(route.query.kind === 'cuisine' ? 'cuisine' : 'menu')
const title = computed(() => kind.value === 'cuisine' ? '菜系' : '分类')
const categories = ref<Category[]>([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editingId = ref<number>()
const formName = ref('')
const description = ref('')

async function fetchCategories() {
  loading.value = true
  try {
    categories.value = await getCategories(kind.value)
  } finally { loading.value = false }
}

function changeKind() {
  categories.value = []
  router.replace({ query: kind.value === 'cuisine' ? { kind: kind.value } : {} })
  fetchCategories()
}

function openEditor(cat?: Category) {
  editingId.value = cat?.id
  formName.value = cat?.name ?? ''
  description.value = cat?.description ?? ''
  dialogVisible.value = true
}

async function handleSubmit() {
  if (saving.value) return
  const name = formName.value.trim()
  if (!name) return ElMessage.warning('请输入' + title.value + '名称')
  if (categories.value.some(c => c.id !== editingId.value && c.name === name)) {
    return ElMessage.warning('已有同名' + title.value)
  }
  const data = { name, description: description.value.trim() }
  saving.value = true
  try {
    if (editingId.value) {
      await updateCategory(editingId.value, data)
    } else {
      const sortOrder = Math.max(0, ...categories.value.map(c => c.sortOrder)) + 1
      await createCategory({ ...data, kind: kind.value, sortOrder })
    }
    dialogVisible.value = false
    ElMessage.success('已保存')
    await fetchCategories()
  } finally { saving.value = false }
}

function showDishes(cat: Category) {
  router.push({ path: '/dishes', query: { [cat.kind === 'cuisine' ? 'cuisineId' : 'categoryId']: cat.id } })
}

async function handleDelete(cat: Category) {
  const confirmed = await ElMessageBox.confirm('确定删除「' + cat.name + '」吗？仍有关联菜品时无法删除。', '删除' + title.value,
    { type: 'warning', confirmButtonText: '删除' }).catch(() => false)
  if (!confirmed) return
  await deleteCategory(cat.id)
  ElMessage.success('已删除')
  await fetchCategories()
}

async function handleToggleStatus(cat: Category) {
  const status = cat.status === 'active' ? 'hidden' : 'active'
  if (status === 'hidden') {
    const confirmed = await ElMessageBox.confirm('隐藏「' + cat.name + '」后，家人将无法在菜单中看到或点选关联菜品。菜谱仍保留在后台。',
      '隐藏' + title.value, { type: 'warning', confirmButtonText: '确认隐藏' }).catch(() => false)
    if (!confirmed) return
  }
  saving.value = true
  try {
    await updateCategory(cat.id, { status })
    cat.status = status
    ElMessage.success(status === 'active' ? '已显示' : '已隐藏')
  } finally { saving.value = false }
}

async function onDragEnd({ oldIndex, newIndex }: { oldIndex: number; newIndex: number }) {
  if (oldIndex === newIndex) return
  saving.value = true
  try {
    await batchSortCategories(categories.value.map((c, i) => ({ id: c.id, sortOrder: i + 1 })))
    categories.value.forEach((c, i) => { c.sortOrder = i + 1 })
    ElMessage.success('排序已更新')
  } catch {
    await fetchCategories()
  } finally { saving.value = false }
}

onMounted(fetchCategories)
</script>

<template>
  <div class="categories-page panel">
    <div class="page-header">
      <el-radio-group v-model="kind" :disabled="loading || saving" @change="changeKind" aria-label="分类维度">
        <el-radio-button value="menu">菜单分类</el-radio-button>
        <el-radio-button value="cuisine">菜系</el-radio-button>
      </el-radio-group>
      <el-button type="primary" :icon="Plus" :disabled="loading || saving" @click="openEditor()">新增{{ title }}</el-button>
    </div>
    <p class="subtle guide">
      {{ kind === 'menu' ? '按上桌方式归类，如家常菜、汤羹、主食。' : '按地方风味归类，如客家菜、闽菜。更细的地名可以写在菜品的地方风味里。' }}
      拖动左侧手柄调整顺序，点击菜品数查看关联菜品。
    </p>
    <div v-loading="loading">
      <draggable v-model="categories" item-key="id" handle=".drag-handle" ghost-class="ghost-card"
        :animation="200" :disabled="saving" @end="onDragEnd">
        <template #item="{ element, index }">
          <div class="category-card" :class="{ hidden: element.status !== 'active' }">
            <div class="drag-handle" title="拖动排序"><el-icon :size="18"><Rank /></el-icon></div>
            <span class="card-index">{{ String(index + 1).padStart(2, '0') }}</span>
            <div class="content">
              <div class="card-name">{{ element.name }} <el-tag v-if="element.status !== 'active'" type="info" size="small">已隐藏</el-tag></div>
              <p class="subtle">{{ element.description || '暂无说明' }}</p>
            </div>
            <el-button link type="primary" @click="showDishes(element)">
              {{ element.dishCount == null ? '查看菜品' : element.dishCount + ' 道菜' }}<el-icon><ArrowRight /></el-icon>
            </el-button>
            <div class="card-actions">
              <el-button text type="primary" :disabled="saving" @click="openEditor(element)">编辑</el-button>
              <el-button text :disabled="saving" @click="handleToggleStatus(element)">
                {{ element.status === 'active' ? '隐藏' : '显示' }}
              </el-button>
              <el-button text type="danger" :disabled="saving" @click="handleDelete(element)">删除</el-button>
            </div>
          </div>
        </template>
      </draggable>
      <el-empty v-if="!loading && !categories.length" :description="'还没有' + title" />
    </div>

    <el-dialog v-model="dialogVisible" :title="(editingId ? '编辑' : '新增') + title" width="480px">
      <el-form label-position="top" @submit.prevent="handleSubmit">
        <el-form-item :label="title + '名称'" required>
          <el-input v-model="formName" :placeholder="'请输入' + title + '名称'" maxlength="20" show-word-limit />
        </el-form-item>
        <el-form-item :label="title + '说明'">
          <el-input v-model="description" type="textarea" :rows="4" maxlength="200" show-word-limit
            :placeholder="kind === 'menu' ? '介绍分类收录的菜品，会在菜单中显示' : '介绍典型食材、调味或代表地区，会在菜单中显示'" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.page-header, .category-card, .card-actions { display: flex; align-items: center; }
.page-header { justify-content: space-between; gap: 10px; flex-wrap: wrap; }
.guide { margin: 14px 0 22px; }
.category-card {
  gap: 14px; border-top: 1px solid var(--border-color); padding: 16px 6px;
  &:hover { background: var(--el-table-row-hover-bg-color, #fdfaf7); }
  &.hidden .content { color: var(--text-secondary); }
}
.content { flex: 1; min-width: 0; overflow-wrap: anywhere; }
.card-name { font-size: 15px; font-weight: 600; margin-bottom: 4px; }
.card-index { font-size: 13px; color: var(--text-secondary); }
.drag-handle {
  cursor: grab; display: flex; align-items: center; padding: 4px; color: var(--text-secondary);
  &:hover { color: var(--color-primary); }
  &:active { cursor: grabbing; }
}
.card-actions { gap: 2px; margin-left: 12px; }
.card-actions .el-button { margin: 0; padding: 7px 9px; }
.ghost-card { opacity: .5; background: var(--color-primary-light); }
@media (max-width: 940px) {
  .category-card { flex-wrap: wrap; gap: 8px; padding: 14px 0; }
  .content { flex-basis: calc(100% - 68px); }
  .card-actions { margin-left: auto; }
}
</style>
