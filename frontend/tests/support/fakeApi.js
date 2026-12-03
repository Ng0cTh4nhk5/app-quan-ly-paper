/**
 * Thay `src/api/axios.js` trong test: ghi lại mọi request (method, url, body, config) để đối chiếu
 * với bản chụp OpenAPI của backend. Trả về `{ data }` theo `responder` (mặc định `{}`).
 */
export const calls = []

const defaultResponder = () => ({ data: {} })
let responder = defaultResponder

export function setResponder(fn) { responder = fn }

export function resetApi() {
  calls.length = 0
  responder = defaultResponder
}

function record(method, url, data, config) {
  const call = { method, url, data, config }
  calls.push(call)
  return Promise.resolve(responder(call))
}

const api = {
  get: (url, config) => record('GET', url, undefined, config),
  delete: (url, config) => record('DELETE', url, undefined, config),
  post: (url, data, config) => record('POST', url, data, config),
  put: (url, data, config) => record('PUT', url, data, config),
  patch: (url, data, config) => record('PATCH', url, data, config),
}

export default api
