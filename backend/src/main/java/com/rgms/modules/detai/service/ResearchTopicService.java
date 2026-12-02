package com.rgms.modules.detai.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.entity.DocumentStage;
import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import com.rgms.modules.admin.repo.KyNckhRepository;
import com.rgms.modules.detai.dto.*;
import com.rgms.modules.detai.entity.*;
import com.rgms.modules.detai.fsm.FsmService;
import com.rgms.modules.detai.fsm.guards.GvDaDongYHopDongGuard;
import com.rgms.modules.detai.fsm.guards.HoSoHopLeGuard;
import com.rgms.modules.detai.fsm.guards.TatCaPBDaNopGuard;
import com.rgms.modules.detai.fsm.guards.ToPhanBienHopLeGuard;
import com.rgms.modules.detai.mapper.DeTaiMapper;
import com.rgms.modules.detai.repo.*;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.files.mapper.TaiLieuMapper;
import com.rgms.modules.files.repo.TaiLieuRepository;
import com.rgms.modules.files.service.FileUploadService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.detai.repo.DetaiNguoiDungRepository;
import com.rgms.shared.enums.TopicEvent;
import com.rgms.shared.enums.TopicState;
import com.rgms.shared.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.LinkedHashMap;

/** ResearchTopicService — Nghiệp vụ đề tài NCKH (Phase 1).
 *  BR-15: Mọi thay đổi status PHẢI đi qua fsmService.transition(). */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ResearchTopicService {

    private static final String ROLE_GIANG_VIEN   = "GIANG_VIEN";
    private static final String ROLE_NCKH         = "NCKH";
    private static final String ROLE_TO_PHAN_BIEN = "TO_PHAN_BIEN";
    private static final String LOAI_THUYET_MINH  = "THUYET_MINH";
    private static final String FB_BO_SUNG_HO_SO  = "BO_SUNG_HO_SO";
    private static final String FB_KET_QUA_PB     = "KET_QUA_PB";
    private static final String FB_HOP_DONG       = "HOP_DONG";
    private static final String FB_CHO_XU_LY      = "CHO_XU_LY";
    private static final String FB_DA_XU_LY       = "DA_XU_LY";
    private static final String KQ_CHUA_CO        = "CHUA_CO";
    private static final String KQ_CHUA_NOP       = "CHUA_NOP";
    private static final String KQ_CHAP_NHAN      = "CHAP_NHAN";
    private static final String KQ_CAN_SUA        = "CAN_SUA";
    private static final String KQ_TU_CHOI        = "TU_CHOI";
    private static final String QD_YEU_CAU_SUA    = "YEU_CAU_SUA";
    private static final String HD_CHO_PHAN_HOI   = "CHO_PHAN_HOI";
    private static final String HD_CHO_KY         = "CHO_KY";
    private static final String HD_DA_KY          = "DA_KY";
    private static final String HD_YEU_CAU_SUA    = "YEU_CAU_SUA";

    private final FsmService                    fsmService;
    private final DeTaiRepository               deTaiRepository;
    private final KyNckhRepository              kyNckhRepository;
    private final ResearchProgramRepository     researchProgramRepository;
    private final HoSoRequirementService        hoSoRequirementService;
    private final DetaiNguoiDungRepository      nguoiDungRepository;
    private final TaiLieuRepository             taiLieuRepository;
    private final AuditLogRepository            auditLogRepository;
    private final PhanBienDeXuatRepository      phanBienDeXuatRepository;
    private final FeedbackRepository            feedbackRepository;
    private final ToPhanBienRepository          toPhanBienRepository;
    private final ThanhVienToPhanBienRepository thanhVienToPhanBienRepository;
    private final HopDongRepository             hopDongRepository;
    private final DeTaiMapper                   deTaiMapper;
    private final TaiLieuMapper                 taiLieuMapper;
    private final FileUploadService             fileUploadService;
    private final EmailService                  emailService;
    // FSM guards — gọi ở đầu nghiệp vụ, trước mọi side-effect
    private final HoSoHopLeGuard                hoSoHopLeGuard;
    private final ToPhanBienHopLeGuard          toPhanBienHopLeGuard;
    private final TatCaPBDaNopGuard             tatCaPBDaNopGuard;
    private final GvDaDongYHopDongGuard         gvDaDongYHopDongGuard;

    // 1. TẠO ĐỀ TÀI → DRAFT
    public DeTaiResponse taoDeTai(TaoDeTaiRequest req, Long gvId) {
        NguoiDung gv = loadUser(gvId);
        requireRole(gv, ROLE_GIANG_VIEN);
        KyNckh ky = kyNckhRepository.findById(req.getKyNckhId())
                .orElseThrow(() -> new BusinessException("Kỳ NCKH không tồn tại.", HttpStatus.BAD_REQUEST));
        if (ky.getTrangThai() != CycleStatus.DANG_MO)
            throw new BusinessException("Kỳ NCKH đã đóng.", HttpStatus.BAD_REQUEST);
        // F-AD-03 BR-01: đề tài thuộc một Chương trình NCKH đang hoạt động
        ResearchProgram chuongTrinh = researchProgramRepository.findById(req.getChuongTrinhId())
                .orElseThrow(() -> new BusinessException("Chương trình NCKH không tồn tại.", HttpStatus.BAD_REQUEST));
        if (chuongTrinh.getStatus() != ResearchProgramStatus.ACTIVE)
            throw new BusinessException("Chương trình NCKH đã ngưng hoạt động.", HttpStatus.BAD_REQUEST);
        DeTai dt = new DeTai();
        dt.setMaSo(generateMaSo()); dt.setTenDeTai(req.getTenDeTai().trim());
        dt.setMoTa(req.getMoTa()); dt.setLinhVuc(req.getLinhVuc());
        dt.setStatus(TopicState.DRAFT); dt.setChuNhiem(gv);
        dt.setKyNckh(ky); dt.setDonVi(gv.getDonVi()); dt.setChuongTrinh(chuongTrinh);
        DeTai saved = deTaiRepository.save(dt);
        recordAudit(saved, "TAO_DE_TAI", gvId, null, TopicState.DRAFT.name(), "Khởi tạo nháp");
        return deTaiMapper.toResponse(saved);
    }

    // 1b. CẬP NHẬT THÔNG TIN CƠ BẢN (DRAFT only)
    public DeTaiResponse capNhatDeTai(Long id, CapNhatDeTaiRequest req, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id);
        requireOwner(dt, gvId);
        requireState(dt, TopicState.DRAFT);
        dt.setTenDeTai(req.getTenDeTai().trim());
        dt.setMoTa(req.getMoTa());
        dt.setLinhVuc(req.getLinhVuc());
        DeTai saved = deTaiRepository.save(dt);
        recordAudit(saved, "CAP_NHAT_DE_TAI", gvId, TopicState.DRAFT.name(), TopicState.DRAFT.name(),
                "Cập nhật thông tin cơ bản");
        return deTaiMapper.toResponse(saved);
    }

    // 2. DANH SÁCH
    @Transactional(readOnly = true)
    public PageDeTaiResponse danhSach(String trangThai, Pageable pg, CustomUserDetails cur) {
        TopicState statusFilter = null;
        if (StringUtils.hasText(trangThai)) {
            try {
                statusFilter = TopicState.valueOf(trangThai.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new BusinessException("Trạng thái không hợp lệ: " + trangThai, HttpStatus.BAD_REQUEST);
            }
        }
        Page<DeTai> page = ROLE_GIANG_VIEN.equals(cur.getRole())
                ? (statusFilter == null
                        ? deTaiRepository.findByChuNhiem_Id(cur.getId(), pg)
                        : deTaiRepository.findByChuNhiem_IdAndStatus(cur.getId(), statusFilter, pg))
                : (statusFilter == null
                        ? deTaiRepository.findAll(pg)
                        : deTaiRepository.findByStatus(statusFilter, pg));
        return PageDeTaiResponse.builder()
                .content(page.getContent().stream().map(deTaiMapper::toResponse).toList())
                .totalElements(page.getTotalElements()).totalPages(page.getTotalPages())
                .page(page.getNumber()).build();
    }

    // 3. CHI TIẾT
    @Transactional(readOnly = true)
    public DeTaiDetailResponse layChiTiet(Long id, CustomUserDetails cur) {
        DeTai dt = loadDeTai(id);
        if (ROLE_GIANG_VIEN.equals(cur.getRole()) && !dt.getChuNhiem().getId().equals(cur.getId()))
            throw new AccessDeniedException("Bạn không có quyền xem đề tài này.");
        var tl = taiLieuRepository.findByDeTaiIdOrderByUploadedAtDesc(id)
                .stream().map(taiLieuMapper::toResponse).toList();
        var logs = auditLogRepository.findByDeTai_IdOrderByThoiGianAsc(id);
        var entries = logs.stream().map(deTaiMapper::toAuditLogEntry).toList();

        // B5-1: Load hợp đồng + tổ phản biện data cho FE guard fields
        HopDong hd = hopDongRepository.findByDeTaiId(id).orElse(null);
        List<ThanhVienToPhanBien> tvList = thanhVienToPhanBienRepository
                .findByToPhanBien_DeTaiId(id);
        boolean hasOpenHdFeedback = feedbackRepository
                .findFirstByDeTaiIdAndLoaiAndTrangThaiOrderByCreatedAtDesc(id, FB_HOP_DONG, FB_CHO_XU_LY)
                .isPresent();

        return deTaiMapper.toDetailResponse(dt, tl, entries, hd, tvList, hasOpenHdFeedback);
    }

    // 3b. CHECKLIST HỒ SƠ ĐĂNG KÝ (F-AD-03 BR-01/BR-02)
    @Transactional(readOnly = true)
    public HoSoChecklistResponse layChecklistHoSo(Long id, CustomUserDetails cur) {
        DeTai dt = loadDeTai(id);
        if (ROLE_GIANG_VIEN.equals(cur.getRole()) && !dt.getChuNhiem().getId().equals(cur.getId()))
            throw new AccessDeniedException("Bạn không có quyền xem đề tài này.");
        return hoSoRequirementService.buildChecklist(dt, DocumentStage.DANG_KY);
    }

    // 4. THÊM PHẢN BIỆN ĐỀ XUẤT
    public PhanBienDeXuatResponse themPhanBienDeXuat(Long id, PhanBienDeXuatRequest req, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id); requireOwner(dt, gvId); requireState(dt, TopicState.DRAFT);
        PhanBienDeXuat pb = new PhanBienDeXuat();
        pb.setDeTai(dt); pb.setHoTen(req.getHoTen().trim());
        pb.setEmail(trimToNull(req.getEmail())); pb.setCoQuan(trimToNull(req.getCoQuan()));
        PhanBienDeXuat sv = phanBienDeXuatRepository.save(pb);
        recordAudit(dt, "THEM_PHAN_BIEN_DE_XUAT", gvId, null, null, "Thêm PB: " + sv.getHoTen());
        return toPhanBienDeXuatResponse(sv);
    }

    // 5. GỬI HỒ SƠ [FSM: GV_GUI_HO_SO]
    public DeTaiResponse guiHoSo(Long id, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id); requireOwner(dt, gvId); requireState(dt, TopicState.DRAFT);
        hoSoHopLeGuard.check(id, gvId);   // GĐ 1.2: đủ tài liệu theo Quy định hồ sơ + đủ phản biện đề xuất
        DeTai saved = fsmService.transition(id, TopicEvent.GV_GUI_HO_SO, gvId);
        // F-AD-03 BR-02: chốt quy định DANG_KY tại thời điểm nộp
        hoSoRequirementService.snapshotIfAbsent(saved, DocumentStage.DANG_KY);
        notifyNckh("QLNCKH - Hồ sơ mới chờ xem xét", saved, "Có hồ sơ đề tài mới.");
        return deTaiMapper.toResponse(saved);
    }

    // 6. TIẾP NHẬN [FSM: PNCKH_TIEP_NHAN]
    public DeTaiResponse tiepNhan(Long id, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        requireState(loadDeTai(id), TopicState.CHO_PNCKH_XEM_XET);
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_TIEP_NHAN, nckhId);
        notifyOwner(saved, "QLNCKH - Hồ sơ đã được tiếp nhận", "Hồ sơ đề tài đã được tiếp nhận để sơ thẩm.");
        return deTaiMapper.toResponse(saved);
    }

    // 7. YÊU CẦU BỔ SUNG [FSM: PNCKH_YEU_CAU_BO_SUNG]
    public DeTaiResponse yeuCauBoSung(Long id, YeuCauBoSungRequest req, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        DeTai dt = loadDeTai(id); requireState(dt, TopicState.DANG_XEM_XET_BOI_PNCKH);
        Feedback fb = new Feedback();
        fb.setDeTaiId(dt.getId()); fb.setLoai(FB_BO_SUNG_HO_SO); fb.setNoiDung(req.getNoiDung().trim());
        fb.setDeadlinePhanHoi(toEndOfDay(req.getDeadlinePhanHoi()));
        fb.setTrangThai(FB_CHO_XU_LY); fb.setNguoiTaoId(nckhId);
        feedbackRepository.save(fb);
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_YEU_CAU_BO_SUNG, nckhId);
        notifyOwner(saved, "QLNCKH - Yêu cầu bổ sung hồ sơ", "Hạn: " + req.getDeadlinePhanHoi() + ".");
        return deTaiMapper.toResponse(saved);
    }

    // 8. GV NỘP BỔ SUNG [FSM: GV_NOP_BO_SUNG]
    public DeTaiResponse gvNopBoSung(Long id, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id); requireOwner(dt, gvId); requireState(dt, TopicState.CHO_BO_SUNG_HO_SO);
        Feedback fb = loadOpenFeedback(id, FB_BO_SUNG_HO_SO);
        requireBeforeDeadline(fb.getDeadlinePhanHoi(), "Đã quá hạn nộp bổ sung.");
        fb.setTrangThai(FB_DA_XU_LY); feedbackRepository.save(fb);
        DeTai saved = fsmService.transition(id, TopicEvent.GV_NOP_BO_SUNG, gvId);
        notifyNckh("QLNCKH - GV đã nộp bổ sung", saved, "GV đã nộp bổ sung hồ sơ.");
        return deTaiMapper.toResponse(saved);
    }
    // ══════════════════════════════════════════════════════════════════════════
    // 9. TỪ CHỐI HỒ SƠ: DANG_XEM_XET → BI_TU_CHOI  [FSM: PNCKH_TU_CHOI]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse tuChoiHoSo(Long id, TuChoiHoSoRequest req, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        requireState(loadDeTai(id), TopicState.DANG_XEM_XET_BOI_PNCKH);
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_TU_CHOI, nckhId);
        notifyOwner(saved, "QLNCKH - Hồ sơ bị từ chối",
                "Hồ sơ bị từ chối ở bước sơ thẩm. Lý do: " + req.getLyDo().trim());
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 10. LẬP TỔ PB: DANG_XEM_XET → DANG_PHAN_BIEN  [FSM: PNCKH_LAP_TO_PB]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse lapToPhanBien(Long id, LapToPhanBienRequest req, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        DeTai dt = loadDeTai(id);
        requireState(dt, TopicState.DANG_XEM_XET_BOI_PNCKH);

        Set<Long> ids = new HashSet<>(req.getThanhVienIds());
        if (ids.isEmpty())
            throw new BusinessException("Danh sách thành viên PB không được rỗng.", HttpStatus.BAD_REQUEST);
        if (toPhanBienRepository.existsByDeTaiId(id))
            throw new BusinessException("Đề tài đã được lập tổ phản biện.", HttpStatus.CONFLICT);

        List<NguoiDung> members = nguoiDungRepository.findByIdIn(ids);
        if (members.size() != ids.size())
            throw new BusinessException("Có người dùng không tồn tại trong danh sách.", HttpStatus.BAD_REQUEST);
        if (members.stream().anyMatch(m -> !ROLE_TO_PHAN_BIEN.equals(m.getVaiTro())))
            throw new BusinessException("Tất cả thành viên PB phải có vai trò TO_PHAN_BIEN.", HttpStatus.BAD_REQUEST);

        ToPhanBien tpb = new ToPhanBien();
        tpb.setDeTai(dt);
        tpb.setDeadlineNop(req.getDeadlineNop());
        tpb.setKetQuaTongHop(KQ_CHUA_CO);
        ToPhanBien savedTpb = toPhanBienRepository.save(tpb);

        members.forEach(m -> {
            ThanhVienToPhanBien tv = new ThanhVienToPhanBien();
            tv.setToPhanBien(savedTpb); tv.setNguoiDung(m); tv.setKetQua(KQ_CHUA_NOP);
            thanhVienToPhanBienRepository.save(tv);
        });

        toPhanBienHopLeGuard.check(id, nckhId);   // GĐ 1.4 GUARD-4
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_LAP_TO_PB, nckhId);
        members.forEach(m -> notifyUser(m, saved, "QLNCKH - Mời phản biện đề tài",
                "Thầy/cô được phân công phản biện. Hạn nộp: " + req.getDeadlineNop() + "."));
        notifyOwner(saved, "QLNCKH - Đề tài chuyển sang phản biện",
                "Đề tài của thầy/cô đã chuyển sang giai đoạn phản biện.");
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 11. PB NỘP KẾT QUẢ (không đổi state DeTai)
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse pbNopKetQua(Long id, KetQuaPBRequest req, Long pbId) {
        requireRole(loadUser(pbId), ROLE_TO_PHAN_BIEN);
        DeTai dt = loadDeTai(id);
        requireState(dt, TopicState.DANG_PHAN_BIEN);
        String kq = normalizeCode(req.getKetQua(), Set.of(KQ_CHAP_NHAN, KQ_CAN_SUA, KQ_TU_CHOI),
                "Kết quả phản biện không hợp lệ.");
        ThanhVienToPhanBien tv = thanhVienToPhanBienRepository
                .findByToPhanBien_DeTaiIdAndNguoiDung_Id(id, pbId)
                .orElseThrow(() -> new AccessDeniedException("Bạn không thuộc tổ phản biện của đề tài này."));
        if (!KQ_CHUA_NOP.equals(tv.getKetQua()))
            throw new BusinessException("Thành viên PB đã nộp kết quả trước đó.", HttpStatus.CONFLICT);
        requireBeforeDeadline(tv.getToPhanBien().getDeadlineNop(), "Đã quá hạn nộp kết quả phản biện.");
        tv.setKetQua(kq); tv.setNhanXet(req.getNhanXet().trim()); tv.setNgayNop(LocalDateTime.now());
        thanhVienToPhanBienRepository.save(tv);
        recordAudit(dt, "PB_NOP_KET_QUA", pbId, TopicState.DANG_PHAN_BIEN.name(), TopicState.DANG_PHAN_BIEN.name(),
                "Thành viên PB nộp kết quả: " + kq);
        notifyNckh("QLNCKH - Thành viên PB đã nộp kết quả", dt, "Một thành viên tổ PB đã nộp kết quả đánh giá.");
        return deTaiMapper.toResponse(dt);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 12. XÉT DUYỆT KQ PB  [FSM: PNCKH_ACCEPT_PB | PNCKH_YEU_CAU_SUA_TM | PNCKH_TU_CHOI]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse xetDuyetPB(Long id, XetDuyetPBRequest req, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        DeTai dt = loadDeTai(id);
        requireState(dt, TopicState.DANG_PHAN_BIEN);
        tatCaPBDaNopGuard.check(id, nckhId);   // GĐ 1.5 GUARD-3
        ToPhanBien tpb = toPhanBienRepository.findByDeTaiId(id)
                .orElseThrow(() -> new BusinessException("Đề tài chưa có tổ phản biện.", HttpStatus.BAD_REQUEST));

        String qd = normalizeCode(req.getQuyetDinh(), Set.of(KQ_CHAP_NHAN, QD_YEU_CAU_SUA, KQ_TU_CHOI),
                "Quyết định xét duyệt không hợp lệ.");

        if (KQ_CHAP_NHAN.equals(qd)) {
            tpb.setKetQuaTongHop(KQ_CHAP_NHAN); toPhanBienRepository.save(tpb);
            DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_ACCEPT_PB, nckhId);
            notifyOwner(saved, "QLNCKH - Kết quả PB được chấp nhận",
                    "Kết quả phản biện chấp nhận. Đề tài chuyển sang lập hợp đồng.");
            return deTaiMapper.toResponse(saved);
        }

        if (QD_YEU_CAU_SUA.equals(qd)) {
            String nd = requireText(req.getNoiDungYeuCauSua(), "Nội dung yêu cầu sửa là bắt buộc.");
            if (req.getDeadlineNopLai() == null)
                throw new BusinessException("Deadline nộp lại là bắt buộc khi yêu cầu sửa.", HttpStatus.BAD_REQUEST);
            tpb.setKetQuaTongHop(KQ_CAN_SUA); toPhanBienRepository.save(tpb);
            Feedback fb = new Feedback();
            fb.setDeTaiId(dt.getId()); fb.setLoai(FB_KET_QUA_PB); fb.setNoiDung(nd);
            fb.setDeadlinePhanHoi(toEndOfDay(req.getDeadlineNopLai()));
            fb.setTrangThai(FB_CHO_XU_LY); fb.setNguoiTaoId(nckhId);
            feedbackRepository.save(fb);
            DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_YEU_CAU_SUA_TM, nckhId);
            notifyOwner(saved, "QLNCKH - Yêu cầu chỉnh sửa thuyết minh",
                    "Hội đồng yêu cầu chỉnh sửa TM. Hạn nộp lại: " + req.getDeadlineNopLai() + ".");
            return deTaiMapper.toResponse(saved);
        }

        tpb.setKetQuaTongHop(KQ_TU_CHOI); toPhanBienRepository.save(tpb);
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_TU_CHOI, nckhId);
        notifyOwner(saved, "QLNCKH - Đề tài bị từ chối sau PB", "Đề tài bị từ chối sau xét duyệt kết quả PB.");
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 13. GV NỘP LẠI THUYẾT MINH: CHO_CHINH_SUA → DANG_PHAN_BIEN  [FSM: GV_NOP_SUA_TM]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse gvNopLaiThuyetMinh(Long id, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id);
        requireOwner(dt, gvId);
        requireState(dt, TopicState.CHO_CHINH_SUA_THUYET_MINH);
        Feedback fb = loadOpenFeedback(id, FB_KET_QUA_PB);
        requireBeforeDeadline(fb.getDeadlinePhanHoi(), "Đã quá hạn nộp lại thuyết minh.");
        if (!taiLieuRepository.existsByDeTaiIdAndLoaiFileAndUploadedAtAfter(id, LOAI_THUYET_MINH, fb.getCreatedAt()))
            throw new BusinessException("Vui lòng upload thuyết minh đã chỉnh sửa trước khi nộp lại.", HttpStatus.BAD_REQUEST);
        fb.setTrangThai(FB_DA_XU_LY); feedbackRepository.save(fb);
        DeTai saved = fsmService.transition(id, TopicEvent.GV_NOP_SUA_TM, gvId);
        notifyNckh("QLNCKH - GV đã nộp lại thuyết minh", saved, "Giảng viên đã nộp lại TM chỉnh sửa.");
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 14. SOẠN HỢP ĐỒNG (không đổi state DeTai — tạo HopDong entity)
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse soanHopDong(Long id, SoanHopDongRequest req, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        DeTai dt = loadDeTai(id);
        requireState(dt, TopicState.DANG_LAP_HOP_DONG);
        if (req.getNgayKetThuc().isBefore(req.getNgayBatDau()))
            throw new BusinessException("Ngày kết thúc không được trước ngày bắt đầu.", HttpStatus.BAD_REQUEST);
        if (hopDongRepository.existsByDeTaiId(id))
            throw new BusinessException("Đề tài đã có hợp đồng.", HttpStatus.CONFLICT);
        HopDong hd = new HopDong();
        hd.setDeTaiId(dt.getId()); hd.setKinhPhi(req.getKinhPhi());
        hd.setNgayBatDau(req.getNgayBatDau()); hd.setNgayKetThuc(req.getNgayKetThuc());
        hd.setTyLeTamUng(req.getTyLeTamUng()); hd.setTrangThaiHopDong(HD_CHO_PHAN_HOI);
        hopDongRepository.save(hd);
        recordAudit(dt, "SOAN_HOP_DONG", nckhId, TopicState.DANG_LAP_HOP_DONG.name(),
                TopicState.DANG_LAP_HOP_DONG.name(), "Phòng NCKH soạn dự thảo hợp đồng");
        notifyOwner(dt, "QLNCKH - Có dự thảo hợp đồng", "Phòng NCKH đã soạn dự thảo hợp đồng, vui lòng xem xét.");
        return deTaiMapper.toResponse(dt);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 15. PHẢN HỒI HỢP ĐỒNG (GV đồng ý/không đồng ý — không đổi state DeTai)
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse phanHoiHopDong(Long id, PhanHoiHopDongRequest req, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id);
        requireOwner(dt, gvId);
        requireState(dt, TopicState.DANG_LAP_HOP_DONG);
        HopDong hd = loadHopDong(id);
        requireHopDongState(hd, HD_CHO_PHAN_HOI);

        if (Boolean.TRUE.equals(req.getDongY())) {
            hd.setTrangThaiHopDong(HD_CHO_KY); hopDongRepository.save(hd);
            dt.setGvDaDongYHopDong(true); deTaiRepository.save(dt);
            recordAudit(dt, "GV_DONG_Y_HOP_DONG", gvId, TopicState.DANG_LAP_HOP_DONG.name(),
                    TopicState.DANG_LAP_HOP_DONG.name(), "GV đồng ý dự thảo HĐ");
            notifyNckh("QLNCKH - GV đã đồng ý dự thảo HĐ", dt, "Giảng viên đồng ý, có thể tiến hành ký HĐ.");
            return deTaiMapper.toResponse(dt);
        }

        String gc = requireText(req.getNoiDungGhiChu(), "Nội dung góp ý là bắt buộc khi không đồng ý.");
        hd.setTrangThaiHopDong(HD_YEU_CAU_SUA); hopDongRepository.save(hd);
        dt.setGvDaDongYHopDong(false); deTaiRepository.save(dt);
        Feedback fb = new Feedback();
        fb.setDeTaiId(dt.getId()); fb.setLoai(FB_HOP_DONG); fb.setNoiDung(gc);
        fb.setTrangThai(FB_CHO_XU_LY); fb.setNguoiTaoId(gvId);
        feedbackRepository.save(fb);
        recordAudit(dt, "GV_PHAN_HOI_HOP_DONG", gvId, TopicState.DANG_LAP_HOP_DONG.name(),
                TopicState.DANG_LAP_HOP_DONG.name(), gc);
        notifyNckh("QLNCKH - GV có góp ý dự thảo HĐ", dt, "GV có góp ý: " + gc);
        return deTaiMapper.toResponse(dt);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 16. KÝ HỢP ĐỒNG: DANG_LAP → DANG_THUC_HIEN  [FSM: HAI_BEN_KY_HD]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse kyHopDong(Long id, MultipartFile fileScan, LocalDate ngayKy, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        DeTai dt = loadDeTai(id);
        requireState(dt, TopicState.DANG_LAP_HOP_DONG);
        HopDong hd = loadHopDong(id);
        requireHopDongState(hd, HD_CHO_KY);
        gvDaDongYHopDongGuard.check(id, nckhId);   // GĐ 1.6 GUARD-2
        String path = fileUploadService.saveContractScan(fileScan, id);
        hd.setFileScanPath(path); hd.setNgayKy(ngayKy); hd.setTrangThaiHopDong(HD_DA_KY);
        hopDongRepository.save(hd);
        DeTai saved = fsmService.transition(id, TopicEvent.HAI_BEN_KY_HD, nckhId);
        notifyOwner(saved, "QLNCKH - Đề tài đã ký hợp đồng",
                "Chúc mừng, đề tài đã ký HĐ và chuyển sang giai đoạn thực hiện.");
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 17. GV RÚT ĐỀ TÀI  [FSM: GV_RUT]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse gvRutDeTai(Long id, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        requireOwner(loadDeTai(id), gvId);
        DeTai saved = fsmService.transition(id, TopicEvent.GV_RUT, gvId);
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 18. SCHEDULER: AUTO TREO  [FSM: HE_THONG_TREO]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTai autoTreoDeTai(Long id, Long systemActorId) {
        return fsmService.transition(id, TopicEvent.HE_THONG_TREO, systemActorId);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 19. CAN ACTIONS — Danh sách hành động khả dụng (RT-01)
    // ═══════════════════════════════════════════════════════════════════════════
    @Transactional(readOnly = true)
    public Map<String, Boolean> getCanActions(Long deTaiId, CustomUserDetails cur) {
        DeTai dt = loadDeTai(deTaiId);
        String role = cur.getRole();
        Long userId = cur.getId();
        boolean isOwner = dt.getChuNhiem() != null && dt.getChuNhiem().getId().equals(userId);
        TopicState state = dt.getStatus();

        boolean hasTM = taiLieuRepository.existsByDeTaiIdAndLoaiFile(deTaiId, LOAI_THUYET_MINH);
        // DRAFT: điều kiện gửi hồ sơ theo Quy định hồ sơ động (F-AD-03 BR-01)
        boolean hoSoDangKyDu = state == TopicState.DRAFT
                && hoSoRequirementService.buildChecklist(dt, DocumentStage.DANG_KY).isDaDuDieuKien();
        HopDong hd = hopDongRepository.findByDeTaiId(deTaiId).orElse(null);
        String hdStatus = hd != null ? hd.getTrangThaiHopDong() : null;
        boolean gvDaDongY = Set.of(HD_CHO_KY, HD_DA_KY).contains(hdStatus);
        boolean hasHdFeedback = feedbackRepository
                .findFirstByDeTaiIdAndLoaiAndTrangThaiOrderByCreatedAtDesc(deTaiId, FB_HOP_DONG, FB_CHO_XU_LY)
                .isPresent();

        // PB membership check for TO_PHAN_BIEN role
        boolean isPbMember = false;
        boolean pbChuaNop = false;
        boolean hasPbMembers = false;
        if (toPhanBienRepository.existsByDeTaiId(deTaiId)) {
            hasPbMembers = true;
            var tvOpt = thanhVienToPhanBienRepository
                    .findByToPhanBien_DeTaiIdAndNguoiDung_Id(deTaiId, userId);
            if (tvOpt.isPresent()) {
                isPbMember = true;
                pbChuaNop = KQ_CHUA_NOP.equals(tvOpt.get().getKetQua());
            }
        }

        Map<String, Boolean> actions = new LinkedHashMap<>();
        actions.put("guiHoSo", ROLE_GIANG_VIEN.equals(role) && isOwner
                && ((state == TopicState.DRAFT && hoSoDangKyDu)
                    || (state == TopicState.CHO_CHINH_SUA_THUYET_MINH && hasTM)));
        actions.put("boSungHoSo", ROLE_GIANG_VIEN.equals(role) && isOwner
                && state == TopicState.CHO_BO_SUNG_HO_SO);
        actions.put("xoaTaiLieu", ROLE_GIANG_VIEN.equals(role) && isOwner
                && state == TopicState.DRAFT);
        actions.put("xemHopDong", ROLE_GIANG_VIEN.equals(role) && isOwner
                && Set.of(TopicState.DANG_LAP_HOP_DONG, TopicState.DANG_THUC_HIEN).contains(state));
        actions.put("tiepNhan", ROLE_NCKH.equals(role)
                && state == TopicState.CHO_PNCKH_XEM_XET);
        actions.put("yeuCauBoSung", ROLE_NCKH.equals(role)
                && state == TopicState.DANG_XEM_XET_BOI_PNCKH);
        actions.put("tuChoiHoSo", ROLE_NCKH.equals(role)
                && state == TopicState.DANG_XEM_XET_BOI_PNCKH);
        actions.put("lapToPhanBien", ROLE_NCKH.equals(role)
                && state == TopicState.DANG_XEM_XET_BOI_PNCKH);
        actions.put("nopKetQuaPB", ROLE_TO_PHAN_BIEN.equals(role)
                && state == TopicState.DANG_PHAN_BIEN && isPbMember && pbChuaNop);
        actions.put("xetDuyetPB", ROLE_NCKH.equals(role)
                && state == TopicState.DANG_PHAN_BIEN && hasPbMembers);
        actions.put("soanHopDong", ROLE_NCKH.equals(role)
                && state == TopicState.DANG_LAP_HOP_DONG
                && (hdStatus == null || Set.of("CHUA_SOAN", "CAN_SUA", HD_YEU_CAU_SUA).contains(hdStatus)));
        actions.put("kyHopDong", ROLE_NCKH.equals(role)
                && state == TopicState.DANG_LAP_HOP_DONG
                && HD_CHO_KY.equals(hdStatus) && gvDaDongY && !hasHdFeedback);
        actions.put("dongYHopDong", ROLE_GIANG_VIEN.equals(role) && isOwner
                && state == TopicState.DANG_LAP_HOP_DONG
                && Set.of("CHO_GV_XEM", HD_CHO_PHAN_HOI).contains(hdStatus)
                && !gvDaDongY && !hasHdFeedback);
        actions.put("rutDeTai", ROLE_GIANG_VIEN.equals(role) && isOwner
                && Set.of(TopicState.DRAFT, TopicState.CHO_PNCKH_XEM_XET,
                    TopicState.DANG_XEM_XET_BOI_PNCKH, TopicState.CHO_BO_SUNG_HO_SO).contains(state));

        return actions;
    }

    // â”€â”€ Private helpers â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private String generateMaSo() {
        long seq = deTaiRepository.nextMaSoSequence();
        return "NCKH-" + Year.now().getValue() + "-" + String.format("%04d", seq);
    }

    private DeTai loadDeTai(Long id) {
        return deTaiRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Đề tài", "id", id));
    }

    private NguoiDung loadUser(Long id) {
        return nguoiDungRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Người dùng", "id", id));
    }

    private HopDong loadHopDong(Long deTaiId) {
        return hopDongRepository.findByDeTaiId(deTaiId)
                .orElseThrow(() -> new BusinessException("Đề tài chưa có hợp đồng.", HttpStatus.BAD_REQUEST));
    }

    private Feedback loadOpenFeedback(Long deTaiId, String loai) {
        return feedbackRepository
                .findFirstByDeTaiIdAndLoaiAndTrangThaiOrderByCreatedAtDesc(deTaiId, loai, FB_CHO_XU_LY)
                .orElseThrow(() -> new BusinessException("Không tìm thấy yêu cầu phản hồi đang chờ.", HttpStatus.BAD_REQUEST));
    }

    private void requireRole(NguoiDung actor, String role) {
        if (!role.equals(actor.getVaiTro()))
            throw new AccessDeniedException("Vai trò không hợp lệ cho thao tác này.");
    }

    private void requireOwner(DeTai dt, Long userId) {
        if (dt.getChuNhiem() == null || !dt.getChuNhiem().getId().equals(userId))
            throw new AccessDeniedException("Bạn không phải chủ nhiệm đề tài này.");
    }

    private void requireState(DeTai dt, TopicState expected) {
        if (dt.getStatus() != expected)
            throw new BusinessException("Trạng thái hiện tại [" + dt.getStatus()
                    + "] không hợp lệ cho thao tác này.", HttpStatus.CONFLICT);
    }

    private void requireHopDongState(HopDong hd, String expected) {
        if (!expected.equals(hd.getTrangThaiHopDong()))
            throw new BusinessException("Trạng thái hợp đồng [" + hd.getTrangThaiHopDong()
                    + "] không hợp lệ.", HttpStatus.CONFLICT);
    }

    private void requireBeforeDeadline(LocalDateTime deadline, String msg) {
        if (deadline != null && LocalDateTime.now().isAfter(deadline))
            throw new BusinessException(msg, HttpStatus.BAD_REQUEST);
    }

    private void requireBeforeDeadline(LocalDate deadline, String msg) {
        if (deadline != null && LocalDate.now().isAfter(deadline))
            throw new BusinessException(msg, HttpStatus.BAD_REQUEST);
    }

    private String normalizeCode(String value, Set<String> allowed, String msg) {
        String v = requireText(value, msg).toUpperCase();
        if (!allowed.contains(v)) throw new BusinessException(msg, HttpStatus.BAD_REQUEST);
        return v;
    }

    private String requireText(String value, String msg) {
        if (!StringUtils.hasText(value)) throw new BusinessException(msg, HttpStatus.BAD_REQUEST);
        return value.trim();
    }

    private LocalDateTime toEndOfDay(LocalDate date) {
        return LocalDateTime.of(date, LocalTime.MAX.withNano(0));
    }

    private void recordAudit(DeTai dt, String action, Long actorId,
                              String prevState, String nextState, String note) {
        AuditLog log = new AuditLog();
        log.setDeTai(dt);
        log.setHanhDong(action);
        NguoiDung actor = new NguoiDung(); actor.setId(actorId);
        log.setActor(actor);
        log.setTrangThaiTruoc(prevState);
        log.setTrangThaiSau(nextState);
        log.setMeta(note);
        auditLogRepository.save(log);
    }

    private Map<Long, String> loadActorNames(List<AuditLog> logs) {
        Set<Long> actorIds = logs.stream()
                .filter(l -> l.getActor() != null)
                .map(l -> l.getActor().getId())
                .collect(Collectors.toSet());
        if (actorIds.isEmpty()) return Collections.emptyMap();
        return nguoiDungRepository.findByIdIn(actorIds).stream()
                .collect(Collectors.toMap(NguoiDung::getId, NguoiDung::getHoTen));
    }

    private void notifyNckh(String subject, DeTai dt, String msg) {
        nguoiDungRepository.findByVaiTro(ROLE_NCKH)
                .forEach(u -> notifyUser(u, dt, subject, msg));
    }

    private void notifyOwner(DeTai dt, String subject, String msg) {
        if (dt.getChuNhiem() != null) notifyUser(dt.getChuNhiem(), dt, subject, msg);
    }

    private void notifyUser(NguoiDung recipient, DeTai dt, String subject, String msg) {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("recipientName", recipient.getHoTen());
        vars.put("title", subject);
        vars.put("message", msg);
        vars.put("maSo", dt.getMaSo());
        vars.put("tenDeTai", dt.getTenDeTai());
        emailService.guiEmail(recipient.getEmail(), subject, "generic", vars);
    }

    private String trimToNull(String v) {
        return StringUtils.hasText(v) ? v.trim() : null;
    }

    private PhanBienDeXuatResponse toPhanBienDeXuatResponse(PhanBienDeXuat e) {
        return PhanBienDeXuatResponse.builder()
                .id(e.getId()).hoTen(e.getHoTen())
                .email(e.getEmail()).coQuan(e.getCoQuan()).build();
    }
}

