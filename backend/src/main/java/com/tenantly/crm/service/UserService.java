package com.tenantly.crm.service;

import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.domain.User;
import com.tenantly.crm.repository.TenantRepository;
import com.tenantly.crm.repository.UserRepository;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.CreateUserRequest;
import com.tenantly.crm.web.dto.UserResponse;
import com.tenantly.crm.web.error.ConflictException;
import com.tenantly.crm.web.error.ResourceNotFoundException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final TenantRepository tenantRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
        TenantRepository tenantRepository,
        UserRepository userRepository,
        PasswordEncoder passwordEncoder
    ) {
        this.tenantRepository = tenantRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @PreAuthorize("hasRole('TENANT_ADMIN')")
    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        UUID tenantId = TenantContext.requireTenantId();
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByTenantIdAndEmailIgnoreCase(tenantId, normalizedEmail)) {
            throw new ConflictException("User already exists in tenant: " + normalizedEmail);
        }

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));

        User user = userRepository.save(new User(
            UUID.randomUUID(),
            tenant,
            normalizedEmail,
            passwordEncoder.encode(request.password()),
            request.fullName().trim(),
            request.role()
        ));
        return UserResponse.from(user);
    }

    @PreAuthorize("hasAnyRole('TENANT_ADMIN', 'SALES_MANAGER')")
    @Transactional(readOnly = true)
    public List<UserResponse> listUsers() {
        UUID tenantId = TenantContext.requireTenantId();
        return userRepository.findAllByTenantIdOrderByCreatedAtAsc(tenantId)
            .stream()
            .map(UserResponse::from)
            .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID userId) {
        UUID tenantId = TenantContext.requireTenantId();
        User user = userRepository.findByIdAndTenantId(userId, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return UserResponse.from(user);
    }
}
