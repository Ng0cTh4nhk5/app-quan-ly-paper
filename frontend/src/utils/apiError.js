/** Thông báo lỗi hiển thị cho người dùng từ lỗi axios (backend trả { message, errors? }). */
export function apiErrorMessage(e, fallback = 'Đã xảy ra lỗi, vui lòng thử lại.') {
  const data = e?.response?.data
  if (data && typeof data === 'object') {
    if (data.message) return data.message
    if (Array.isArray(data.errors) && data.errors.length) {
      return data.errors.map(x => x.message ?? x).join('; ')
    }
  }
  if (e?.response == null && e?.message === 'Network Error') {
    return 'Không kết nối được máy chủ. Kiểm tra mạng rồi thử lại.'
  }
  return fallback
}

/** Chuẩn hoá trang dữ liệu backend ({ content, totalElements, totalPages, page }) hoặc mảng trần. */
export function toPage(data) {
  if (Array.isArray(data)) return { content: data, totalElements: data.length, totalPages: 1, page: 0 }
  return {
    content: data?.content ?? [],
    totalElements: data?.totalElements ?? data?.content?.length ?? 0,
    totalPages: data?.totalPages ?? 1,
    page: data?.page ?? data?.number ?? 0,
  }
}
