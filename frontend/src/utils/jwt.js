/** Giải mã phần payload JWT (base64url, có thể thiếu padding) ra chuỗi UTF-8. */
export function b64ToUtf8(b64url) {
  const b64 = b64url.replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(b64url.length / 4) * 4, '=')
  return decodeURIComponent(Array.from(atob(b64), c =>
    '%' + c.charCodeAt(0).toString(16).padStart(2, '0')).join(''))
}
