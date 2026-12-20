<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules, UploadRequestOptions } from 'element-plus'
import { Camera, Plus } from '@element-plus/icons-vue'
import { createDish, getDishDetail, updateDish } from '@/api/dish'
import { getCategories } from '@/api/category'
import { uploadFile } from '@/api/file'
import type { Category } from '@/types'

const router = useRouter()
const route = useRoute()
const dishId = route.params.id ? Number(route.params.id) : null
const formRef = ref<FormInstance>()
const ready = ref(false)
const submitting = ref(false)
const uploading = ref(false)
const categories = ref<Category[]>([])
const cuisines = ref<Category[]>([])
const form = reactive({
  name: '', categoryId: undefined as number | undefined, cuisineId: undefined as number | undefined,
  region: '', imageFileId: undefined as number | undefined, imageUrl: '', imageGenerated: false,
  description: '', cookingTime: undefined as number | undefined, servings: undefined as number | undefined,
  ingredients: '', steps: '',
})

const rules: FormRules = {
  name: [{ required: true, whitespace: true, message: '请输入菜品名称', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择菜单分类', trigger: 'change' }],
  imageFileId: [{ required: true, message: '请上传菜品图片', trigger: 'change' }],
}
const hidden = computed(() => categories.value.some(c => c.id === form.categoryId && c.status !== 'active')
  || cuisines.value.some(c => c.id === form.cuisineId && c.status !== 'active'))
const lines = (s: string) => s.split(/\r?\n/).map(v => v.trim()).filter(Boolean)

async function handleUpload(options: UploadRequestOptions) {
  if (uploading.value) return
  uploading.value = true
  try {
    const [file] = await uploadFile(options.file)
    if (!file) throw new Error('图片上传失败')
    form.imageFileId = file.fileId
    form.imageUrl = file.url
    form.imageGenerated = false
    formRef.value?.clearValidate('imageFileId')
  } finally { uploading.value = false }
}

async function handleSubmit() {
  if (!ready.value || submitting.value || uploading.value) return
  if (!await formRef.value?.validate().catch(() => false)) return
  if (form.categoryId == null || form.imageFileId == null) return
  submitting.value = true
  try {
    const payload = {
      name: form.name.trim(), categoryId: form.categoryId, cuisineId: form.cuisineId ?? null,
      region: form.region.trim(), imageFileId: form.imageFileId, description: form.description.trim(),
      servings: form.servings ?? null, cookingTime: form.cookingTime ?? null,
      ingredients: lines(form.ingredients).join('\n'), steps: lines(form.steps).join('\n'),
    }
    if (dishId !== null) await updateDish(dishId, payload)
    else await createDish(payload)
    ElMessage.success(dishId ? '菜谱已更新' : '已新增菜品')
    await router.push({ path: '/dishes', query: route.query })
  } finally { submitting.value = false }
}

onMounted(async () => {
  const [menu, regions, dish] = await Promise.all([
    getCategories(), getCategories('cuisine'), dishId ? getDishDetail(dishId) : null,
  ])
  categories.value = menu
  cuisines.value = regions
  if (dish) {
    Object.assign(form, {
      name: dish.name, categoryId: dish.categoryId, cuisineId: dish.cuisineId ?? undefined,
      region: dish.region ?? '', imageFileId: dish.imageFileId, imageUrl: dish.imageUrl ?? '',
      imageGenerated: !!dish.imageGenerated, description: dish.description ?? '',
      cookingTime: dish.cookingTime ?? undefined, servings: dish.servings ?? undefined,
      ingredients: dish.ingredients ?? '', steps: dish.steps ?? '',
    })
  }
  ready.value = true
})
</script>

<template>
  <div class="recipe-editor">
    <el-form ref="formRef" :model="form" :rules="rules" label-position="top" :disabled="!ready || submitting">
      <div class="editor-grid">
        <section class="panel">
          <h2>菜品信息</h2>
          <el-form-item label="封面图" prop="imageFileId">
            <div class="cover" v-loading="uploading">
              <el-image v-if="form.imageUrl" :src="form.imageUrl" fit="cover" :preview-src-list="[form.imageUrl]" />
              <div v-else class="no-photo"><el-icon size="24"><Camera /></el-icon></div>
              <div>
                <el-upload :show-file-list="false" :http-request="handleUpload" :disabled="uploading" accept=".jpg,.jpeg,.png,.webp">
                  <el-button :icon="Plus" :loading="uploading">{{ form.imageFileId ? '更换图片' : '上传图片' }}</el-button>
                </el-upload>
                <p class="subtle">{{ form.imageGenerated ? '当前为 AI 生成示意图' : 'JPG、PNG 或 WebP，最大 5 MB' }}</p>
              </div>
            </div>
          </el-form-item>
          <el-form-item label="菜名" prop="name">
            <el-input v-model="form.name" maxlength="20" placeholder="例如 长汀豆腐圆" show-word-limit />
          </el-form-item>
          <div class="pair">
            <el-form-item label="菜单分类" prop="categoryId">
              <el-select v-model="form.categoryId" placeholder="选择分类">
                <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
            <el-form-item label="菜系">
              <el-select v-model="form.cuisineId" placeholder="选择菜系" clearable filterable>
                <el-option v-for="c in cuisines" :key="c.id" :label="c.name" :value="c.id" />
              </el-select>
            </el-form-item>
          </div>
          <p v-if="hidden" class="notice">所选分类或菜系已隐藏，这道菜暂时不会出现在点餐菜单里。</p>
          <el-form-item label="地方风味">
            <el-input v-model="form.region" placeholder="例如 闽西·长汀" maxlength="20" show-word-limit />
          </el-form-item>
          <el-form-item label="菜品简介">
            <el-input v-model="form.description" type="textarea" :rows="3" placeholder="写下食材、味道和口感，让家人一眼看懂" maxlength="200" show-word-limit />
          </el-form-item>
        </section>
        <section class="panel">
          <h2>家庭食谱</h2>
          <div class="pair">
            <el-form-item label="预计用时（分钟）">
              <el-input-number v-model="form.cookingTime" :min="1" :max="1440" :precision="0" controls-position="right" placeholder="选填" />
            </el-form-item>
            <el-form-item label="份量（人）">
              <el-input-number v-model="form.servings" :min="1" :max="50" :precision="0" controls-position="right" placeholder="选填" />
            </el-form-item>
          </div>
          <el-form-item :label="'用料 · ' + lines(form.ingredients).length + ' 项'">
            <el-input v-model="form.ingredients" type="textarea" :rows="8" maxlength="2000" show-word-limit
              :placeholder="'每行一项，写清用量和预处理方式\n老豆腐 450 克\n猪肉末 130 克\n地瓜粉 45 克'" />
          </el-form-item>
          <el-form-item :label="'做法 · ' + lines(form.steps).length + ' 步'">
            <el-input v-model="form.steps" type="textarea" :rows="9" maxlength="4000" show-word-limit
              :placeholder="'每行一步，小程序会自动编号\n挤干豆腐，揉碎后拌入盐和地瓜粉。\n将豆腐泥分成十份，包入肉馅。'" />
          </el-form-item>
        </section>
      </div>
    </el-form>
    <div class="actions panel">
      <el-button @click="router.push({ path: '/dishes', query: route.query })">取消</el-button>
      <el-button type="primary" :loading="submitting" :disabled="!ready || uploading" @click="handleSubmit">
        {{ dishId ? '保存修改' : '新增菜品' }}
      </el-button>
    </div>
  </div>
</template>

<style scoped lang="scss">
.recipe-editor { max-width: 1240px; margin: 0 auto; }
.editor-grid { display: grid; grid-template-columns: minmax(340px, .92fr) minmax(380px, 1.1fr); gap: 18px; }
.pair { display: grid; grid-template-columns: repeat(2, minmax(0,1fr)); column-gap: 14px; }
h2 { margin: 0 0 18px; font-size: 17px; }
.cover { display: flex; align-items: center; gap: 18px; }
.cover .el-image, .no-photo { display: grid; place-items: center; width: 120px; height: 120px; background: var(--bg-page); color: var(--text-secondary); border-radius: 12px; }
.subtle { font-size: 12px; line-height: 1.5; margin: 8px 0 0; }
.notice { font-size: 13px; color: var(--el-color-warning-dark-2); margin: -4px 0 16px; }
:deep(.el-input-number) { width: 100%; }
:deep(.el-textarea__inner) { line-height: 1.7; padding: 10px 12px 22px; }
.actions { margin-top: 16px; padding: 14px 20px; display: flex; justify-content: flex-end; position: sticky; bottom: 0; z-index: 3; }
@media (max-width: 1050px) { .editor-grid { grid-template-columns: minmax(0,1fr); } }
@media (max-width: 560px) {
  .cover { flex-wrap: wrap; gap: 12px; }
  .cover .el-image, .no-photo { width: 100px; height: 100px; }
  .pair { grid-template-columns: minmax(0,1fr); }
}
</style>
