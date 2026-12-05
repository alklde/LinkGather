export function money(value: number | string | null | undefined): string {
  const n = Number(value ?? 0)
  return n.toFixed(2)
}

export function dateTime(value?: string | null): string {
  return value ? value.replace('T', ' ').slice(0, 19) : '-'
}

export function activityStatusText(status: number): string {
  return ({ 0: '未开始', 1: '进行中', 2: '已结束', 3: '已停止' } as Record<number, string>)[status] || '未知'
}

export function orderStatusText(status: number): string {
  return ({ 0: '待支付', 1: '已支付', 2: '已核销', 3: '已取消', 4: '已退款' } as Record<number, string>)[status] || '未知'
}

export function leaderStatusText(status: number): string {
  return ({ 0: '待审核', 1: '已通过', 2: '已驳回' } as Record<number, string>)[status] || '未知'
}

export function refundStatusText(status: number): string {
  return ({ 0: '待审核', 1: '已退款', 2: '已驳回' } as Record<number, string>)[status] || '未知'
}

export function billStatusText(status: number): string {
  return ({ 0: '待打款', 1: '已打款' } as Record<number, string>)[status] || '未知'
}

/** 返回距离目标时间的倒计时文案，已过期返回 null */
export function countdown(target?: string | null): string | null {
  if (!target) return null
  const end = new Date(target.replace(' ', 'T')).getTime()
  if (Number.isNaN(end)) return null
  const diff = end - Date.now()
  if (diff <= 0) return null
  const totalSeconds = Math.floor(diff / 1000)
  const days = Math.floor(totalSeconds / 86400)
  const hours = Math.floor((totalSeconds % 86400) / 3600)
  const minutes = Math.floor((totalSeconds % 3600) / 60)
  const seconds = totalSeconds % 60
  const pad = (x: number) => String(x).padStart(2, '0')
  return days > 0 ? `${days}天 ${pad(hours)}:${pad(minutes)}:${pad(seconds)}` : `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`
}

export function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
