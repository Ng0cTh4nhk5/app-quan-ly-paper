package com.rgms.modules.detai.service;

import com.rgms.shared.security.Roles;
import com.rgms.modules.detai.repo.WithdrawRequestRepository;
import com.rgms.modules.admin.service.SystemConfigService;
import com.rgms.modules.budget.repo.BudgetProposalRepository;
import com.rgms.modules.budget.service.BudgetAdjustmentService;
import com.rgms.modules.detai.entity.WithdrawStatus;
import com.rgms.modules.auditlog.service.AuditLogWriter;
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
import com.rgms.modules.detai.mapper.DeTaiMapper;
import com.rgms.modules.detai.security.TopicAccessPolicy;
import com.rgms.modules.detai.repo.*;
import com.rgms.modules.email.TopicNotifier;
import com.rgms.modules.files.mapper.TaiLieuMapper;
import com.rgms.modules.files.repo.TaiLieuRepository;
import com.rgms.modules.files.service.FileUploadService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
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
    private static final String FB_BO_SUNG_HO_SO_NT = "BO_SUNG_HO_SO_NT";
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
    private final NguoiDungRepository           nguoiDungRepository;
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
    private final TopicNotifier                 topicNotifier;
    // FSM guards — gọi ở đầu nghiệp vụ, trước mọi side-effect
    private final HoSoHopLeGuard                hoSoHopLeGuard;
    private final TatCaPBDaNopGuard             tatCaPBDaNopGuard;
    private final GvDaDongYHopDongGuard         gvDaDongYHopDongGuard;
    private final TopicAccessPolicy             topicAccessPolicy;
    private final AuditLogWriter                auditLogWriter;
    private final WithdrawRequestRepository     withdrawRequestRepository;
    private final BudgetAdjustmentService       budgetAdjustmentService;
    private final BudgetProposalRepository      budgetProposalRepository;
    private final com.rgms.modules.tamung.repo.AdvanceRequestRepository     advanceRequestRepository;
    private final com.rgms.modules.giahan.repo.ExtensionRequestRepository   extensionRequestRepository;
    private final com.rgms.modules.budget.repo.BudgetAdjustmentRepository   budgetAdjustmentRepository;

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
        auditLogWriter.write(saved, gvId, "TAO_DE_TAI", AuditLogWriter.INFO, null, TopicState.DRAFT.name(), null);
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
        auditLogWriter.writeNoTransition(saved, gvId, "CAP_NHAT_DE_TAI", AuditLogWriter.INFO, null);
        return deTaiMapper.toResponse(saved);
    }

    // 2. DANH SÁCH
    @Transactional(readOnly = true)
    public PageDeTaiResponse danhSach(String trangThai, Boolean baoCaoDaNop, Pageable pg, CustomUserDetails cur) {
        // trangThai: một hoặc nhiều mã, phân tách bằng dấu phẩy (vd. DANG_PHAN_BIEN,DANG_LAP_HOP_DONG)
        Set<TopicState> statusFilter = EnumSet.noneOf(TopicState.class);
        if (StringUtils.hasText(trangThai)) {
            for (String code : trangThai.split(",")) {
                if (code.isBlank()) continue;
                try {
                    statusFilter.add(TopicState.valueOf(code.trim().toUpperCase(Locale.ROOT)));
                } catch (IllegalArgumentException e) {
                    throw new BusinessException("Trạng thái không hợp lệ: " + code.trim(), HttpStatus.BAD_REQUEST);
                }
            }
        }
        Page<DeTai> page = topicAccessPolicy.listVisible(cur, statusFilter, baoCaoDaNop, pg);
        return PageDeTaiResponse.builder()
                .content(page.getContent().stream().map(deTaiMapper::toResponse).toList())
                .totalElements(page.getTotalElements()).totalPages(page.getTotalPages())
                .page(page.getNumber()).build();
    }

    // 3. CHI TIẾT
    @Transactional(readOnly = true)
    public DeTaiDetailResponse layChiTiet(Long id, CustomUserDetails cur) {
        DeTai dt = loadDeTai(id);
        topicAccessPolicy.requireView(dt, cur);
        var tl = taiLieuRepository.findByDeTaiIdOrderByUploadedAtDesc(id)
                .stream().map(taiLieuMapper::toResponse).toList();
        var logs = auditLogRepository.findByDeTai_IdOrderByThoiGianAsc(id);
        var entries = logs.stream().map(deTaiMapper::toAuditLogEntry).toList();

        HopDong hd = hopDongRepository.findByDeTaiId(id).orElse(null);
        List<ThanhVienToPhanBien> tvList = thanhVienToPhanBienRepository.findByToPhanBien_DeTaiId(id);
        var proposal = budgetProposalRepository.findLatestByTopicId(id).orElse(null);
        var withdraw = withdrawRequestRepository
                .findFirstByTopicIdAndStatusOrderByRequestedAtDesc(id, WithdrawStatus.PENDING)
                .map(w -> new DeTaiDetailResponse.WithdrawInfo(w.getId(), w.getReason(), w.getStatus().name(),
                        w.getRequestedAt()))
                .orElse(null);

        var extras = new DeTaiMapper.DetailExtras(
                openFeedbackInfo(id, FB_HOP_DONG),
                openFeedbackInfo(id, FB_BO_SUNG_HO_SO),
                openFeedbackInfo(id, FB_KET_QUA_PB),
                openFeedbackInfo(id, FB_BO_SUNG_HO_SO_NT),
                withdraw,
                proposal != null ? proposal.getVersion() : null,
                proposal != null ? proposal.getTotalAmount() : null);
        DeTaiDetailResponse res = deTaiMapper.toDetailResponse(dt, tl, entries, hd, tvList, extras);
        res.setPhanBienDeXuat(phanBienDeXuatRepository.findByDeTaiIdOrderByIdAsc(id).stream()
                .map(this::toPhanBienDeXuatResponse).toList());
        return res;
    }

    private DeTaiDetailResponse.FeedbackInfo openFeedbackInfo(Long deTaiId, String loai) {
        return feedbackRepository.findFirstByDeTaiIdAndLoaiAndTrangThaiOrderByCreatedAtDesc(deTaiId, loai, FB_CHO_XU_LY)
                .map(f -> new DeTaiDetailResponse.FeedbackInfo(f.getId(), f.getNoiDung(), f.getDeadlinePhanHoi(),
                        f.getCreatedAt(), f.getNguoiTaoId() == null ? null
                                : nguoiDungRepository.findById(f.getNguoiTaoId()).map(NguoiDung::getHoTen).orElse(null)))
                .orElse(null);
    }

    // 3b. CHECKLIST HỒ SƠ ĐĂNG KÝ (F-AD-03 BR-01/BR-02)
    @Transactional(readOnly = true)
    public HoSoChecklistResponse layChecklistHoSo(Long id, CustomUserDetails cur) {
        DeTai dt = loadDeTai(id);
        topicAccessPolicy.requireView(dt, cur);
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
        auditLogWriter.writeNoTransition(dt, gvId, "THEM_PHAN_BIEN_DE_XUAT", AuditLogWriter.INFO,
                AuditLogWriter.meta("hoTen", sv.getHoTen()));
        return toPhanBienDeXuatResponse(sv);
    }

    /** GV bỏ một phản biện đề xuất khi hồ sơ còn ở Draft. */
    public void xoaPhanBienDeXuat(Long id, Long pbDeXuatId, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id); requireOwner(dt, gvId); requireState(dt, TopicState.DRAFT);
        PhanBienDeXuat pb = phanBienDeXuatRepository.findById(pbDeXuatId)
                .filter(p -> p.getDeTai() != null && p.getDeTai().getId().equals(id))
                .orElseThrow(() -> new ResourceNotFoundException("Phản biện đề xuất", "id", pbDeXuatId));
        phanBienDeXuatRepository.delete(pb);
        auditLogWriter.writeNoTransition(dt, gvId, "XOA_PHAN_BIEN_DE_XUAT", AuditLogWriter.INFO,
                AuditLogWriter.meta("hoTen", pb.getHoTen()));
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
    public DeTaiResponse gvNopBoSung(Long id, String ghiChu, Long gvId) {
        requireRole(loadUser(gvId), ROLE_GIANG_VIEN);
        DeTai dt = loadDeTai(id); requireOwner(dt, gvId); requireState(dt, TopicState.CHO_BO_SUNG_HO_SO);
        Feedback fb = loadOpenFeedback(id, FB_BO_SUNG_HO_SO);
        requireBeforeDeadline(fb.getDeadlinePhanHoi(), "Đã quá hạn nộp bổ sung.");
        fb.setTrangThai(FB_DA_XU_LY); feedbackRepository.save(fb);
        String gc = ghiChu == null || ghiChu.isBlank() ? null : ghiChu.trim();
        DeTai saved = fsmService.transition(id, TopicEvent.GV_NOP_BO_SUNG, gvId,
                AuditLogWriter.meta("ghiChu", gc, "feedbackId", fb.getId()));
        notifyNckh("QLNCKH - GV đã nộp bổ sung", saved, "Giảng viên " + saved.getChuNhiem().getHoTen()
                + " đã nộp bổ sung hồ sơ đề tài [" + saved.getMaSo() + "]." + (gc == null ? "" : " Ghi chú: " + gc));
        return deTaiMapper.toResponse(saved);
    }
    // ══════════════════════════════════════════════════════════════════════════
    // 9. TỪ CHỐI HỒ SƠ: DANG_XEM_XET → BI_TU_CHOI  [FSM: PNCKH_TU_CHOI_HO_SO]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse tuChoiHoSo(Long id, TuChoiHoSoRequest req, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        requireState(loadDeTai(id), TopicState.DANG_XEM_XET_BOI_PNCKH);
        String lyDo = requireText(req.getLyDo(), "Lý do từ chối là bắt buộc.");
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_TU_CHOI_HO_SO, nckhId,
                AuditLogWriter.meta("lyDo", lyDo));
        notifyOwner(saved, "QLNCKH - Hồ sơ bị từ chối",
                "Hồ sơ bị từ chối ở bước sơ thẩm. Lý do: " + lyDo);
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 10. LẬP TỔ PB: DANG_XEM_XET → DANG_PHAN_BIEN  [FSM: PNCKH_LAP_TO_PB]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse lapToPhanBien(Long id, LapToPhanBienRequest req, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        DeTai dt = loadDeTai(id);
        requireState(dt, TopicState.DANG_XEM_XET_BOI_PNCKH);

        // GĐ 1.4 GUARD-3: hồ sơ hợp lệ và đầy đủ theo Quy định hồ sơ (giai đoạn đăng ký)
        if (!hoSoRequirementService.buildChecklist(dt, DocumentStage.DANG_KY).isDaDuDieuKien())
            throw new BusinessException("Hồ sơ chưa đủ tài liệu bắt buộc, chưa thể lập tổ phản biện.",
                    HttpStatus.UNPROCESSABLE_ENTITY);
        // GĐ 1.4 GUARD-4: ít nhất 1 thành viên (BR-07)
        Set<Long> ids = new HashSet<>(req.getThanhVienIds());
        if (ids.isEmpty())
            throw new BusinessException("Danh sách thành viên PB không được rỗng.", HttpStatus.BAD_REQUEST);
        if (req.getDeadlineNop() == null || req.getDeadlineNop().isBefore(LocalDate.now()))
            throw new BusinessException("Hạn nộp phản biện phải từ hôm nay trở đi.", HttpStatus.BAD_REQUEST);
        if (toPhanBienRepository.existsByDeTaiId(id))
            throw new BusinessException("Đề tài đã được lập tổ phản biện.", HttpStatus.CONFLICT);

        List<NguoiDung> members = nguoiDungRepository.findAllById(ids);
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
        auditLogWriter.writeNoTransition(dt, pbId, "NOP_KET_QUA_PHAN_BIEN", AuditLogWriter.INFO,
                AuditLogWriter.meta("ketQua", kq));
        notifyNckh("QLNCKH - Thành viên PB đã nộp kết quả", dt, "Một thành viên tổ PB đã nộp kết quả đánh giá.");
        return deTaiMapper.toResponse(dt);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 12. XÉT DUYỆT KQ PB  [FSM: PNCKH_ACCEPT_PB | PNCKH_YEU_CAU_SUA_TM | PNCKH_TU_CHOI_SAU_PB]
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

        String lyDo = requireText(req.getGhiChu(), "Lý do từ chối là bắt buộc.");
        tpb.setKetQuaTongHop(KQ_TU_CHOI); toPhanBienRepository.save(tpb);
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_TU_CHOI_SAU_PB, nckhId,
                AuditLogWriter.meta("lyDo", lyDo));
        notifyOwner(saved, "QLNCKH - Đề tài bị từ chối sau PB",
                "Đề tài bị từ chối sau xét duyệt kết quả phản biện. Lý do: " + lyDo);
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
        moVongPhanBienMoi(saved);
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
        // Lần đầu: tạo dự thảo. Khi GV đã góp ý (YEU_CAU_SUA): NCKH sửa lại dự thảo trên chính bản ghi đó.
        HopDong hd = hopDongRepository.findByDeTaiId(id).orElse(null);
        boolean laSuaDoi = hd != null;
        if (laSuaDoi && !HD_YEU_CAU_SUA.equals(hd.getTrangThaiHopDong()))
            throw new BusinessException("Hợp đồng đang ở trạng thái [" + hd.getTrangThaiHopDong()
                    + "], chỉ sửa được khi giảng viên yêu cầu sửa.", HttpStatus.CONFLICT);
        if (hd == null) {
            hd = new HopDong();
            hd.setDeTaiId(dt.getId());
        }
        hd.setKinhPhi(req.getKinhPhi());
        hd.setNgayBatDau(req.getNgayBatDau()); hd.setNgayKetThuc(req.getNgayKetThuc());
        hd.setTyLeTamUng(req.getTyLeTamUng() != null ? req.getTyLeTamUng()
                : SystemConfigService.DEFAULT_MAX_ADVANCE_RATE);
        hd.setTrangThaiHopDong(HD_CHO_PHAN_HOI);
        hopDongRepository.save(hd);
        if (laSuaDoi) {
            // Góp ý của GV đã được xử lý trong bản dự thảo mới
            feedbackRepository.findFirstByDeTaiIdAndLoaiAndTrangThaiOrderByCreatedAtDesc(id, FB_HOP_DONG, FB_CHO_XU_LY)
                    .ifPresent(f -> { f.setTrangThai(FB_DA_XU_LY); feedbackRepository.save(f); });
        }
        dt.setGvDaDongYHopDong(false);
        auditLogWriter.writeNoTransition(dt, nckhId, "SOAN_HOP_DONG", AuditLogWriter.INFO,
                AuditLogWriter.meta("suaDoi", laSuaDoi, "kinhPhi", req.getKinhPhi(),
                        "tyLeTamUng", hd.getTyLeTamUng()));
        notifyOwner(dt, "QLNCKH - Có dự thảo hợp đồng", laSuaDoi
                ? "Phòng NCKH đã sửa dự thảo hợp đồng theo góp ý, vui lòng xem lại."
                : "Phòng NCKH đã soạn dự thảo hợp đồng, vui lòng xem xét.");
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
            auditLogWriter.writeNoTransition(dt, gvId, "GV_DONG_Y_HOP_DONG", AuditLogWriter.INFO, null);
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
        auditLogWriter.writeNoTransition(dt, gvId, "GV_PHAN_HOI_HOP_DONG", AuditLogWriter.INFO,
                AuditLogWriter.meta("noiDung", gc));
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
        // Hợp đồng đã ký là nguồn của kinh phí và thời gian thực hiện đề tài (hạn mức tạm ứng, gia hạn…)
        dt.setKinhPhi(hd.getKinhPhi());
        dt.setNgayBatDau(hd.getNgayBatDau());
        dt.setNgayKetThuc(hd.getNgayKetThuc());
        budgetAdjustmentService.taoDuToanGoc(id, hd.getKinhPhi()); // dự toán gốc = version 1 (GĐ 1.7b)
        DeTai saved = fsmService.transition(id, TopicEvent.HAI_BEN_KY_HD, nckhId,
                AuditLogWriter.meta("ngayKy", ngayKy == null ? null : ngayKy.toString()));
        notifyOwner(saved, "QLNCKH - Đề tài đã ký hợp đồng",
                "Chúc mừng, đề tài đã ký HĐ và chuyển sang giai đoạn thực hiện.");
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 17. NCKH TREO THỦ CÔNG (E02/E05/E06)  [FSM: PNCKH_TREO]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse nckhTreoDeTai(Long id, String lyDo, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        String ld = requireText(lyDo, "Lý do treo đề tài là bắt buộc.");
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_TREO, nckhId, AuditLogWriter.meta("lyDo", ld));
        notifyOwner(saved, "QLNCKH - Đề tài bị tạm treo",
                "Đề tài [" + saved.getMaSo() + "] đã bị Phòng NCKH chuyển sang trạng thái tạm treo. Lý do: " + ld);
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 18. NCKH HUỶ ĐỀ TÀI ĐANG THỰC HIỆN (E07/E08, F-NK-16)  [FSM: PNCKH_HUY_DE_TAI]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse nckhHuyDeTai(Long id, String lyDo, Long nckhId) {
        requireRole(loadUser(nckhId), ROLE_NCKH);
        String ld = requireText(lyDo, "Lý do huỷ đề tài là bắt buộc.");
        DeTai saved = fsmService.transition(id, TopicEvent.PNCKH_HUY_DE_TAI, nckhId, AuditLogWriter.meta("lyDo", ld));
        notifyOwner(saved, "QLNCKH - Đề tài bị huỷ",
                "Đề tài [" + saved.getMaSo() + "] đã bị hủy bỏ theo quyết định của Phòng NCKH. Lý do: " + ld);
        if (saved.getStatus() == TopicState.CHO_HOAN_TRA_TAM_UNG) {
            notifyRole(Roles.KE_TOAN, saved, "QLNCKH - Cần thu hồi tạm ứng",
                    "Đề tài [" + saved.getMaSo() + "] đã bị hủy bỏ nhưng đã thực hiện tạm ứng. "
                            + "Vui lòng xử lý thu hồi kinh phí.");
        }
        return deTaiMapper.toResponse(saved);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // 18b. ADMIN THU HỒI DO VI PHẠM HỌC THUẬT (E18)  [FSM: ADMIN_THU_HOI]
    // ══════════════════════════════════════════════════════════════════════════
    public DeTaiResponse adminThuHoi(Long id, String lyDo, Long adminId) {
        requireRole(loadUser(adminId), Roles.ADMIN);
        String ld = requireText(lyDo, "Lý do thu hồi là bắt buộc.");
        DeTai saved = fsmService.transition(id, TopicEvent.ADMIN_THU_HOI, adminId, AuditLogWriter.meta("lyDo", ld));
        notifyOwner(saved, "QLNCKH - Đề tài bị thu hồi",
                "Đề tài [" + saved.getMaSo() + "] đã bị thu hồi do vi phạm học thuật. Lý do: " + ld);
        notifyNckh("QLNCKH - Đề tài bị thu hồi", saved, "Đề tài đã bị Quản trị viên thu hồi. Lý do: " + ld);
        return deTaiMapper.toResponse(saved);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // 19. CAN ACTIONS — Danh sách hành động khả dụng (RT-01)
    // ═══════════════════════════════════════════════════════════════════════════
    @Transactional(readOnly = true)
    public Map<String, Boolean> getCanActions(Long deTaiId, CustomUserDetails cur) {
        DeTai dt = loadDeTai(deTaiId);
        topicAccessPolicy.requireView(dt, cur);
        String role = cur.getRole();
        Long userId = cur.getId();
        boolean isOwner = dt.getChuNhiem() != null && dt.getChuNhiem().getId().equals(userId);
        TopicState state = dt.getStatus();

        // T08 → nộp lại: phải có bản thuyết minh tải lên SAU yêu cầu chỉnh sửa (khớp gvNopLaiThuyetMinh)
        boolean daTaiTmDaSua = state == TopicState.CHO_CHINH_SUA_THUYET_MINH && feedbackRepository
                .findFirstByDeTaiIdAndLoaiAndTrangThaiOrderByCreatedAtDesc(deTaiId, FB_KET_QUA_PB, FB_CHO_XU_LY)
                .map(fb -> taiLieuRepository.existsByDeTaiIdAndLoaiFileAndUploadedAtAfter(
                        deTaiId, LOAI_THUYET_MINH, fb.getCreatedAt()))
                .orElse(false);
        // DRAFT: điều kiện gửi hồ sơ theo Quy định hồ sơ động (F-AD-03 BR-01)
        boolean hoSoDangKyDu = state == TopicState.DRAFT
                && hoSoRequirementService.buildChecklist(dt, DocumentStage.DANG_KY).isDaDuDieuKien();
        HopDong hd = hopDongRepository.findByDeTaiId(deTaiId).orElse(null);
        String hdStatus = hd != null ? hd.getTrangThaiHopDong() : null;
        boolean gvDaDongY = hdStatus != null && Set.of(HD_CHO_KY, HD_DA_KY).contains(hdStatus);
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

        boolean isGvOwner = ROLE_GIANG_VIEN.equals(role) && isOwner;
        boolean isNckh = ROLE_NCKH.equals(role);
        boolean coYeuCauRutDangCho = withdrawRequestRepository
                .existsByTopicIdAndStatus(deTaiId, WithdrawStatus.PENDING);

        Map<String, Boolean> actions = new LinkedHashMap<>();
        actions.put("guiHoSo", isGvOwner && hoSoDangKyDu && can(dt, TopicEvent.GV_GUI_HO_SO));
        actions.put("nopLaiThuyetMinh", isGvOwner && daTaiTmDaSua && can(dt, TopicEvent.GV_NOP_SUA_TM));
        // GV được tải thuyết minh đã sửa lên khi đang chờ chỉnh sửa
        actions.put("taiThuyetMinhDaSua", isGvOwner && state == TopicState.CHO_CHINH_SUA_THUYET_MINH);
        actions.put("boSungHoSo", isGvOwner && can(dt, TopicEvent.GV_NOP_BO_SUNG));
        actions.put("xoaTaiLieu", isGvOwner && state == TopicState.DRAFT);
        actions.put("xemHopDong", isGvOwner
                && Set.of(TopicState.DANG_LAP_HOP_DONG, TopicState.DANG_THUC_HIEN).contains(state));
        actions.put("tiepNhan", isNckh && can(dt, TopicEvent.PNCKH_TIEP_NHAN));
        actions.put("yeuCauBoSung", isNckh && can(dt, TopicEvent.PNCKH_YEU_CAU_BO_SUNG));
        actions.put("tuChoiHoSo", isNckh && can(dt, TopicEvent.PNCKH_TU_CHOI_HO_SO));
        actions.put("lapToPhanBien", isNckh && can(dt, TopicEvent.PNCKH_LAP_TO_PB));
        actions.put("nopKetQuaPB", ROLE_TO_PHAN_BIEN.equals(role)
                && state == TopicState.DANG_PHAN_BIEN && isPbMember && pbChuaNop);
        // GUARD-3 áp cho mọi quyết định xét duyệt → chỉ hiện nút khi đủ kết quả PB hoặc đã quá hạn nộp
        actions.put("xetDuyetPB", isNckh && hasPbMembers && can(dt, TopicEvent.PNCKH_ACCEPT_PB)
                && tatCaPBDaNopGuard.duDieuKien(deTaiId));
        actions.put("soanHopDong", isNckh && state == TopicState.DANG_LAP_HOP_DONG
                && (hdStatus == null || HD_YEU_CAU_SUA.equals(hdStatus)));
        actions.put("kyHopDong", isNckh && can(dt, TopicEvent.HAI_BEN_KY_HD)
                && HD_CHO_KY.equals(hdStatus) && gvDaDongY && !hasHdFeedback);
        actions.put("dongYHopDong", isGvOwner && state == TopicState.DANG_LAP_HOP_DONG
                && HD_CHO_PHAN_HOI.equals(hdStatus));
        // F-GV-13: GV gửi yêu cầu rút (NCKH xác nhận) — trước Cho_Nghiem_Thu, chưa có yêu cầu đang chờ
        actions.put("rutDeTai", isGvOwner && can(dt, TopicEvent.NCKH_XAC_NHAN_RUT) && !coYeuCauRutDangCho);
        actions.put("treoDeTai", isNckh && can(dt, TopicEvent.PNCKH_TREO));
        actions.put("huyDeTai", isNckh && can(dt, TopicEvent.PNCKH_HUY_DE_TAI));
        actions.put("thuHoi", Roles.ADMIN.equals(role) && can(dt, TopicEvent.ADMIN_THU_HOI));

        // GĐ 1.7 (Dang_Thuc_Hien): mỗi loại yêu cầu chỉ có 1 bản đang chờ duyệt tại một thời điểm.
        boolean gvDangThucHien = isGvOwner && state == TopicState.DANG_THUC_HIEN;
        actions.put("taoTamUng", gvDangThucHien && advanceRequestRepository
                .findByTopicIdAndStatus(deTaiId, com.rgms.modules.tamung.entity.AdvanceStatus.CHO_DUYET).isEmpty());
        actions.put("taoGiaHan", gvDangThucHien && extensionRequestRepository
                .findByTopicIdAndStatus(deTaiId, com.rgms.modules.giahan.entity.ExtensionStatus.PENDING).isEmpty());
        actions.put("dieuChinhDuToan", gvDangThucHien && budgetAdjustmentRepository
                .findByTopicIdAndStatus(deTaiId, com.rgms.modules.budget.entity.AdjustmentStatus.PENDING).isEmpty());
        actions.put("nopBaoCao", gvDangThucHien);
        actions.put("xacNhanDuDkNt", isNckh && Boolean.TRUE.equals(dt.getBaoCaoDaNop())
                && can(dt, TopicEvent.PNCKH_XAC_NHAN_DU_DK_NT));

        return actions;
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private boolean can(DeTai dt, TopicEvent event) {
        return fsmService.canTransition(dt, event);
    }

    /**
     * T08 → quay lại phản biện: mở vòng mới. Kết quả vòng trước không còn giá trị (TatCaPBDaNopGuard
     * phải chờ đánh giá trên thuyết minh đã sửa). Hạn nộp vòng mới = độ dài vòng đầu (tối thiểu 7 ngày).
     */
    private void moVongPhanBienMoi(DeTai dt) {
        ToPhanBien tpb = toPhanBienRepository.findByDeTaiId(dt.getId()).orElse(null);
        if (tpb == null) return;
        long soNgay = tpb.getCreatedAt() == null ? 14
                : Math.max(7, java.time.temporal.ChronoUnit.DAYS.between(tpb.getCreatedAt().toLocalDate(), tpb.getDeadlineNop()));
        LocalDate hanMoi = LocalDate.now().plusDays(soNgay);
        tpb.setDeadlineNop(hanMoi);
        tpb.setKetQuaTongHop(KQ_CHUA_CO);
        toPhanBienRepository.save(tpb);
        List<ThanhVienToPhanBien> members = thanhVienToPhanBienRepository.findByToPhanBien_Id(tpb.getId());
        members.forEach(tv -> {
            tv.setKetQua(KQ_CHUA_NOP); tv.setNhanXet(null); tv.setNgayNop(null);
            thanhVienToPhanBienRepository.save(tv);
            notifyUser(tv.getNguoiDung(), dt, "QLNCKH - Phản biện lại thuyết minh đã chỉnh sửa",
                    "Giảng viên đã nộp lại thuyết minh. Thầy/cô vui lòng phản biện lại trước " + hanMoi + ".");
        });
    }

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

    private void notifyNckh(String subject, DeTai dt, String msg) {
        topicNotifier.toRole(ROLE_NCKH, dt, subject, msg);
    }

    private void notifyRole(String role, DeTai dt, String subject, String msg) {
        topicNotifier.toRole(role, dt, subject, msg);
    }

    private void notifyOwner(DeTai dt, String subject, String msg) {
        topicNotifier.toOwner(dt, subject, msg);
    }

    private void notifyUser(NguoiDung recipient, DeTai dt, String subject, String msg) {
        topicNotifier.toUser(recipient, dt, subject, msg);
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

