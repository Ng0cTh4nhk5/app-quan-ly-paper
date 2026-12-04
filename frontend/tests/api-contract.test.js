/**
 * Cổng Stage 0 — FE gọi đúng API của BE.
 * Đối chiếu với tests/contract/openapi.json (bản chụp OpenAPI sinh từ code backend, giữ bởi OpenApiSnapshotTest).
 *
 * 1. Quét tĩnh mọi `api.<method>(url, ...)` trong src: endpoint + method phải tồn tại; body/params viết
 *    trực tiếp bằng object literal phải đúng tên field.
 * 2. Chạy thật các action của store (axios thay bằng fakeApi): đúng endpoint, đúng body, đủ field bắt buộc.
 *    Payload do trang dựng rồi truyền thẳng qua store được chép từ component (ghi tên file bên cạnh).
 */
import test, { beforeEach } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync, readdirSync, statSync } from 'node:fs'
import { join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'
import { setActivePinia, createPinia } from 'pinia'
import { calls, resetApi } from './support/fakeApi.js'
import { checkCall } from './support/contract.js'

import { useDetaiStore } from '../src/stores/detai.store.js'
import { useNckhStore } from '../src/stores/nckh.store.js'
import { usePBStore } from '../src/stores/pb.store.js'
import { useTamUngStore } from '../src/stores/tamung.store.js'
import { useGiaHanStore } from '../src/stores/giahan.store.js'
import { useBudgetStore } from '../src/stores/budget.store.js'

beforeEach(() => {
  resetApi()
  setActivePinia(createPinia())
})

const pdf = () => new File([new Uint8Array([0x25, 0x50, 0x44, 0x46])], 'a.pdf', { type: 'application/pdf' })

/** Mọi call ghi được phải khớp contract; trả về call đầu tiên khớp method + url để kiểm thêm. */
function assertContract(method, url) {
  const errors = calls.flatMap(checkCall)
  assert.deepEqual(errors, [], errors.join('\n'))
  const call = calls.find(c => c.method === method && c.url === url)
  assert.ok(call, `không thấy ${method} ${url}; đã gọi: ${calls.map(c => `${c.method} ${c.url}`).join(', ')}`)
  return call
}

// ─── 1. Quét tĩnh ────────────────────────────────────────────────────────────

const SRC = fileURLToPath(new URL('../src/', import.meta.url))

function sourceFiles(dir) {
  return readdirSync(dir).flatMap(name => {
    const full = join(dir, name)
    if (statSync(full).isDirectory()) return sourceFiles(full)
    return /\.(js|vue)$/.test(name) ? [full] : []
  })
}

/** Tách các đối số cấp cao nhất của lời gọi bắt đầu tại `start` (ngay sau dấu `(`). */
function splitArgs(text, start) {
  const args = []
  let depth = 0, quote = null, cur = ''
  for (let i = start; i < text.length; i++) {
    const ch = text[i]
    if (quote) {
      cur += ch
      if (ch === '\\') { cur += text[++i]; continue }
      if (ch === quote) quote = null
      continue
    }
    if (ch === '"' || ch === "'" || ch === '`') { quote = ch; cur += ch; continue }
    if ('([{'.includes(ch)) depth++
    if (')]}'.includes(ch)) {
      if (depth === 0) { if (cur.trim()) args.push(cur.trim()); return args }
      depth--
    }
    if (ch === ',' && depth === 0) { args.push(cur.trim()); cur = ''; continue }
    cur += ch
  }
  return args
}

/** Tên khoá cấp cao nhất của object literal `{ a, b: 1, ...x }`; null nếu có spread (không biết đủ). */
function literalKeys(text) {
  if (!text?.startsWith('{')) return null
  const keys = []
  for (const part of splitArgs(text, 1)) {
    if (part.startsWith('...')) return null
    const m = part.match(/^([A-Za-z_$][\w$]*)\s*(:|$)/)
    if (m) keys.push(m[1])
  }
  return keys
}

function staticCalls() {
  const found = []
  for (const file of sourceFiles(SRC)) {
    const text = readFileSync(file, 'utf8')
    const re = /\bapi\.(get|post|put|patch|delete)\(/g
    let m
    while ((m = re.exec(text))) {
      const method = m[1].toUpperCase()
      const args = splitArgs(text, m.index + m[0].length)
      const urlArg = args[0] ?? ''
      if (!/^['"`]/.test(urlArg)) continue        // url là biến — store test lo
      const url = urlArg.slice(1, -1).replace(/\$\{[^}]+}/g, '*')
      const hasBody = ['POST', 'PUT', 'PATCH'].includes(method)
      const bodyArg = hasBody ? args[1] : undefined
      const configArg = hasBody ? args[2] : args[1]
      const bodyKeys = literalKeys(bodyArg)
      const paramsText = configArg?.match(/params\s*:\s*(\{[^}]*})/)?.[1]
      const paramKeys = literalKeys(paramsText) ?? []
      found.push({
        where: `${relative(SRC, file)}:${text.slice(0, m.index).split('\n').length}`,
        method, url,
        // body là biến/FormData → không kiểm field ở đây, chỉ kiểm endpoint
        data: bodyKeys ? Object.fromEntries(bodyKeys.map(k => [k, 'x'])) : undefined,
        skipBody: hasBody && !bodyKeys,
        config: { params: Object.fromEntries(paramKeys.map(k => [k, 'x'])) },
      })
    }
  }
  return found
}

test('quét tĩnh: mọi api.<method>(url) trong src gọi endpoint có thật, đúng method, đúng tên field', () => {
  const found = staticCalls()
  assert.ok(found.length > 40, `chỉ quét được ${found.length} lời gọi — regex hỏng?`)
  const errors = found.flatMap(c => {
    const errs = checkCall(c, { skipBody: c.skipBody, partialParams: true, enums: false })
    return errs.map(e => `${c.where}  ${e}`)
  })
  assert.deepEqual(errors, [], '\n' + errors.join('\n'))
})

// ─── 2. Store Giảng viên ─────────────────────────────────────────────────────

test('detai store: danh sách gửi trangThai + phân trang', async () => {
  await useDetaiStore().layDanhSach({ trangThai: 'DRAFT', page: 2 })
  const call = assertContract('GET', '/de-tai')
  assert.deepEqual(call.config.params, { trangThai: 'DRAFT', page: 2, size: 20 })
})

test('detai store: tạo đề tài với payload của TaoDetai.vue', async () => {
  await useDetaiStore().taoDeTai({ tenDeTai: 'X', linhVuc: 'Toán học', kyNckhId: 1, chuongTrinhId: 1, moTa: '' })
  assertContract('POST', '/de-tai')
})

test('detai store: gửi hồ sơ, nộp bổ sung, nộp lại thuyết minh — rồi tải lại chi tiết + can-actions', async () => {
  const s = useDetaiStore()
  await s.guiHoSo(7)
  await s.boSungHoSo(7, { ghiChu: 'Đã bổ sung' })
  await s.nopLaiThuyetMinh(7)
  assertContract('POST', '/de-tai/7/gui-ho-so')
  assert.deepEqual(assertContract('POST', '/de-tai/7/nop-bo-sung').data, { ghiChu: 'Đã bổ sung' })
  assertContract('POST', '/de-tai/7/nop-lai-thuyet-minh')
  assertContract('GET', '/de-tai/7')
  assertContract('GET', '/de-tai/7/can-actions')
  assertContract('GET', '/de-tai/7/ho-so-checklist')   // gửi hồ sơ tải lại checklist
})

test('detai store: phản hồi hợp đồng gửi dongY đúng kiểu boolean', async () => {
  const s = useDetaiStore()
  await s.dongYHopDong(7, {})
  await s.yeuCauChinhSuaHopDong(7, { noiDungGhiChu: 'Sửa kinh phí' })
  const bodies = calls.filter(c => c.url === '/de-tai/7/phan-hoi-hop-dong').map(c => c.data)
  assert.deepEqual(bodies, [{ dongY: true, noiDungGhiChu: undefined }, { dongY: false, noiDungGhiChu: 'Sửa kinh phí' }])
  assertContract('POST', '/de-tai/7/phan-hoi-hop-dong')
})

test('detai store: phản biện đề xuất thêm/xoá', async () => {
  const s = useDetaiStore()
  await s.themPhanBienDeXuat(7, { hoTen: 'A', email: 'a@x.vn', coQuan: 'ĐH' })
  await s.xoaPhanBienDeXuat(7, 3)
  assertContract('POST', '/de-tai/7/phan-bien-de-xuat')
  assertContract('DELETE', '/de-tai/7/phan-bien-de-xuat/3')
})

test('detai store: upload multipart + query deTaiId/loai; xoá tài liệu', async () => {
  const s = useDetaiStore()
  await s.uploadFile(7, pdf(), 'TM_CS')
  await s.xoaTaiLieu(7, 9)
  const up = assertContract('POST', '/files/upload')
  assert.ok(up.data instanceof FormData)
  assert.deepEqual(up.config.params, { deTaiId: 7, loai: 'TM_CS' })
  assertContract('DELETE', '/files/9')
})

test('detai store: nộp báo cáo kết quả multipart reportFile + evidenceFiles', async () => {
  await useDetaiStore().nopBaoCao(7, { reportFile: pdf(), evidenceFiles: [pdf(), pdf()] })
  const call = assertContract('POST', '/topics/7/result-reports')
  assert.equal(call.data.getAll('evidenceFiles').length, 2)
})

// ─── 3. Store Phòng NCKH ─────────────────────────────────────────────────────

test('nckh store: tiếp nhận / yêu cầu bổ sung / từ chối / lập tổ PB', async () => {
  const s = useNckhStore()
  await s.tiepNhan(5)
  await s.yeuCauBoSung(5, { noiDung: 'Thiếu CV', deadlinePhanHoi: '2027-01-10' })
  await s.tuChoiHoSo(5, { lyDo: 'Không phù hợp' })
  await s.lapToPhanBien(5, { thanhVienIds: [3, 4], deadlineNop: '2027-01-20' })
  assertContract('POST', '/de-tai/5/tiep-nhan')
  assertContract('POST', '/de-tai/5/yeu-cau-bo-sung')
  assertContract('POST', '/de-tai/5/tu-choi-ho-so')
  assert.deepEqual(assertContract('POST', '/de-tai/5/lap-to-phan-bien').data.thanhVienIds, [3, 4])
})

test('nckh store: xét duyệt PB — YEU_CAU_SUA gửi nội dung + hạn, CHAP_NHAN thì không', async () => {
  const s = useNckhStore()
  await s.xetDuyetPB(5, { quyetDinh: 'YEU_CAU_SUA', noiDungYeuCauSua: 'Sửa mục 3', deadlineNopLai: '2027-02-01' })
  await s.xetDuyetPB(5, { quyetDinh: 'CHAP_NHAN', noiDungYeuCauSua: 'bỏ qua', deadlineNopLai: '2027-02-01' })
  const bodies = calls.filter(c => c.url === '/de-tai/5/xet-duyet-pb').map(c => c.data)
  assert.deepEqual(bodies[0], { quyetDinh: 'YEU_CAU_SUA', ghiChu: undefined, noiDungYeuCauSua: 'Sửa mục 3', deadlineNopLai: '2027-02-01' })
  assert.deepEqual(bodies[1], { quyetDinh: 'CHAP_NHAN', ghiChu: undefined })
  assertContract('POST', '/de-tai/5/xet-duyet-pb')
})

test('nckh store: soạn HĐ ép kiểu số, tỷ lệ tạm ứng mặc định 0.7; ký HĐ multipart + ngayKy', async () => {
  const s = useNckhStore()
  await s.soanHopDong(5, { kinhPhi: '100000000', ngayBatDau: '2027-01-01', ngayKetThuc: '2027-12-31', tyLeTamUng: '' })
  await s.kyHopDong(5, { fileScan: pdf(), ngayKy: '2027-01-02' })
  assert.deepEqual(assertContract('POST', '/de-tai/5/soan-hop-dong').data,
    { kinhPhi: 100000000, ngayBatDau: '2027-01-01', ngayKetThuc: '2027-12-31', tyLeTamUng: 0.7 })
  assert.deepEqual(assertContract('POST', '/de-tai/5/ky-hop-dong').config.params, { ngayKy: '2027-01-02' })
})

test('nckh store: treo / huỷ / xác nhận đủ điều kiện nghiệm thu', async () => {
  const s = useNckhStore()
  await s.treoDeTai(5, { lyDo: 'Quá hạn' })
  await s.huyDeTai(5, { lyDo: 'Vi phạm' })
  await s.xacNhanDuDkNt(5, { action: 'CONFIRM_ELIGIBLE', feedback: '' })  // ConfirmEligiblePanel.vue
  assertContract('POST', '/de-tai/5/treo')
  assertContract('POST', '/de-tai/5/huy')
  assert.deepEqual(assertContract('PATCH', '/topics/5/confirm-eligible').data, { action: 'CONFIRM_ELIGIBLE', feedback: undefined })
})

test('nckh store: danh sách lọc nhiều trạng thái + baoCaoDaNop', async () => {
  await useNckhStore().layDanhSach({ trangThai: 'DANG_THUC_HIEN', baoCaoDaNop: true })
  assert.deepEqual(assertContract('GET', '/de-tai').config.params,
    { trangThai: 'DANG_THUC_HIEN', baoCaoDaNop: true, page: 0, size: 20 })
})

// ─── 4. Store tổ phản biện ───────────────────────────────────────────────────

test('pb store: nộp kết quả trim nhận xét', async () => {
  const s = usePBStore()
  await s.layDanhSachAssigned()
  await s.nopKetQua(5, { ketQua: 'CAN_SUA', nhanXet: '  Cần bổ sung  ' })
  assert.deepEqual(assertContract('POST', '/de-tai/5/nop-ket-qua-pb').data, { ketQua: 'CAN_SUA', nhanXet: 'Cần bổ sung' })
  assert.equal(assertContract('GET', '/de-tai').config.params.trangThai, 'DANG_PHAN_BIEN')
})

// ─── 5. Tạm ứng / gia hạn / điều chỉnh dự toán (payload do component dựng) ─

test('tạm ứng: GV tạo (CreateAdvanceModal.vue), kế toán duyệt (ReviewAdvancePanel.vue)', async () => {
  const s = useTamUngStore()
  await s.layDanhSach(5)
  assert.equal((await s.taoDeNghi(5, { amount: 30000000, purpose: 'Mua vật tư' })).ok, true)
  assert.equal((await s.duyetDeNghi(11, { decision: 'APPROVED', feedback: undefined })).ok, true)
  assertContract('GET', '/topics/5/advances')
  assertContract('POST', '/topics/5/advances')
  assertContract('PATCH', '/advances/11/review')
})

test('gia hạn: GV tạo (CreateExtensionModal.vue)', async () => {
  const s = useGiaHanStore()
  await s.layDanhSach(5)
  assert.equal((await s.taoDeNghi(5, { proposedEndDate: '2028-01-31', reason: 'Chậm thiết bị' })).ok, true)
  assertContract('GET', '/topics/5/extensions')
  assertContract('POST', '/topics/5/extensions')
})

test('điều chỉnh dự toán: GV tạo (CreateAdjustmentForm.vue) và rút', async () => {
  const s = useBudgetStore()
  await s.layDanhSach(5)
  const payload = {
    basedOnVersion: 1,
    reason: 'Đổi hạng mục',
    items: [{ itemName: 'Thiết bị', oldAmount: 10000000, newAmount: 15000000 }],
  }
  assert.equal((await s.taoDeNghi(5, payload)).ok, true)
  await s.rutDeNghi(8)
  assertContract('GET', '/topics/5/budget-adjustments')
  assertContract('POST', '/topics/5/budget-adjustments')
  assertContract('DELETE', '/budget-adjustments/8')
})
