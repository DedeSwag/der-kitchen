<template>
  <view class="listing-page">
    <view class="tools">
      <view class="search-line">
        <input v-model="keyword" placeholder="搜菜名、地名或食材" :maxlength="50" confirm-type="search"
          :disabled="saving" @confirm="loadData()" />
        <text class="reset" @tap="reset">重置</text>
      </view>
      <view class="choices">
        <picker :range="menuOptions" :value="categoryIndex" @change="chooseMenu">
          <view class="choice">{{ menuOptions[categoryIndex] }} <image src="/static/icons/down.svg" /></view>
        </picker>
        <picker :range="cuisineOptions" :value="cuisineIndex" @change="chooseCuisine">
          <view class="choice">{{ cuisineOptions[cuisineIndex] }} <image src="/static/icons/down.svg" /></view>
        </picker>
      </view>
      <view class="quick-actions">
        <text>共 {{ matching.length }} 道</text>
        <view class="quick-btn on" @tap="handleBatchListing(true)">{{ filtered ? '筛选结果上架' : '全部上架' }}</view>
        <view class="quick-btn off" @tap="handleBatchListing(false)">{{ filtered ? '筛选结果下架' : '全部下架' }}</view>
      </view>
    </view>

    <view v-for="group in groupedDishes" :key="group.id" class="category-group">
      <view class="group-title">
        <text>{{ group.name }}</text>
        <text class="group-count">{{ group.count }} 道</text>
      </view>
      <view v-for="dish in group.dishes" :key="dish.id" class="dish-row">
        <view class="dish-img">
          <DishPhoto :src="dish.thumbnailUrl" :fallback="dish.imageUrl" :label="dish.name" lazy />
        </view>
        <view class="dish-name">
          <view class="ellipsis">{{ dish.name }}</view>
          <text class="small">{{ dish.cuisineName || '未设菜系' }}{{ isHidden(dish) ? ' · 分类或菜系已隐藏' : '' }}</text>
        </view>
        <switch :checked="dish.isListed" :disabled="saving" color="#277052" @change="handleToggle(dish)" />
      </view>
    </view>
    <view v-if="loading" class="empty-state">正在加载…</view>
    <view v-else-if="loadError" class="empty-state" @tap="loadData(true)">加载失败，点击重试</view>
    <view v-else-if="!matching.length" class="empty-state">暂无符合条件的菜品</view>
    <view v-else-if="matching.length > limit" class="more" @tap="more">继续加载</view>
  </view>
</template>

<script setup lang="ts">
import DishPhoto from '@/components/DishPhoto.vue'
import { computed, ref, watch } from 'vue'
import { onReachBottom, onShow, onUnload } from '@dcloudio/uni-app'
import { getAdminDishes, updateDishListing, batchDishListing } from '@/api/dish'
import { useAppStore } from '@/stores/app'
import { getAdminCategories } from '@/api/category'
import type { Dish, Category } from '@/types'

const appStore = useAppStore()
const allDishes = ref<Dish[]>([])
const categories = ref<Category[]>([])
const cuisines = ref<Category[]>([])
const loading = ref(false)
const saving = ref(false)
const loadError = ref(false)
const keyword = ref('')
const categoryIndex = ref(0)
const cuisineIndex = ref(0)
const limit = ref(32)
const menuOptions = computed(() => ['全部分类', ...categories.value.map(c => c.name)])
const cuisineOptions = computed(() => ['全部菜系', ...cuisines.value.map(c => c.name)])
const filtered = computed(() => !!(keyword.value.trim() || cuisineIndex.value || categoryIndex.value))
const hidden = computed(() => new Set([...categories.value, ...cuisines.value].filter(c => c.status === 'hidden').map(c => c.id)))
function isHidden(dish: Dish) {
  return hidden.value.has(dish.categoryId) || (!!dish.cuisineId && hidden.value.has(dish.cuisineId))
}

type Selection = { detail: { value: number | string } }
function chooseMenu(e: Selection) { categoryIndex.value = Number(e.detail.value) }
function chooseCuisine(e: Selection) { cuisineIndex.value = Number(e.detail.value) }
function reset() {
  keyword.value = ''
  categoryIndex.value = 0
  cuisineIndex.value = 0
}

const matching = computed(() => {
  const menu = categories.value[categoryIndex.value - 1]
  const cuisine = cuisines.value[cuisineIndex.value - 1]
  return allDishes.value.filter(d => (!menu || d.categoryId === menu.id)
    && (!cuisine || d.cuisineId === cuisine.id))
})

const groupedDishes = computed(() => {
  let remaining = limit.value
  const groups = categories.value.map(c => ({ id: c.id, name: c.name }))
  const byGroup = new Map<number, Dish[]>()
  const ids = new Set(groups.map(c => c.id))
  for (const dish of matching.value) {
    const id = ids.has(dish.categoryId) ? dish.categoryId : 0
    if (!byGroup.has(id)) byGroup.set(id, [])
    byGroup.get(id)!.push(dish)
  }
  groups.push({ id: 0, name: '未分类' })
  return groups.map(c => {
    const rows = byGroup.get(c.id) || []
    const dishes = rows.slice(0, remaining)
    remaining -= dishes.length
    return { ...c, count: rows.length, dishes }
  }).filter(c => c.dishes.length)
})

watch([keyword, categoryIndex, cuisineIndex], () => {
  limit.value = 32
  uni.pageScrollTo({ scrollTop: 0, duration: 0 })
})

function more() {
  if (limit.value < matching.value.length) limit.value += 32
}

let revision = 0
let searchTimer: ReturnType<typeof setTimeout> | undefined
function cancelPending() {
  clearTimeout(searchTimer)
  revision++
}

// 复用服务端的食材、地域和别称搜索。输入变化后立即撤下旧结果，防止误操作上一批菜。
watch(() => keyword.value.trim(), (term) => {
  cancelPending()
  allDishes.value = []
  loadError.value = false
  loading.value = true
  if (term) searchTimer = setTimeout(() => loadData(), 250)
  else loadData()
})

// 批量操作覆盖筛选结果的所有页。图片和列表分段渲染，避免长列表卡顿。
async function loadData(refreshGroups = false) {
  cancelPending()
  const current = revision
  const params = { pageSize: 100, ...(keyword.value.trim() && { keyword: keyword.value.trim() }) }
  loading.value = true
  loadError.value = false
  try {
    const [menu, styles, first] = await Promise.all([
      refreshGroups || !categories.value.length ? getAdminCategories() : categories.value,
      refreshGroups || !cuisines.value.length ? getAdminCategories('cuisine') : cuisines.value,
      getAdminDishes({ ...params, pageNum: 1 }),
    ])
    if (current !== revision) return
    const otherPages = await Promise.all(Array.from({ length: Math.max(0, Math.ceil(first.total / params.pageSize) - 1) },
      (_, i) => getAdminDishes({ ...params, pageNum: i + 2 })))
    if (current !== revision) return
    const categoryId = categories.value[categoryIndex.value - 1]?.id
    const cuisineId = cuisines.value[cuisineIndex.value - 1]?.id
    categories.value = menu
    cuisines.value = styles
    categoryIndex.value = menu.findIndex(c => c.id === categoryId) + 1
    cuisineIndex.value = styles.findIndex(c => c.id === cuisineId) + 1
    const rows = [first, ...otherPages].flatMap(page => page.records)
    allDishes.value = [...new Map(rows.map(row => [row.id, row])).values()]
  } catch {
    if (current !== revision) return
    loadError.value = true
    allDishes.value = []
  } finally { if (current === revision) loading.value = false }
}

async function handleToggle(dish: Dish) {
  if (saving.value) return
  saving.value = true
  const newValue = !dish.isListed
  dish.isListed = newValue
  try {
    await updateDishListing(dish.id, newValue)
    appStore.menuVersion++
    uni.showToast({ title: newValue ? '已上架' : '已下架', icon: 'none', duration: 800 })
  } catch {
    dish.isListed = !newValue
  } finally { saving.value = false }
}

async function handleBatchListing(isListed: boolean) {
  if (saving.value || loading.value || !matching.value.length) return
  const changes = matching.value.filter(d => d.isListed !== isListed)
  const action = isListed ? '上架' : '下架'
  if (!changes.length) return uni.showToast({ title: '已全部' + action, icon: 'none' })
  const scope = filtered.value ? '筛选结果' : '全部菜品'
  const { confirm } = await uni.showModal({
    title: '批量' + action,
    content: '确定' + action + scope + '中的 ' + changes.length + ' 道菜吗？包括尚未滚动到的菜品。',
    confirmText: '确定' + action,
  })
  if (!confirm) return
  saving.value = true
  try {
    await batchDishListing(changes.map(d => d.id), isListed)
    appStore.menuVersion++
    changes.forEach(d => { d.isListed = isListed })
    uni.showToast({ title: '已' + action + changes.length + '道菜', icon: 'success' })
  } catch { /* 请求层已提示 */ }
  finally { saving.value = false }
}

onShow(() => loadData(true))
onUnload(cancelPending)
onReachBottom(more)
</script>

<style lang="scss" scoped>
.listing-page {
  min-height: 100vh;
  background: var(--bg-page);
  padding-bottom: var(--spacing-xl);
}

.tools { position: sticky; top: var(--window-top, 0px); z-index: 3; background: var(--bg-page); padding: 20rpx 28rpx; }
.quick-actions, .search-line, .choices, .choice { display: flex; align-items: center; gap: 16rpx; }
.search-line, .choice { background: white; border-radius: 20rpx; padding: 0 24rpx; line-height: 76rpx; }
.search-line input { flex: 1; min-width: 0; font-size: var(--font-sm); }
.reset { color: var(--color-primary); font-size: var(--font-sm); }
.choices { margin: 14rpx 0; }
.choices picker { flex: 1; }
.choice { justify-content: space-between; font-size: var(--font-sm); }
.choice image { width: 30rpx; height: 30rpx; }
.quick-actions text, .small, .more { font-size: var(--font-xs); color: var(--text-secondary); }
.more { text-align: center; line-height: 88rpx; }
.quick-btn {
  flex: 1;
  height: 76rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: var(--font-sm);
  font-weight: bold;
  &.on { background: var(--color-primary-light); color: var(--color-primary); }
  &.off { background: white; color: var(--text-regular); border: 1rpx solid var(--border-color); }
  &:active { opacity: 0.8; }
}

.category-group {
  margin: 0 var(--spacing-lg) var(--spacing-md);
  background: var(--bg-card);
  border-radius: var(--radius-lg);
  overflow: hidden;
}

.group-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: var(--spacing-md) var(--spacing-lg);
  background: #fff;
  font-size: var(--font-md);
  font-weight: bold;
  border-bottom: 1rpx solid var(--border-color);
}
.group-count { font-size: var(--font-xs); color: var(--text-secondary); font-weight: normal; }

.dish-row {
  display: flex;
  align-items: center;
  padding: var(--spacing-sm) var(--spacing-lg);
  border-bottom: 1rpx solid var(--border-color);
  &:last-child { border-bottom: none; }
}

.dish-img {
  position: relative;
  overflow: hidden;
  width: 64rpx;
  height: 64rpx;
  border-radius: var(--radius-sm);
  margin-right: var(--spacing-sm);
  flex-shrink: 0;
}

.dish-name {
  min-width: 0;
  flex: 1;
  font-size: var(--font-md);
}

.empty-state {
  text-align: center;
  padding-top: 200rpx;
  color: var(--text-secondary);
}
</style>
