import api from '@/api/axios'

/**
 * Tải tệp qua API có kèm JWT (thẻ <a href> thường không gửi token → 401).
 * `url` có thể là đường dẫn đầy đủ "/api/v1/..." (như downloadUrl backend trả) hoặc tương đối với baseURL.
 */
export async function downloadFile(url, fallbackName = 'tai-lieu') {
  const path = String(url ?? '').replace(/^\/api\/v1/, '')
  if (!path) throw new Error('Thiếu đường dẫn tải tệp.')
  const res = await api.get(path, { responseType: 'blob' })
  const name = fileNameFrom(res.headers?.['content-disposition']) ?? fallbackName
  const href = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = href
  a.download = name
  document.body.appendChild(a)
  a.click()
  a.remove()
  setTimeout(() => URL.revokeObjectURL(href), 1000)
}

export function fileNameFrom(disposition) {
  if (!disposition) return null
  const star = /filename\*=(?:UTF-8'')?([^;]+)/i.exec(disposition)
  if (star) return decodeURIComponent(star[1].trim().replace(/^"|"$/g, ''))
  const plain = /filename="?([^";]+)"?/i.exec(disposition)
  return plain ? plain[1].trim() : null
}

/** Lỗi trả về khi tải blob là Blob JSON — đọc ra thông báo cho người dùng. */
export async function blobErrorMessage(e, fallback = 'Không thể tải tệp.') {
  const data = e?.response?.data
  if (data instanceof Blob) {
    try { return JSON.parse(await data.text())?.message ?? fallback } catch { return fallback }
  }
  return data?.message ?? fallback
}
