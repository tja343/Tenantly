package com.tenantly.crm.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "leads")
public class Lead extends TenantScopedEntity {

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(length = 255)
    private String email;

    @Column(length = 50)
    private String phone;

    @Column(nullable = false, length = 200)
    private String company;

    @Column(length = 120)
    private String title;

    @Column(length = 80)
    private String source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private LeadStatus status = LeadStatus.NEW;

    @Column(name = "converted_account_id")
    private UUID convertedAccountId;

    @Column(name = "converted_contact_id")
    private UUID convertedContactId;

    @Column(name = "converted_opportunity_id")
    private UUID convertedOpportunityId;

    @Column(name = "converted_at")
    private Instant convertedAt;

    protected Lead() {
    }

    public Lead(
        UUID id,
        UUID tenantId,
        UUID ownerId,
        UUID createdBy,
        String firstName,
        String lastName,
        String company
    ) {
        super(id, tenantId, ownerId, createdBy);
        this.firstName = Objects.requireNonNull(firstName, "firstName must not be null");
        this.lastName = Objects.requireNonNull(lastName, "lastName must not be null");
        this.company = Objects.requireNonNull(company, "company must not be null");
    }

    public void markConverted(UUID accountId, UUID contactId, UUID opportunityId, Instant now) {
        this.status = LeadStatus.CONVERTED;
        this.convertedAccountId = accountId;
        this.convertedContactId = contactId;
        this.convertedOpportunityId = opportunityId;
        this.convertedAt = now;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = Objects.requireNonNull(firstName, "firstName must not be null");
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = Objects.requireNonNull(lastName, "lastName must not be null");
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getCompany() {
        return company;
    }

    public void setCompany(String company) {
        this.company = Objects.requireNonNull(company, "company must not be null");
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public LeadStatus getStatus() {
        return status;
    }

    public void setStatus(LeadStatus status) {
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public UUID getConvertedAccountId() {
        return convertedAccountId;
    }

    public UUID getConvertedContactId() {
        return convertedContactId;
    }

    public UUID getConvertedOpportunityId() {
        return convertedOpportunityId;
    }

    public Instant getConvertedAt() {
        return convertedAt;
    }
}
