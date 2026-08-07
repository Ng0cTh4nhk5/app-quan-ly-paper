package com.rgms.modules.detai.dto;

import com.rgms.modules.detai.entity.WithdrawRequestStatus;
import com.rgms.shared.enums.TopicState;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class WithdrawRequestResponse {
    private Long id;
    private Long topicId;
    private String reason;
    private WithdrawRequestStatus status;
    private String feedback;
    private String requestedBy;
    private String reviewedBy;
    private LocalDateTime requestedAt;
    private LocalDateTime reviewedAt;
    private TopicState topicStatus;
}
