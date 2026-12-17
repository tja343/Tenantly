package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "opportunities")
public class Opportunity extends TenantScopedEntity {

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "primary_contact_id")
    private UUID primaryContactId;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private OpportunityStage stage = OpportunityStage.PROSPECTING;

    @Column(precision = 18, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private int probability = OpportunityStage.PROSPECTING.defaultProbability();

    @Column(name = "close_date")
    private LocalDate closeDate;

    @Column(columnDefinition = "TEXT")
    private String description;

    protected Opportunity() {
    }

    public Opportunity(UUID id, UUID tenantId, UUID ownerId, UUID createdBy, UUID accountId, String name) {
        super(id, tenantId, ownerId, createdBy);
        this.accountId = Objects.requireNonNull(accountId, "accountId must not be null");
        this.name = Objects.requireNonNull(name, "name must not be null");
    }

    public UUID getAccountId() {
        return accountId;
    }

    public void setAccountId(UUID accountId) {
        this.accountId = Objects.requireNonNull(accountId, "accountId must not be null");
    }

    public UUID getPrimaryContactId() {
        return primaryContactId;
    }

    public void setPrimaryContactId(UUID primaryContactId) {
        this.primaryContactId = primaryContactId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name must not be null");
    }

    public OpportunityStage getStage() {
        return stage;
    }

    public void setStage(OpportunityStage stage) {
        this.stage = Objects.requireNonNull(stage, "stage must not be null");
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public int getProbability() {
        return probability;
    }

    public void setProbability(int probability) {
        this.probability = probability;
    }

    public LocalDate getCloseDate() {
        return closeDate;
    }

    public void setCloseDate(LocalDate closeDate) {
        this.closeDate = closeDate;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
