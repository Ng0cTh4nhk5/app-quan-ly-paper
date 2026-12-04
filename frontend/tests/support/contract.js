/**
 * Đối chiếu một request FE với bản chụp OpenAPI sinh từ code backend (tests/contract/openapi.json,
 * cập nhật bởi OpenApiSnapshotTest). Trả về danh sách lỗi (rỗng = khớp).
 */
import { readFileSync } from 'node:fs'

const spec = JSON.parse(readFileSync(new URL('../contract/openapi.json', import.meta.url), 'utf8'))
const PREFIX = '/api/v1'

const routes = Object.entries(spec.paths).map(([path, ops]) => ({ path, segments: path.split('/'), ops }))

/** Đoạn `*` (từ quét tĩnh: `${...}` trong template) khớp mọi đoạn; `{param}` của spec khớp mọi giá trị. */
function matches(routeSegs, urlSegs) {
  return routeSegs.length === urlSegs.length
    && routeSegs.every((seg, i) => seg.startsWith('{') || urlSegs[i] === '*' || seg === urlSegs[i])
}

function resolveSchema(schema) {
  if (schema?.$ref) return spec.components.schemas[schema.$ref.split('/').pop()]
  return schema
}

/** Tìm operation theo method + url thật (vd `/de-tai/12/tiep-nhan`). */
export function findOperation(method, url) {
  const path = PREFIX + url.split('?')[0]
  const candidates = routes.filter(r => matches(r.segments, path.split('/')))
  if (!candidates.length) return { error: `${method} ${url}: không có endpoint ${path} trong OpenAPI` }
  const route = candidates.find(r => r.ops[method.toLowerCase()]) ?? candidates[0]
  const op = route.ops[method.toLowerCase()]
  if (!op) {
    const has = Object.keys(route.ops).map(m => m.toUpperCase()).join('/')
    return { error: `${method} ${url}: ${route.path} chỉ nhận ${has}` }
  }
  return { op, path: route.path }
}

function checkFields(label, sent, schema, values = {}) {
  const errors = []
  const props = schema?.properties ?? {}
  for (const key of sent) {
    if (!(key in props)) {
      errors.push(`${label}: field "${key}" không có trong schema (có: ${Object.keys(props).join(', ')})`)
      continue
    }
    const allowed = resolveSchema(props[key])?.enum
    if (allowed && key in values && !allowed.includes(values[key])) {
      errors.push(`${label}: "${key}" = ${JSON.stringify(values[key])} không thuộc ${allowed.join('|')}`)
    }
  }
  for (const req of schema?.required ?? []) {
    if (!sent.includes(req)) errors.push(`${label}: thiếu field bắt buộc "${req}"`)
  }
  return errors
}

/**
 * Kiểm path, method, query param và body (JSON hoặc multipart) của một call ghi bởi fakeApi.
 * Quét tĩnh: `skipBody` khi body là biến (không biết field), `partialParams` khi params có thể ở biến khác,
 * `enums: false` vì giá trị không biết.
 */
export function checkCall({ method, url, data, config }, { skipBody = false, partialParams = false, enums = true } = {}) {
  const { op, path, error } = findOperation(method, url)
  if (error) return [error]
  const label = `${method} ${path}`
  const errors = []

  const query = (op.parameters ?? []).filter(p => p.in === 'query')
  const sentParams = Object.entries(config?.params ?? {}).filter(([, v]) => v !== undefined).map(([k]) => k)
  for (const k of sentParams) {
    if (!query.some(p => p.name === k)) errors.push(`${label}: query "${k}" không được khai báo (có: ${query.map(p => p.name).join(', ')})`)
  }
  for (const p of partialParams ? [] : query.filter(p => p.required)) {
    if (!sentParams.includes(p.name)) errors.push(`${label}: thiếu query bắt buộc "${p.name}"`)
  }

  const content = op.requestBody?.content ?? {}
  if (skipBody) return errors
  if (data instanceof FormData) {
    const schema = resolveSchema(content['multipart/form-data']?.schema)
    if (!schema) return [...errors, `${label}: gửi multipart nhưng endpoint không nhận multipart`]
    errors.push(...checkFields(label, [...new Set([...data.keys()])], schema))
  } else if (data !== undefined) {
    const schema = resolveSchema(content['application/json']?.schema)
    if (!schema) return [...errors, `${label}: gửi JSON body nhưng endpoint không nhận JSON`]
    if (schema.type === 'object' && schema.properties) {
      errors.push(...checkFields(label, Object.keys(data).filter(k => data[k] !== undefined), schema, enums ? data : {}))
    }
  } else if (op.requestBody?.required) {
    errors.push(`${label}: thiếu body bắt buộc`)
  }
  return errors
}
