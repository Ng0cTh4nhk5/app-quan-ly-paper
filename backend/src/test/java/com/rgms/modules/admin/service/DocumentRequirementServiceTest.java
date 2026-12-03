package com.rgms.modules.admin.service;

import com.rgms.exception.ResourceNotFoundException;
import com.rgms.modules.admin.entity.DocumentRequirementConfig;
import com.rgms.modules.admin.mapper.DocumentRequirementMapper;
import com.rgms.modules.admin.repo.BieuMauTemplateRepository;
import com.rgms.modules.admin.repo.DocumentRequirementConfigRepository;
import com.rgms.modules.admin.repo.ResearchProgramRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentRequirementService — deleteRequirement")
class DocumentRequirementServiceTest {

    @Mock DocumentRequirementConfigRepository docReqRepo;
    @Mock ResearchProgramRepository programRepo;
    @Mock BieuMauTemplateRepository templateRepo;
    @Mock DocumentRequirementMapper mapper;
    @Mock com.rgms.modules.auditlog.service.AuditLogWriter audit;

    @InjectMocks DocumentRequirementService service;

    private DocumentRequirementConfig config(Long id, Long programId) {
        return DocumentRequirementConfig.builder().id(id).chuongTrinhId(programId).bieuMauId(1L).build();
    }

    @Test
    @DisplayName("Xoa thanh cong khi quy dinh thuoc chuong trinh")
    void deletesRequirementOfProgram() {
        var cfg = config(10L, 1L);
        when(docReqRepo.findById(10L)).thenReturn(Optional.of(cfg));

        service.deleteRequirement(1L, 10L);

        verify(docReqRepo).delete(cfg);
    }

    @Test
    @DisplayName("404 khi quy dinh thuoc chuong trinh khac")
    void rejectsRequirementOfOtherProgram() {
        when(docReqRepo.findById(10L)).thenReturn(Optional.of(config(10L, 2L)));

        assertThatThrownBy(() -> service.deleteRequirement(1L, 10L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(docReqRepo, never()).delete(any());
    }

    @Test
    @DisplayName("404 khi quy dinh khong ton tai")
    void rejectsMissingRequirement() {
        when(docReqRepo.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteRequirement(1L, 10L))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(docReqRepo, never()).delete(any());
    }
}
