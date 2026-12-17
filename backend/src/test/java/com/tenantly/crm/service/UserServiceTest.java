package com.tenantly.crm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.tenantly.crm.domain.PlanTier;
import com.tenantly.crm.domain.Role;
import com.tenantly.crm.domain.Tenant;
import com.tenantly.crm.domain.User;
import com.tenantly.crm.repository.TenantRepository;
import com.tenantly.crm.repository.UserRepository;
import com.tenantly.crm.tenancy.TenantContext;
import com.tenantly.crm.web.dto.CreateUserRequest;
import com.tenantly.crm.web.dto.UserResponse;
import com.tenantly.crm.web.error.ConflictException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private TenantRepository tenantRepository;
    @Mock
    private UserRepository userRepository;

    private UserService userService;
    private Tenant tenant;

    @BeforeEach
    void setUp() {
        userService = new UserService(tenantRepository, userRepository, new BCryptPasswordEncoder(4));
        tenant = new Tenant(UUID.randomUUID(), "Acme Corp", "acme", PlanTier.PRO);
        TenantContext.set(new TenantContext.TenantIdentity(tenant.getId(), tenant.getSlug(), tenant.getPlanTier()));
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    void createUserUsesTenantContextAndNormalizesEmail() {
        when(userRepository.existsByTenantIdAndEmailIgnoreCase(tenant.getId(), "rep@acme.io")).thenReturn(false);
        when(tenantRepository.findById(tenant.getId())).thenReturn(Optional.of(tenant));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserResponse created = userService.createUser(
            new CreateUserRequest("Rep@Acme.io", "Bob Rep", "SecretPass1", Role.SALES_REP)
        );

        assertThat(created.tenantId()).isEqualTo(tenant.getId());
        assertThat(created.email()).isEqualTo("rep@acme.io");
        assertThat(created.role()).isEqualTo(Role.SALES_REP);
    }

    @Test
    void createUserRejectsDuplicateEmailWithinTenant() {
        when(userRepository.existsByTenantIdAndEmailIgnoreCase(tenant.getId(), "rep@acme.io")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(
            new CreateUserRequest("rep@acme.io", "Bob Rep", "SecretPass1", Role.SALES_REP)
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void listUsersReturnsOnlyCurrentTenantUsers() {
        User user = new User(UUID.randomUUID(), tenant, "rep@acme.io", "hash", "Bob Rep", Role.SALES_REP);
        when(userRepository.findAllByTenantIdOrderByCreatedAtAsc(tenant.getId())).thenReturn(List.of(user));

        List<UserResponse> users = userService.listUsers();

        assertThat(users).hasSize(1);
        assertThat(users.getFirst().tenantId()).isEqualTo(tenant.getId());
    }
}
