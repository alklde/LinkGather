// 来单提醒冒烟：管理员建 WebSocket → 用户下单支付 → 应收到 order.paid 广播
import { createRequire } from 'node:module'
const require = createRequire(import.meta.url)
const WebSocket = require('../frontend/node_modules/ws')

const BASE = process.env.BASE || 'http://localhost:8090'

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function login(phone) {
  for (let attempt = 0; attempt < 2; attempt++) {
    const codeRes = await fetch(`${BASE}/api/auth/sms-code?phone=${phone}`, { method: 'POST' }).then((r) => r.json())
    const code = codeRes?.data?.devCode
    if (code) {
      const res = await fetch(`${BASE}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ phone, code })
      }).then((r) => r.json())
      if (!res?.data?.accessToken) throw new Error(`登录失败 ${phone}: ${JSON.stringify(res)}`)
      return res.data.accessToken
    }
    console.log(`[warn] ${phone} 频控，等待 61s`)
    await sleep(61000)
  }
  throw new Error(`无法获取验证码 ${phone}`)
}

const admin = await login('13900000000')
const leader = await login('13800000001')

const received = new Promise((resolve, reject) => {
  const ws = new WebSocket(`ws://localhost:8090/ws/orders?token=${encodeURIComponent(admin)}`)
  const timer = setTimeout(() => reject(new Error('10s 内未收到来单提醒')), 10000)
  ws.on('open', () => console.log('[ok] WebSocket 已连接'))
  ws.on('message', (raw) => {
    clearTimeout(timer)
    ws.close()
    resolve(JSON.parse(raw.toString()))
  })
  ws.on('error', (e) => { clearTimeout(timer); reject(e) })
})

await sleep(300)
const created = await fetch(`${BASE}/api/orders`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${leader}` },
  body: JSON.stringify({ activityId: 6001, quantity: 1 })
}).then((r) => r.json())
const orderNo = created?.data?.orderNo
if (!orderNo) throw new Error(`下单失败 ${JSON.stringify(created)}`)
await sleep(2000)
const paid = await fetch(`${BASE}/api/orders/${orderNo}/pay`, { method: 'POST', headers: { Authorization: `Bearer ${leader}` } }).then((r) => r.json())
if (!paid?.data?.paid) throw new Error(`支付失败 ${JSON.stringify(paid)}`)

const msg = await received
console.log('[recv]', JSON.stringify(msg))
if (msg.type !== 'order.paid' || msg.orderNo !== orderNo) {
  console.error('[FAIL] 来单提醒内容不匹配')
  process.exit(1)
}
console.log('[ok] 来单提醒通过')
