<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { createReusableTemplate, useMediaQuery } from '@vueuse/core'
import { ArrowDown, Plus, Search } from '@element-plus/icons-vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { batchListing, deleteDish, getDishes, updateDishListing, updateDishStatus } from '@/api/dish'
import RecipeDrawer from '@/components/RecipeDrawer.vue'
import { getCategories } from '@/api/category'
import type { Category, Dish } from '@/types'

const compact = useMediaQuery('(max-width: 1090px)')
const [DefineIntro, DishIntro] = createReusableTemplate<{ row: Dish }>()
const [DefineState, DishState] = createReusableTemplate<{ row: Dish }>()
const router = useRouter()
const route = useRoute()
const statuses = [
  { label: '正常', value: 'normal', type: 'success' },
  { label: '缺货', value: 'out_of_stock', type: 'warning' },
  { label: '暂不做', value: 'unavailable', type: 'info' },
] as const
const times = [15, 30, 45, 60, 90]
function numberParam(key: string) {
  const n = Number(route.query[key])
  return Number.isSafeInteger(n) && n > 0 ? n : undefined
}
type Filters = Pick<Parameters<typeof getDishes>[0], 'keyword' | 'cuisineId' | 'categoryId' | 'maxCookingTime' | 'status' | 'isListed'>
const filters = ref<Filters>({
  keyword: String(route.query.keyword || '').slice(0, 50), categoryId: numberParam('categoryId'),
  cuisineId: numberParam('cuisineId'), maxCookingTime: times.find(n => n === numberParam('maxCookingTime')),
  status: statuses.find(s => s.value === route.query.status)?.value,
  isListed: ['true', 'false'].includes(String(route.query.isListed)) ? route.query.isListed === 'true' : undefined,
})
const pageNum = ref(numberParam('pageNum') || 1)
const pageSize = ref([10, 20, 50].find(n => n === numberParam('pageSize')) || 20)
const total = ref(0)
const dishes = ref<Dish[]>([])
const categories = ref<Category[]>([])
const cuisines = ref<Category[]>([])
const selected = ref<Dish[]>([])
const hasFilter = computed(() => Object.values(filters.value).some(value => value != null && value !== ''))
const loading = ref(false)
const saving = ref(false)
const previewId = ref<number>()
const groups = computed(() => new Map([...categories.value, ...cuisines.value].map(c => [c.id, c])))
const statusOf = (row: Dish) => statuses.find(s => s.value === row.status)
const hidden = (row: Dish) => [row.categoryId, row.cuisineId].some(id => id && groups.value.get(id)?.status === 'hidden')
let requestId = 0

watch(compact, () => { selected.value = [] })
function selectMobile(row: Dish, checked: boolean) {
  selected.value = checked ? [...selected.value, row] : selected.value.filter(d => d.id !== row.id)
}

async function fetchDishes() {
  const id = ++requestId
  const params = { ...filters.value, keyword: filters.value.keyword?.trim() || undefined, pageNum: pageNum.value, pageSize: pageSize.value }
  const query = Object.fromEntries(Object.entries(params).filter(([, val]) => val != null && val !== '').map(([k, v]) => [k, String(v)]))
  router.replace({ query })
  loading.value = true
  try {
    const res = await getDishes(params)
    if (id !== requestId) return
    const last = Math.max(1, Math.ceil(res.total / pageSize.value))
    if (pageNum.value > last) {
      pageNum.value = last
      await fetchDishes()
      return
    }
    selected.value = []
    dishes.value = res.records
    total.value = res.total
  } finally { if (id === requestId) loading.value = false }
}

function search() {
  pageNum.value = 1
  fetchDishes()
}

function changePage() {
  window.scrollTo({ top: 0 })
  fetchDishes()
}

function reset() {
  filters.value = {}
  search()
}

function edit(row?: Dish) {
  router.push({ path: '/dishes/' + (row?.id ?? 'create'), query: route.query })
}

async function handleListingChange(row: Dish) {
  saving.value = true
  try {
    await updateDishListing(row.id, !row.isListed)
    row.isListed = !row.isListed
    ElMessage.success(row.isListed ? '已上架' : '已下架')
    if (filters.value.isListed != null) await fetchDishes()
  } finally { saving.value = false }
}

async function handleBatch(isListed: boolean) {
  const ids = selected.value.filter(d => d.isListed !== isListed).map(d => d.id)
  const action = isListed ? '上架' : '下架'
  if (!ids.length) return ElMessage.info('所选菜品已全部' + action)
  if (!await ElMessageBox.confirm('确认' + action + '选中的 ' + ids.length + ' 道菜吗？',
    '批量' + action, { confirmButtonText: action }).catch(() => false)) return
  saving.value = true
  try {
    await batchListing(ids, isListed)
    ElMessage.success('已' + action + ' ' + ids.length + ' 道菜')
    await fetchDishes()
  } finally { saving.value = false }
}

async function handleStatusChange(row: Dish, status: string) {
  if (row.status === status) return
  await updateDishStatus(row.id, status)
  row.status = status
  ElMessage.success('状态已更新')
  if (filters.value.status) await fetchDishes()
}

async function handleDelete(row: Dish) {
  if (!await ElMessageBox.confirm('确定删除「' + row.name + '」及其食谱吗？', '删除菜品',
    { type: 'warning', confirmButtonText: '删除' }).catch(() => false)) return
  await deleteDish(row.id)
  ElMessage.success('已删除')
  await fetchDishes()
}

onMounted(async () => {
  const [menu, regions] = await Promise.all([getCategories(), getCategories('cuisine'), fetchDishes()])
  categories.value = menu
  cuisines.value = regions
})
</script>

<template>
  <div class="dishes-page panel">
    <div class="list-heading">
      <div>
        <h2>{{ hasFilter ? '筛选结果' : '全部菜谱' }} <span>{{ total }} 道</span></h2>
        <p class="subtle">点击菜名查看用料和做法</p>
      </div>
      <el-button type="primary" :icon="Plus" @click="edit()">新增菜品</el-button>
    </div>
    <div class="filter-bar">
      <el-input v-model="filters.keyword" class="search" clearable placeholder="菜名、食材、地名，可用空格"
        maxlength="50" :prefix-icon="Search" @keyup.enter="search" @clear="search" />
      <el-select v-model="filters.cuisineId" placeholder="全部菜系" clearable filterable @change="search">
        <el-option v-for="c in cuisines" :key="c.id" :label="c.name" :value="c.id" />
      </el-select>
      <el-select v-model="filters.categoryId" placeholder="菜单分类" clearable @change="search">
        <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
      </el-select>
      <el-select v-model="filters.maxCookingTime" placeholder="不限用时" clearable @change="search">
        <el-option v-for="n in times" :key="n" :label="n + ' 分钟内'" :value="n" />
      </el-select>
      <el-select v-model="filters.status" placeholder="状态" clearable @change="search">
        <el-option v-for="s in statuses" :key="s.value" :label="s.label" :value="s.value" />
      </el-select>
      <el-select v-model="filters.isListed" placeholder="上架情况" clearable @change="search">
        <el-option label="已上架" :value="true" />
        <el-option label="已下架" :value="false" />
      </el-select>
      <el-button type="primary" @click="search">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>
    <div v-if="selected.length" class="bulk">
      <span>本页已选 {{ selected.length }} 道菜</span>
      <el-button link type="primary" :disabled="saving" @click="handleBatch(true)">批量上架</el-button>
      <el-button link type="primary" :disabled="saving" @click="handleBatch(false)">批量下架</el-button>
    </div>

    <DefineIntro v-slot="{ row }">
      <button class="recipe" @click="previewId = row.id">
        <el-image v-if="row.thumbnailUrl || row.imageUrl" :src="row.thumbnailUrl || row.imageUrl" fit="cover" />
        <span class="intro">
          <strong>{{ row.name }}</strong>
          <span v-if="row.description" class="subtle">{{ row.description }}</span>
        </span>
      </button>
    </DefineIntro>
    <DefineState v-slot="{ row }">
      <el-dropdown trigger="click" @command="(cmd: string) => handleStatusChange(row, cmd)">
        <el-tag :type="statusOf(row)?.type" class="clickable">
          {{ statusOf(row)?.label || row.status }} <el-icon><ArrowDown /></el-icon>
        </el-tag>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item v-for="s in statuses" :key="s.value" :command="s.value">{{ s.label }}</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </DefineState>

    <div v-if="compact" v-loading="loading" class="compact-list">
      <el-empty v-if="!loading && !dishes.length" description="没有符合条件的菜品" />
      <article v-for="row in dishes" :key="row.id" class="dish-tile">
        <div class="mobile-header">
          <DishIntro :row="row" />
          <el-checkbox :aria-label="'选择' + row.name" :model-value="selected.some(d => d.id === row.id)"
            @change="selectMobile(row, !!$event)" />
        </div>
        <div class="facts">
          <span>{{ row.cuisineName || '未设菜系' }} · {{ row.categoryName }}</span>
          <span v-if="row.region">{{ row.region }}</span>
          <span v-if="row.cookingTime">{{ row.cookingTime }} 分钟</span>
          <span v-if="row.servings">{{ row.servings }} 人份</span>
          <span v-if="hidden(row)" class="hidden">分类或菜系已隐藏</span>
        </div>
        <div class="mobile-tools">
          <DishState :row="row" />
          <el-switch :model-value="row.isListed" :disabled="saving" :aria-label="row.name + '上架'"
            inline-prompt active-text="上架" inactive-text="下架" @change="handleListingChange(row)" />
          <el-button link type="primary" @click="edit(row)">编辑</el-button>
          <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
        </div>
      </article>
    </div>
    <el-table v-else :data="dishes" v-loading="loading" empty-text="没有符合条件的菜品" @selection-change="(rows: Dish[]) => selected = rows">
      <el-table-column type="selection" width="42" />
      <el-table-column label="菜品" min-width="228">
        <template #default="{ row }">
          <DishIntro :row="row" />
        </template>
      </el-table-column>
      <el-table-column label="菜系 / 分类" min-width="148">
        <template #default="{ row }">
          <div>{{ row.cuisineName || '未设菜系' }} · {{ row.categoryName }}</div>
          <span v-if="hidden(row)" class="hidden">分类或菜系已隐藏</span>
          <span v-else class="subtle">{{ row.region }}</span>
        </template>
      </el-table-column>
      <el-table-column label="用时 / 份量" width="106">
        <template #default="{ row }">
          <div>{{ row.cookingTime ? row.cookingTime + ' 分钟' : '—' }}</div>
          <span v-if="row.servings" class="subtle">{{ row.servings }} 人份</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="105">
        <template #default="{ row }">
          <DishState :row="row" />
        </template>
      </el-table-column>
      <el-table-column label="上架" width="72">
        <template #default="{ row }">
          <el-switch :model-value="row.isListed" :disabled="saving" :aria-label="row.name + '上架'" @change="handleListingChange(row)" />
        </template>
      </el-table-column>
      <el-table-column label="操作" width="118" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="edit(row)">编辑</el-button>
          <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>
    <div class="pagination">
      <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
        :page-sizes="[10, 20, 50]" :layout="compact ? 'prev,pager,next' : 'total,sizes,prev,pager,next'" :pager-count="compact ? 5 : 7" @change="changePage" />
    </div>

    <RecipeDrawer v-model="previewId" editable @edit="edit" />
  </div>
</template>

<style scoped lang="scss">
.list-heading, .bulk, .recipe { display: flex; align-items: center; }
.list-heading { justify-content: space-between; margin-bottom: 20px; }
h2 { font-size: 20px; line-height: 1.5; color: var(--text-primary); }
h2 span { margin-left: 6px; font-size: 14px; font-weight: 500; color: var(--color-primary); }
.filter-bar .search { min-width: 218px; flex: 2 1 244px; }
.filter-bar .el-select { width: 126px; flex: 1 1 118px; }
.bulk { background: var(--color-primary-light); margin-bottom: 12px; padding: 10px 16px; border-radius: 9px; }
.bulk span { margin-right: 16px; }
.recipe { gap: 14px; text-align: left; width: 100%; }
.recipe:hover strong { color: var(--color-primary); }
.recipe .el-image { width: 62px; height: 62px; flex: none; border-radius: 10px; background: var(--bg-page); }
.intro { min-width: 0; overflow-wrap: anywhere; }
.intro strong { font-weight: 600; font-size: 15px; }
.intro .subtle { display: -webkit-box; overflow: hidden; -webkit-line-clamp: 2; -webkit-box-orient: vertical; line-height: 1.45; margin-top: 4px; }
.clickable { cursor: pointer; }
.hidden { font-size: 12px; color: var(--color-warning); }
@media (max-width: 760px) {
  .filter-bar .search { flex-basis: 100%; }
  .recipe { gap: 8px; }
  .recipe .el-image { width: 52px; height: 52px; }
}
.compact-list { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(100%, 300px), 1fr)); gap: 12px; }
.dish-tile { min-width: 0; display: flex; flex-direction: column; border-radius: 14px; border: 1px solid var(--border-color); padding: 14px; }
.mobile-header, .mobile-tools, .facts { display: flex; align-items: center; }
.mobile-header { gap: 10px; }
.mobile-header .recipe { flex: 1; min-width: 0; line-height: 1.5; }
.mobile-header .el-checkbox { align-self: flex-start; }
.facts { font-size: 12px; color: var(--text-secondary); gap: 6px 10px; flex-wrap: wrap; margin: 12px 0; }
.mobile-tools { margin-top: auto; gap: 8px; flex-wrap: wrap; }
.mobile-tools .el-switch { margin-right: auto; }
.mobile-tools .el-button { margin: 0; }
@media (max-width: 525px) {
  .dish-tile { padding: 12px; }
  .list-heading { flex-wrap: wrap; gap: 8px; }
  .list-heading h2 { font-size: 17px; }
  .list-heading p { font-size: 12px; }
  .list-heading .el-button { padding: 0 10px; }
  .bulk { flex-wrap: wrap; padding: 9px; gap: 6px; }
  .bulk .el-button { margin: 0; font-size: 13px; }
  .bulk span { font-size: 12px; margin-right: 2px; }
  .mobile-tools .el-button { font-size: 13px; }
  .intro .subtle { font-size: 12px; }
  .pagination { justify-content: center; }
  .pagination :deep(.el-pager li) { min-width: 23px; padding: 0 3px; }
}
</style>
