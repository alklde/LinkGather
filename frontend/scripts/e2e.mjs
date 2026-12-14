// 用无头 Chrome 跑一遍前端主链路，顺便产出 README 截图。
// 前置：后端 8090、前端 5173（vite dev）已启动，且数据库是干净的种子数据。
import puppeteer from 'puppeteer-core'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const BASE = process.env.FRONTEND_URL || 'http://localhost:5173'
const OUT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../docs/screenshots')
fs.mkdirSync(OUT, { recursive: true })

const errors = []
let browser
let page
try {
browser = await puppeteer.launch({
  executablePath: process.env.CHROME || '/usr/bin/google-chrome-stable',
  headless: 'new',
  args: ['--no-sandbox', '--disable-dev-shm-usage', '--window-size=1440,960']
})
page = await browser.newPage()
await page.setViewport({ width: 1440, height: 960 })
page.on('pageerror', (e) => errors.push(`pageerror: ${e.message}`))
page.on('console', (m) => {
  if (m.type() === 'error') errors.push(`console: ${m.text()}`)
})
page.on('requestfailed', (r) => {
  if (!r.url().includes('favicon')) errors.push(`requestfailed: ${r.url()}`)
})
page.on('response', async (r) => {
  if (r.url().includes('/api/auth/login')) {
    console.log('[login response]', r.status(), (await r.text()).slice(0, 200))
  }
})

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
const shot = async (name) => {
  await page.screenshot({ path: path.join(OUT, `${name}.png`) })
  console.log(`[shot] ${name}.png`)
}
const goto = async (p) => {
  await page.goto(BASE + p, { waitUntil: 'networkidle2' })
  await sleep(400)
}
const waitPath = (part, timeout = 15000) =>
  page.waitForFunction((x) => location.pathname.includes(x), { timeout }, part)
const clickText = async (text) => {
  const ok = await page.evaluate((t) => {
    const all = [...document.querySelectorAll('button, a, li, span, div')]
      .filter((el) => el.textContent && el.textContent.trim() === t)
    const el = all[all.length - 1]
    if (!el) return false
    ;(el.closest('button, a, li') || el).click()
    return true
  }, text)
  if (!ok) throw new Error(`找不到可点击文本：${text}`)
  await sleep(500)
}
const waitCode = () => page.waitForFunction(
  () => [...document.querySelectorAll('input')].some((i) => /^\d{4,6}$/.test(i.value)),
  { timeout: 15000 }
)
const setInput = (index, value) =>
  page.evaluate(({ i, v }) => {
    const el = [...document.querySelectorAll('input')][i]
    const setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value').set
    setter.call(el, v)
    el.dispatchEvent(new Event('input', { bubbles: true }))
  }, { i: index, v: value })
const login = async (phone, buttonText) => {
  // 用原生 setter 赋 values，避免与默认值叠加导致手机号变化
  await setInput(0, phone)
  await clickText('获取验证码')
  await waitCode()
  await clickText(buttonText)
}

console.log('== 用户端 ==')
await goto('/m/home')
await page.waitForSelector('.activity-card', { timeout: 15000 })
await shot('01-home')

await goto('/login')
await login('13800000001', '登录 / 注册')
await waitPath('/m/home')
await sleep(3200) // 等 toast 消失再截图
await shot('02-login-success')

await goto('/m/activity/6001')
await page.waitForSelector('.hero-title', { timeout: 15000 })
await shot('03-activity-detail')

await clickText('立即拼团')
await waitPath('/m/orders/')
await sleep(800)
await shot('04-order-detail')

await clickText('立即支付')
await sleep(1200)
await shot('05-order-paid')

// 核销并评价，让管理端「评价审核」与店铺评价有真实数据
const orderNo = page.url().split('/').pop()
const review = await page.evaluate(async (no) => {
  const token = localStorage.getItem('lg_access')
  const h = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }
  const detail = await fetch(`/api/orders/${no}`, { headers: h }).then((r) => r.json())
  const code = detail?.data?.verifyCode
  if (!code) return { ok: false, msg: 'no verifyCode' }
  await fetch('/api/verify', { method: 'POST', headers: h, body: JSON.stringify({ code }) })
  const res = await fetch(`/api/orders/${no}/review`, {
    method: 'POST',
    headers: h,
    body: JSON.stringify({ rating: 5, content: '蓝莓很新鲜，自提点就在小区门口，团长回复也快', anonymous: false })
  }).then((r) => r.json())
  return { ok: res.code === 0, msg: res.message }
}, orderNo)
console.log('[review]', JSON.stringify(review))

await goto('/m/activity/6001')
await clickText('加入购物车')
await goto('/m/cart')
await page.waitForSelector('.cart-item', { timeout: 15000 })
await shot('06-cart')

await clickText('去结算')
await sleep(1200)
await shot('07-checkout-dialog')
await clickText('立即支付')
await waitPath('/m/orders')
await sleep(600)
await shot('08-orders')

await goto('/m/mine')
await sleep(600)
await shot('09-mine')

console.log('== 团长开团 ==')
await goto('/m/leader')
await page.waitForSelector('.el-table', { timeout: 15000 })
await sleep(800)
await shot('23-leader-center')
await clickText('立即开团')
await waitPath('/m/activity/')
await sleep(800)
await shot('24-leader-created-new-activity')

console.log('== 社区 / 营销 / 账号 ==')
await goto('/m/community')
await sleep(1500)
await shot('19-community')
const note = await page.$('.note-card')
if (note) {
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle2' }).catch(() => {}), note.click()])
  await sleep(1200)
  await shot('20-note-detail')
}
await goto('/m/coupons')
await sleep(1200)
await shot('21-coupons')
await goto('/m/profile')
await sleep(800)
await shot('22-profile')

console.log('== 管理端 ==')
await goto('/admin/login')
await login('13900000000', '登录后台')
await waitPath('/admin/dashboard')
await page.waitForSelector('.stat-value', { timeout: 15000 })
await sleep(3200) // 等美化的登录 toast 消失
await shot('10-admin-dashboard')

await clickText('团长审批')
await waitPath('/admin/leaders')
await shot('11-admin-leaders')

await clickText('活动巡检')
await waitPath('/admin/activities')
await shot('12-admin-activities')

await clickText('订单管理')
await waitPath('/admin/orders')
await page.waitForSelector('.el-table__row', { timeout: 15000 })
await shot('13-admin-orders')

await clickText('退款审核')
await waitPath('/admin/refunds')
await shot('14-admin-refunds')

await clickText('结算账单')
await waitPath('/admin/bills')
await shot('15-admin-bills')

await clickText('评价审核')
await waitPath('/admin/reviews')
await shot('16-admin-reviews')

await clickText('商品与分类')
await waitPath('/admin/products')
await sleep(600)
await shot('17-admin-products')

await clickText('员工管理')
await waitPath('/admin/staff')
await sleep(400)
await shot('18-admin-staff')

} catch (e) {
  console.error('[e2e error]', e.message)
  console.error('[e2e url]', page?.url?.() || 'n/a')
  await page?.screenshot({ path: path.join(OUT, 'debug-failure.png') }).catch(() => {})
  await browser.close().catch(() => {})
  process.exit(1)
}
await browser.close()

if (errors.length) {
  console.error(`\n[失败] 捕获 ${errors.length} 个前端错误：`)
  for (const e of [...new Set(errors)]) console.error(' -', e)
  process.exit(1)
}
console.log('\n[done] 前端主链路通过，无 console/page 错误，截图已写入 docs/screenshots/')
