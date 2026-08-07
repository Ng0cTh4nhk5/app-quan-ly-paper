package com.rgms.modules.budget.entity;

import com.rgms.modules.detai.entity.DeTai;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "budget_proposals",
        uniqueConstraints = @UniqueConstraint(name = "uq_budget_proposal_topic_version",
                columnNames = {"de_tai_id", "version"}))
@Getter
@Setter
public class BudgetProposal {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "de_tai_id", nullable = false)
    private DeTai deTai;

    @Column(name = "based_on_template_id")
    private Long basedOnTemplateId;

    @Column(name = "total_proposed", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalProposed;

    @Column(name = "total_approved", precision = 15, scale = 2)
    private BigDecimal totalApproved;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private BudgetProposalStatus status;

    @Version
    @Column(nullable = false)
    private Integer version;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "proposal", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<BudgetProposalItem> items = new ArrayList<>();

    public void addItem(BudgetProposalItem item) {
        items.add(item);
        item.setProposal(this);
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
