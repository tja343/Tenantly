package com.tenantly.crm.web.dto;

import com.tenantly.crm.domain.LeadStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Map;

public record LeadRequest(
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    @Email @Size(max = 255) String email,
    @Size(max = 50) String phone,
    @NotBlank @Size(max = 200) String company,
    @Size(max = 120) String title,
    @Size(max = 80) String source,
    LeadStatus status,
    Map<String, Object> customFields
) {
    public LeadRequest(String firstName, String lastName, String email, String phone, String company,
        String title, String source, LeadStatus status) {
        this(firstName, lastName, email, phone, company, title, source, status, null);
    }
}
