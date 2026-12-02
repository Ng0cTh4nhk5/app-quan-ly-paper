package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.dto.CreateNckhCycleRequest;
import com.rgms.modules.admin.dto.NckhCycleDetailResponse;
import com.rgms.modules.admin.dto.NckhCycleResponse;
import com.rgms.modules.admin.dto.NckhCycleStatsResponse;
import com.rgms.modules.admin.entity.CycleStatus;
import com.rgms.modules.admin.entity.KyNckh;
import com.rgms.modules.admin.mapper.KyNckhMapper;
import com.rgms.modules.admin.repo.KyNckhRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import com.rgms.modules.email.EmailService;
import com.rgms.modules.nguoidung.entity.NguoiDung;
import com.rgms.modules.nguoidung.repository.NguoiDungRepository;
import com.rgms.shared.enums.TopicState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Service: KyNckhService
 * Spec Ref: F-AD-04/05/06, admin.yaml
 *
 * Guards:
 * - createCycle: validate dates (end > start)
 * - openCycle: no other DANG_MO cycle exists
 * - closeCycle: current status == DANG_MO
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KyNckhService {

    private final KyNckhRepository cycleRepo;
    private final DeTaiRepository topicRepo;
    private final NguoiDungRepository userRepo;
    private final EmailService emailService;
    private final KyNckhMapper mapper;
    private final SystemConfigService configService;

    public List<NckhCycleResponse> listCycles(CycleStatus status, Integer namHoc) {
        List<KyNckh> cycles;

        if (status != null) {
            cycles = cycleRepo.findByTrangThaiOrderByNamHocDesc(status);
        } else if (namHoc != null) {
            cycles = cycleRepo.findByNamHocOrderByCreatedAtDesc(namHoc);
        } else {
            cycles = cycleRepo.findAllByOrderByNamHocDesc();
        }

        return cycles.stream()
            .map(mapper::toResponse)
            .collect(Collectors.toList());
    }

    @Transactional
    public NckhCycleResponse createCycle(CreateNckhCycleRequest request) {
        // Guard: validate dates
        if (request.getNgayKetThucNhanDangKy().isBefore(request.getNgayBatDauNhanDangKy())
            || request.getNgayKetThucNhanDangKy().isEqual(request.getNgayBatDauNhanDangKy())) {
            throw new BusinessException("INVALID_DATE_RANGE",
                "Ngày kết thúc phải sau ngày bắt đầu.");
        }

        var cycle = mapper.toEntity(request);
        var saved = cycleRepo.save(cycle);
        configService.initDefaultsForCycle(saved.getId(), "system");   // F-AD-10

        log.info("✅ Created KyNCKH: id={}, name={}, status=CHUAN_BI",
            saved.getId(), saved.getTenKy());

        return mapper.toResponse(saved);
    }

    public NckhCycleDetailResponse getCycleDetail(Long cycleId) {
        var cycle = cycleRepo.findById(cycleId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Kỳ NCKH"));

        var stats = computeStats(cycleId);
        return mapper.toDetailResponse(cycle, stats.getTongDeTai(), stats.getDangXuLy(),
            stats.getHoanTat(), stats.getBiHuy());
    }

    /** F-AD-06: Thống kê đề tài theo kỳ — GET /admin/nckh-cycles/{cycleId}/stats */
    public NckhCycleStatsResponse getCycleStats(Long cycleId) {
        if (!cycleRepo.existsById(cycleId)) {
            throw new ResourceNotFoundException("Không tìm thấy Kỳ NCKH");
        }
        return computeStats(cycleId);
    }

    /**
     * Trạng thái kết thúc thành công. TopicState chưa có HOAN_TAT (Luồng 3 chưa triển khai)
     * nên tập này đang rỗng; khi thêm HOAN_TAT chỉ cần bổ sung vào đây.
     */
    private static final EnumSet<TopicState> COMPLETED_STATES = EnumSet.noneOf(TopicState.class);

    private NckhCycleStatsResponse computeStats(Long cycleId) {
        EnumSet<TopicState> failed = TopicState.terminalStates();
        failed.removeAll(COMPLETED_STATES);

        long tong = topicRepo.countByKyNckh_Id(cycleId);
        long hoanTat = COMPLETED_STATES.isEmpty() ? 0
            : topicRepo.countByKyNckh_IdAndStatusIn(cycleId, COMPLETED_STATES);
        long biHuy = topicRepo.countByKyNckh_IdAndStatusIn(cycleId, failed);

        return NckhCycleStatsResponse.builder()
            .tongDeTai(Math.toIntExact(tong))
            .hoanTat(Math.toIntExact(hoanTat))
            .biHuy(Math.toIntExact(biHuy))
            .dangXuLy(Math.toIntExact(tong - hoanTat - biHuy))
            .build();
    }

    @Transactional
    public NckhCycleResponse openCycle(Long cycleId) {
        var cycle = cycleRepo.findById(cycleId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Kỳ NCKH"));

        // Guard: only CHUAN_BI or DA_DONG can be opened
        if (cycle.getTrangThai() != CycleStatus.CHUAN_BI
            && cycle.getTrangThai() != CycleStatus.DA_DONG) {
            throw new BusinessException("INVALID_CYCLE_STATUS",
                "Chỉ có thể mở kỳ ở trạng thái CHUAN_BI hoặc DA_DONG");
        }

        // Guard: no other DANG_MO cycle
        if (cycleRepo.existsByTrangThai(CycleStatus.DANG_MO)) {
            throw new BusinessException("ANOTHER_CYCLE_OPEN",
                "Đang có kỳ NCKH khác đang mở. Vui lòng đóng kỳ đó trước.");
        }

        cycle.setTrangThai(CycleStatus.DANG_MO);
        var updated = cycleRepo.save(cycle);

        log.info("🔓 Opened KyNCKH: id={}, name={}", cycleId, cycle.getTenKy());

        // Send email broadcast to all lecturers (async)
        broadcastCycleOpenEmail(cycle);

        return mapper.toResponse(updated);
    }

    @Transactional
    public NckhCycleResponse closeCycle(Long cycleId) {
        var cycle = cycleRepo.findById(cycleId)
            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy Kỳ NCKH"));

        // Guard: must be DANG_MO
        if (cycle.getTrangThai() != CycleStatus.DANG_MO) {
            throw new BusinessException("INVALID_CYCLE_STATUS",
                "Kỳ không ở trạng thái DANG_MO");
        }

        cycle.setTrangThai(CycleStatus.DA_DONG);
        var updated = cycleRepo.save(cycle);

        log.info("🔒 Closed KyNCKH: id={}, name={}", cycleId, cycle.getTenKy());

        return mapper.toResponse(updated);
    }

    @Async
    protected void broadcastCycleOpenEmail(KyNckh cycle) {
        try {
            // Find all LECTURER users
            // NOTE: Assuming NguoiDung has role field
            // TODO: Implement proper role filtering when auth system is complete
            List<NguoiDung> lecturers = userRepo.findAll(); // Temporary: all users

            log.info("📧 Broadcasting cycle-open email to {} users...", lecturers.size());

            int sentCount = 0;
            for (NguoiDung lecturer : lecturers) {
                try {
                    emailService.sendCycleOpenNotification(lecturer.getEmail(), cycle);
                    sentCount++;

                    // Batch throttling: sleep 100ms every 20 emails
                    if (sentCount % 20 == 0) {
                        Thread.sleep(100);
                    }
                } catch (Exception e) {
                    log.warn("⚠️  Failed to send email to {}: {}", lecturer.getEmail(), e.getMessage());
                }
            }

            log.info("✅ Broadcast completed: sent /{} emails", sentCount, lecturers.size());

        } catch (Exception e) {
            log.error("❌ Email broadcast failed: {}", e.getMessage(), e);
        }
    }
}
