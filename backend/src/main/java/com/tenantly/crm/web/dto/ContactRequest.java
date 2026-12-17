package com.tenantly.crm.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ContactRequest(
    UUID accountId,
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    @Email @Size(max = 255) String email,
    @Size(max = 50) String phone,
    @Size(max = 120) String title
) {
}
