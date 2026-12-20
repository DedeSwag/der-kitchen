import { test, beforeEach, after } from 'node:test'
import assert from 'node:assert/strict'
import { fileURLToPath } from 'node:url'
import { createPinia, setActivePinia } from 'pinia'
import { createServer } from 'vite'

// 复用项目的 TS 转译和路径别名。只模拟 uni 调用边界，不向真实后端发送请求。
const vite = await createServer({
  configFile: false,
  envFile: false,
  resolve: { alias: { '@': fileURLToPath(new URL('../src', import.meta.url)) } },
  server: { middlewareMode: true, hmr: false, watch: null },
  optimizeDeps: { noDiscovery: true, include: [] },
})
after(async () => {
  delete globalThis.uni
  await vite.close()
})
const { useCartStore } = await vite.ssrLoadModule('/src/stores/cart.ts')
const { useFavoritesStore } = await vite.ssrLoadModule('/src/stores/favorites.ts')
const { useUserStore } = await vite.ssrLoadModule('/src/stores/user.ts')
const { summarizeItems, mealDay, toMealRequest } = await vite.ssrLoadModule('/src/utils/order.ts')

const dish = (id, attrs) => ({ id, name: '菜' + id, status: 'normal', isListed: true, ...attrs })
const line = (dishId, quantity, isExtra = false) => ({ dishId, dishName: '菜' + dishId, quantity, isExtra })
const order = { id: 11, mealDate: '2024-01-02', mealType: 'dinner' }
const respond = (req, data) => req.success({ statusCode: 200, data: { code: 200, data } })

let cart, requests, pages, prompts
beforeEach(() => {
  requests = []
  pages = []
  prompts = []
  globalThis.uni = {
    request: req => requests.push(req),
    showModal: async opt => { prompts.push(opt); return { confirm: true } },
    showToast() {},
    switchTab: ({ url }) => pages.push(url),
    navigateTo: async ({ url }) => { pages.push(url) },
  }
  setActivePinia(createPinia())
  useUserStore().token = 'unit-test'
  cart = useCartStore()
})

test('遵守每道 20 份、单次 50 道的限制，不能加入已下架或缺货菜品', () => {
  assert.equal(cart.addDish(dish(1, { isListed: false })), false)
  assert.equal(cart.addDish(dish(1, { status: 'out_of_stock' })), false)
  for (let id = 1; id <= 50; id++) assert.ok(cart.addDish(dish(id)))
  assert.equal(cart.addDish(dish(51)), false)
  for (let i = 1; i < 20; i++) assert.ok(cart.addDish(dish(1)))
  assert.equal(cart.addDish(dish(1)), false)
  assert.equal(cart.getQuantity(1), 20)
  assert.equal(cart.totalCount, 69)
})

test('切换分类不会误判下架，按 ID 核对只处理指定的菜品', () => {
  cart.addDish(dish(1))
  cart.addDish(dish(2))
  cart.syncDishes([dish(3)])
  assert.ok(cart.items.every(i => i.dish.isListed))
  cart.syncDishes([], [2])
  assert.ok(cart.items[0].dish.isListed)
  assert.equal(cart.items[1].dish.isListed, false)
  cart.syncDishes([dish(2, { name: '新菜名' })])
  assert.equal(cart.items[1].dish.name, '新菜名')
  assert.equal(cart.totalCount, 2)
})

test('加菜前取消替换会保留原菜单，重新进入同一单会保留加菜草稿', async () => {
  cart.addDish(dish(1))
  uni.showModal = async () => ({ confirm: false })
  await cart.enterExtraMode(order)
  assert.equal(cart.getQuantity(1), 1)
  assert.deepEqual(pages, [])
  cart.clear()
  await cart.enterExtraMode(order)
  cart.addDish(dish(2))
  await cart.enterExtraMode({ ...order })
  await cart.enterExtraMode({ ...order, id: 12 })
  await cart.exitExtraMode()
  assert.equal(cart.extraOrder.id, 11)
  assert.equal(cart.getQuantity(2), 1)
  assert.equal(pages.length, 2)
})

test('提交只扣除本次份数，保留返回后新加的份数、菜品和删后重选的菜', async () => {
  cart.addDish(dish(1))
  cart.addDish(dish(2))
  cart.addDish(dish(3))
  const pending = cart.checkout(async lines => {
    assert.deepEqual(lines.map(l => l.dishId), [1, 2, 3])
    return order
  })
  assert.ok(cart.submitting)
  const repeat = cart.checkout(async () => order)
  cart.addDish(dish(1))
  cart.minusDish(2)
  cart.addDish(dish(2))
  cart.addDish(dish(4))
  await assert.rejects(repeat, /提交中/)
  const receipt = await pending
  assert.equal(receipt.dishes, 3)
  assert.equal(receipt.servings, 3)
  assert.deepEqual(cart.items.map(i => [i.dish.id, i.quantity]), [[1, 1], [2, 1], [4, 1]])
  assert.ok(!cart.submitting)
})

test('加菜提交失败允许重试，成功后才清空草稿和加菜目标', async () => {
  await cart.enterExtraMode(order)
  cart.addDish(dish(1))
  await assert.rejects(cart.checkout(async () => { throw new Error('缺货') }), /缺货/)
  assert.equal(cart.totalCount, 1)
  assert.equal(cart.extraOrder.id, 11)
  await cart.checkout(async () => order)
  assert.equal(cart.totalCount, 0)
  assert.equal(cart.extraOrder, null)
})

test('首页日期和下单餐次一致，明日跨年、闰日均按本地日历计算', () => {
  const end = new Date(2026, 11, 31, 23, 58)
  const next = mealDay('tomorrow_dinner', end)
  assert.equal(next.getFullYear(), 2027)
  assert.equal(next.getMonth(), 0)
  assert.equal(next.getDate(), 1)
  assert.deepEqual(toMealRequest('tomorrow_dinner', end), { mealDate: '2027-01-01', mealType: 'dinner' })
  assert.equal(toMealRequest('today_lunch', end).mealDate, '2026-12-31')
  assert.equal(toMealRequest('tomorrow_breakfast', new Date(2028, 1, 28)).mealDate, '2028-02-29')
  assert.throws(() => toMealRequest('other_lunch'), /不合法/)
})

test('历史摘要按菜统计，原单和追加明细保持独立', () => {
  const lines = [line(1, 2), line(2, 1), line(1, 3, true), line(3, 1, true)]
  assert.deepEqual(summarizeItems(lines), { dishes: 3, portions: 7, preview: '菜1 ×5、菜2 ×1 等' })
  assert.deepEqual(lines.map(l => l.quantity), [2, 1, 3, 1])
})

const tick = () => new Promise(resolve => setImmediate(resolve))

test('连续点击再来一单只跳转一次，合并原单与加菜，按现有菜单过滤并限量', async () => {
  const lines = [line(1, 16), line(2, 1), line(1, 8, true), line(3, 1), line(4, 1)]
  const pending = Promise.all([cart.reorder(lines), cart.reorder(lines)])
  await tick()
  assert.equal(requests.length, 1)
  assert.equal(requests[0].data.ids, '1,2,3,4')
  respond(requests[0], [dish(1), dish(2, { status: 'out_of_stock' }), dish(4)])
  await pending
  assert.deepEqual(pages, ['/pages/order/confirm'])
  assert.equal(prompts.length, 1)
  assert.match(prompts[0].content, /20份/)
  assert.match(prompts[0].content, /菜2缺货/)
  assert.match(prompts[0].content, /菜3已下架/)
  assert.deepEqual(cart.items.map(i => [i.dish.id, i.quantity]), [[1, 20], [4, 1]])
})

test('查询失败、原单全部下架或取消替换时，当前菜单仍可继续编辑', async () => {
  cart.addDish(dish(4))
  for (const rows of [null, [], [dish(1)]]) {
    uni.showModal = async () => ({ confirm: rows?.length === 0 })
    const pending = cart.reorder([line(1, 1)])
    await tick()
    const req = requests.shift()
    if (rows) respond(req, rows)
    else req.fail()
    await pending
    assert.equal(cart.getQuantity(4), 1)
    assert.equal(cart.totalCount, 1)
  }
  assert.deepEqual(pages, [])
})

test('快速重复收藏只发一次写请求，旧列表晚到时仍显示最新收藏和其他菜品', async () => {
  const favorites = useFavoritesStore()
  const load = favorites.refresh()
  const saving = Promise.all([favorites.toggle(dish(2)), favorites.toggle(dish(2))])
  await tick()
  assert.deepEqual(requests.map(req => req.method), ['GET', 'POST'])
  respond(requests[1], null)
  await saving
  respond(requests[0], [dish(1)])
  await tick()
  assert.equal(requests[2].method, 'GET')
  respond(requests[2], [dish(2), dish(1)])
  await load
  assert.equal(favorites.loaded, true)
  assert.deepEqual(favorites.dishes.map(d => d.id), [2, 1])
})
