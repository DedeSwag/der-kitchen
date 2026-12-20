<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useClipboard } from '@vueuse/core'
import { ElMessage } from 'element-plus'
import { getDishDetail } from '@/api/dish'
import type { Dish } from '@/types'

const dishId = defineModel<number>()
defineProps<{ editable?: boolean }>()
defineEmits<{ edit: [dish: Dish] }>()
const detail = ref<Dish>()
const checked = ref<number[]>([])
const lines = (s?: string) => s?.split(/\r?\n/).map(line => line.trim()).filter(Boolean) ?? []
const ingredients = computed(() => lines(detail.value?.ingredients))
const steps = computed(() => lines(detail.value?.steps))
const { copy } = useClipboard({ legacy: true })

watch(dishId, async (id, _, onCleanup) => {
  if (!id) return
  let current = true
  onCleanup(() => { current = false })
  detail.value = undefined
  checked.value = []
  try {
    const data = await getDishDetail(id)
    if (current) detail.value = data
  } catch {
    if (current) dishId.value = undefined
  }
}, { immediate: true })

async function copyIngredients() {
  const recipe = detail.value
  if (!recipe) return
  const label = recipe.name + (recipe.servings ? '（' + recipe.servings + '人份）' : '')
  try {
    await copy([label, ...ingredients.value].join('\n'))
    ElMessage.success('已复制用料清单')
  } catch {
    ElMessage.warning('浏览器未允许复制，请选中用料后手动复制')
  }
}
</script>

<template>
  <el-drawer :model-value="!!dishId" :title="editable ? '菜谱预览' : '当前食谱'" size="min(480px, 100vw)"
    destroy-on-close @close="dishId = undefined">
    <div v-if="detail" class="detail">
      <div class="food-header">
        <el-image v-if="detail.imageUrl" :src="detail.imageUrl" :alt="detail.name" fit="cover" :preview-src-list="[detail.imageUrl]" />
        <div>
          <p class="subtle">{{ [detail.categoryName, detail.cuisineName].filter(Boolean).join(' · ') }}</p>
          <h2>{{ detail.name }}</h2>
          <p v-if="detail.region">{{ detail.region }}</p>
          <div class="labels">
            <el-tag v-if="detail.cookingTime">{{ detail.cookingTime }} 分钟</el-tag>
            <el-tag v-if="detail.servings" type="success">{{ detail.servings }} 人份</el-tag>
          </div>
        </div>
      </div>
      <span v-if="detail.imageGenerated" class="subtle">AI 生成示意图</span>
      <p v-if="detail.description" class="description">{{ detail.description }}</p>
      <div class="section-title">
        <h3>用料 <span v-if="ingredients.length" class="subtle">已备 {{ checked.length }}/{{ ingredients.length }}</span></h3>
        <el-button v-if="ingredients.length" link type="primary" @click="copyIngredients">复制清单</el-button>
      </div>
      <ul v-if="ingredients.length">
        <li v-for="(line, index) in ingredients" :key="index">
          <label><input v-model="checked" type="checkbox" :value="index" /><span>{{ line }}</span></label>
        </li>
      </ul>
      <span v-else class="subtle">尚未填写用料</span>
      <h3 class="section-title">做法</h3>
      <ol v-if="steps.length">
        <li v-for="(line, index) in steps" :key="index"><b>{{ index + 1 }}</b><span>{{ line }}</span></li>
      </ol>
      <span v-else class="subtle">尚未填写做法</span>
    </div>
    <el-skeleton v-else :rows="8" animated />
    <template #footer>
      <el-button @click="dishId = undefined">关闭</el-button>
      <el-button v-if="editable && detail" type="primary" @click="$emit('edit', detail)">编辑菜谱</el-button>
    </template>
  </el-drawer>
</template>

<style scoped lang="scss">
.detail { line-height: 1.8; overflow-wrap: anywhere; }
.food-header, .labels, .section-title, label { display: flex; align-items: center; }
.food-header { gap: 20px; margin-bottom: 6px; }
.food-header .el-image { width: 40%; flex: none; aspect-ratio: 1; border-radius: 16px; }
.food-header h2 { font-size: 20px; line-height: 1.5; color: var(--text-primary); margin: 6px 0; }
.labels { gap: 6px; margin-top: 10px; flex-wrap: wrap; }
.description { font-size: 15px; padding-top: 16px; white-space: pre-line; }
.section-title { margin: 24px 0 12px; justify-content: space-between; }
h3 { font-size: 16px; }
h3 .subtle { font-weight: normal; margin-left: 4px; }
ul { padding: 4px 16px; border-radius: 12px; background: var(--bg-page); }
label { padding: 9px 0; gap: 10px; cursor: pointer; }
input { width: 17px; height: 17px; flex: none; cursor: pointer; accent-color: var(--color-success); }
input:checked + span { color: var(--text-secondary); }
ul li + li { border-top: 1px dashed var(--border-color); }
ol li { display: flex; align-items: baseline; gap: 12px; margin: 0 0 16px; line-height: 1.9; }
ol b { flex: none; width: 24px; line-height: 24px; border-radius: 50%; text-align: center; background: var(--color-primary-light); color: var(--color-primary); }
</style>
