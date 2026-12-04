package com.rgms.modules.admin.service;

import com.rgms.exception.BusinessException;
import com.rgms.modules.admin.dto.CreateResearchProgramRequest;
import com.rgms.modules.admin.dto.ResearchProgramResponse;
import com.rgms.modules.admin.entity.ResearchProgram;
import com.rgms.modules.admin.entity.ResearchProgramLevel;
import com.rgms.modules.admin.entity.ResearchProgramStatus;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import com.rgms.modules.detai.repo.DeTaiRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ResearchProgramService — Unit Tests")
class ResearchProgramServiceTest {

    @Mock ResearchProgramRepository programRepo;
    @Mock DeTaiRepository deTaiRepo;
    @Mock com.rgms.modules.admin.mapper.ResearchProgramMapper mapper;
    @Mock com.rgms.modules.auditlog.service.AuditLogWriter audit;

    @InjectMocks ResearchProgramService programService;

    private ResearchProgram activeProgram;

    @BeforeEach
    void setUp() {
        activeProgram = ResearchProgram.builder()
                .id(1L)
                .maChuongTrinh("NCKH_CS_2026")
                .tenChuongTrinh("NCKH Cấp cơ sở 2026")
                .capQuanLy(ResearchProgramLevel.CO_SO)
                .status(ResearchProgramStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Create program successfully")
    void testCreateProgram_Success() {
        CreateResearchProgramRequest request = CreateResearchProgramRequest.builder()
                .maChuongTrinh("NCKH_CS_2026")
                .tenChuongTrinh("NCKH Cấp cơ sở 2026")
                .capQuanLy(ResearchProgramLevel.CO_SO)
                .build();

        when(programRepo.existsByMaChuongTrinh("NCKH_CS_2026")).thenReturn(false);
        when(mapper.toEntity(request)).thenReturn(activeProgram);
        when(programRepo.save(any(ResearchProgram.class))).thenReturn(activeProgram);
        when(mapper.toResponse(activeProgram)).thenReturn(
                ResearchProgramResponse.builder()
                        .maChuongTrinh("NCKH_CS_2026")
                        .status(ResearchProgramStatus.ACTIVE)
                        .build()
        );

        ResearchProgramResponse response = programService.createProgram(request);

        assertThat(response).isNotNull();
        assertThat(response.getMaChuongTrinh()).isEqualTo("NCKH_CS_2026");
        assertThat(response.getStatus()).isEqualTo(ResearchProgramStatus.ACTIVE);
        verify(programRepo).save(any(ResearchProgram.class));
    }

    @Test
    @DisplayName("Create program fails when code already exists")
    void testCreateProgram_DuplicateCode() {
        CreateResearchProgramRequest request = CreateResearchProgramRequest.builder()
                .maChuongTrinh("NCKH_CS_2026")
                .tenChuongTrinh("NCKH Cấp cơ sở 2026")
                .capQuanLy(ResearchProgramLevel.CO_SO)
                .build();

        when(programRepo.existsByMaChuongTrinh("NCKH_CS_2026")).thenReturn(true);

        assertThatThrownBy(() -> programService.createProgram(request))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("đã tồn tại");

        verify(programRepo, never()).save(any());
    }

    @Test
    @DisplayName("Update program successfully")
    void testUpdateProgram_Success() {
        CreateResearchProgramRequest request = CreateResearchProgramRequest.builder()
                .maChuongTrinh("NCKH_CS_2026")
                .tenChuongTrinh("NCKH Cấp cơ sở 2027")
                .capQuanLy(ResearchProgramLevel.CAP_BO)
                .build();

        when(programRepo.findById(1L)).thenReturn(Optional.of(activeProgram));
        when(programRepo.save(any(ResearchProgram.class))).thenReturn(activeProgram);
        when(mapper.toResponse(activeProgram)).thenReturn(
                ResearchProgramResponse.builder()
                        .maChuongTrinh("NCKH_CS_2026")
                        .status(ResearchProgramStatus.ACTIVE)
                        .build()
        );

        ResearchProgramResponse response = programService.updateProgram(1L, request);

        assertThat(response).isNotNull();
        verify(programRepo).save(any(ResearchProgram.class));
    }

    @Test
    @DisplayName("Delete program with topics - GUARD-2 rejects, no delete, status unchanged")
    void testDeleteProgram_WithTopics_Rejected() {
        when(programRepo.findById(1L)).thenReturn(Optional.of(activeProgram));
        when(programRepo.hasTopics(1L)).thenReturn(true);

        BusinessException ex = assertThrows(BusinessException.class, () -> programService.deleteProgram(1L));

        assertThat(ex.getErrorCode()).isEqualTo("PROGRAM_HAS_TOPICS");
        verify(programRepo, never()).deleteById(any());
        verify(programRepo, never()).save(any());
    }

    @Test
    @DisplayName("Delete program without topics - hard delete")
    void testDeleteProgram_WithoutTopics_HardDelete() {
        when(programRepo.findById(1L)).thenReturn(Optional.of(activeProgram));

        programService.deleteProgram(1L);

        verify(programRepo).deleteById(1L);
    }

    @Test
    @DisplayName("List all programs")
    void testListPrograms() {
        when(programRepo.findAll()).thenReturn(List.of(activeProgram));
        when(mapper.toResponse(activeProgram)).thenReturn(
                ResearchProgramResponse.builder()
                        .maChuongTrinh("NCKH_CS_2026")
                        .build()
        );

        List<ResearchProgramResponse> programs = programService.listPrograms(null);

        assertThat(programs).hasSize(1);
        assertThat(programs.get(0).getMaChuongTrinh()).isEqualTo("NCKH_CS_2026");
        verify(programRepo).findAll();
    }
}
