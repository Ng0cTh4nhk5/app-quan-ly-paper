package com.rgms.modules.admin.entity;

/**
 * Enum: ResearchProgramStatus
 * ACTIVE: đang hoạt động, cho phép tạo đề tài mới
 * INACTIVE: ngừng hoạt động (soft delete khi đã có đề tài)
 */
public enum ResearchProgramStatus {
    ACTIVE,
    INACTIVE
}
