package com.tenantly.crm.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tenantly.crm.tenancy.TenantContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void fullAuthLifecycleAndRbacEnforcement() throws Exception {
        // 1. Unauthenticated access to protected route returns 401
        mockMvc.perform(get("/api/v1/auth/me"))
            .andExpect(status().isUnauthorized());

        // 2. Register tenant A
        MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register-tenant")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "tenantName": "Alpha Corp",
                      "tenantSlug": "alpha-corp",
                      "adminFullName": "Alice Admin",
                      "adminEmail": "shared@example.com",
                      "password": "Password123!",
                      "planTier": "PRO"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andExpect(jsonPath("$.user.role").value("TENANT_ADMIN"))
            .andReturn();

        JsonNode alphaAuth = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String alphaAccess = alphaAuth.get("accessToken").asText();
        String alphaRefresh = alphaAuth.get("refreshToken").asText();

        // 3. Register tenant B with the SAME email (verifies tenant-scoped email uniqueness)
        mockMvc.perform(post("/api/v1/auth/register-tenant")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "tenantName": "Beta Corp",
                      "tenantSlug": "beta-corp",
                      "adminFullName": "Bob Admin",
                      "adminEmail": "shared@example.com",
                      "password": "Password456!"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.tenantSlug").value("beta-corp"));

        // 4. Access /me with Alpha's JWT
        mockMvc.perform(get("/api/v1/auth/me")
                .header("Authorization", "Bearer " + alphaAccess))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.tenantSlug").value("alpha-corp"))
            .andExpect(jsonPath("$.email").value("shared@example.com"));

        // Verify TenantContext was cleared after request completed
        assertThat(TenantContext.get()).isEmpty();

        // 5. TENANT_ADMIN creates a SALES_REP in Alpha
        mockMvc.perform(post("/api/v1/users")
                .header("Authorization", "Bearer " + alphaAccess)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "email": "rep@alpha.io",
                      "fullName": "Rita Rep",
                      "password": "RepPassword1!",
                      "role": "SALES_REP"
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("SALES_REP"));

        // 6. Login as SALES_REP and verify RBAC forbids creating users
        MvcResult repLogin = mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "tenantSlug": "alpha-corp",
                      "email": "rep@alpha.io",
                      "password": "RepPassword1!"
                    }
                    """))
            .andExpect(status().isOk())
            .andReturn();

        String repAccess = objectMapper.readTree(repLogin.getResponse().getContentAsString())
            .get("accessToken").asText();

        mockMvc.perform(post("/api/v1/users")
                .header("Authorization", "Bearer " + repAccess)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "email": "another@alpha.io",
                      "fullName": "Another User",
                      "password": "Password123!",
                      "role": "READ_ONLY"
                    }
                    """))
            .andExpect(status().isForbidden());

        // 7. Refresh token rotation & reuse detection
        MvcResult refreshed = mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + alphaRefresh + "\"}"))
            .andExpect(status().isOk())
            .andReturn();

        String rotatedRefresh = objectMapper.readTree(refreshed.getResponse().getContentAsString())
            .get("refreshToken").asText();

        // Replaying old token fails AND revokes the rotated token
        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + alphaRefresh + "\"}"))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"" + rotatedRefresh + "\"}"))
            .andExpect(status().isUnauthorized());
    }
}
