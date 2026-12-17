package com.tenantly.crm.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import java.util.Map;

public record ContactRequest(
    UUID accountId,
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    @Email @Size(max = 255) String email,
    @Size(max = 50) String phone,
    @Size(max = 120) String title,
    Map<String, Object> customFields
) {
    public ContactRequest(UUID accountId, String firstName, String lastName, String email, String phone, String title) {
        this(accountId, firstName, lastName, email, phone, title, null);
    }
}
