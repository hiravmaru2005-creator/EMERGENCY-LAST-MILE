package com.emergencylastmile.security.support;

import com.emergencylastmile.auth.controller.AuthController;
import com.emergencylastmile.auth.service.UserProvisioningService;
import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.common.exception.GlobalExceptionHandler;
import com.emergencylastmile.common.repository.AppUserRepository;
import com.emergencylastmile.security.ApiErrorResponseWriter;
import com.emergencylastmile.security.AuthenticatedUser;
import com.emergencylastmile.security.JsonAccessDeniedHandler;
import com.emergencylastmile.security.JsonAuthenticationEntryPoint;
import com.emergencylastmile.security.SecurityConfig;
import com.emergencylastmile.security.SupabaseJwtAuthenticationConverter;
import com.emergencylastmile.security.SupabaseJwtDecoderConfig;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.BDDMockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Web-layer security test slice wiring the production security configuration, JWT decoder (against the loopback JWKS
 * served by {@link TestJwtSupport}), authentication converter, JSON error handlers and auth controller. Only
 * {@link AppUserRepository} is mocked; no database is used.
 */
@WebMvcTest(controllers = AuthController.class)
@Import({
        SecurityConfig.class,
        SupabaseJwtDecoderConfig.class,
        SupabaseJwtAuthenticationConverter.class,
        JsonAuthenticationEntryPoint.class,
        JsonAccessDeniedHandler.class,
        ApiErrorResponseWriter.class,
        GlobalExceptionHandler.class,
        UserProvisioningService.class,
        AbstractSecurityWebMvcTest.SecurityProbeController.class
})
public abstract class AbstractSecurityWebMvcTest {

    @Autowired
    protected MockMvc mvc;

    @MockitoBean
    protected AppUserRepository appUserRepository;

    @DynamicPropertySource
    static void securityProperties(DynamicPropertyRegistry registry) {
        TestJwtSupport.registerSecurityProperties(registry);
    }

    @BeforeEach
    void defaultToUnprovisioned() {
        BDDMockito.given(appUserRepository.findById(BDDMockito.any(UUID.class))).willReturn(Optional.empty());
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    protected AppUser givenProfile(UUID userId, UserRole role, boolean active) {
        AppUser profile = profile(userId, role, active);
        BDDMockito.given(appUserRepository.findById(userId)).willReturn(Optional.of(profile));
        return profile;
    }

    protected static AppUser profile(UUID userId, UserRole role, boolean active) {
        AppUser profile = new AppUser();
        profile.setUserId(userId);
        profile.setFullName("Test " + role);
        profile.setRole(role);
        profile.setActive(active);
        ReflectionTestUtils.setField(profile, "createdAt", java.time.Instant.parse("2026-01-01T00:00:00Z"));
        return profile;
    }

    /**
     * Test-only endpoints demonstrating URL-level and method-level authorization. Not production endpoints:
     * {@code @TestComponent} excludes them from component scanning in every other context, and they are registered
     * here only through {@code @Import}.
     */
    @TestComponent
    @RestController
    @RequestMapping("/api/v1/test-probe")
    public static class SecurityProbeController {

        /** Reachable by any provisioned, active application role (URL rule only). */
        @GetMapping("/any-role")
        public Map<String, Object> anyRole(@AuthenticationPrincipal AuthenticatedUser caller) {
            return Map.of("userId", caller.userId(), "role", caller.role());
        }

        @GetMapping("/permissions/{permission}")
        @PreAuthorize("hasAuthority('PERM_' + #permission)")
        public Map<String, String> permission(@PathVariable String permission) {
            return Map.of("granted", permission);
        }

        @GetMapping("/emergency-response-team")
        @PreAuthorize("hasAuthority('GROUP_EMERGENCY_RESPONSE_TEAM')")
        public Map<String, String> emergencyResponseTeam() {
            return Map.of("granted", "GROUP_EMERGENCY_RESPONSE_TEAM");
        }
    }
}
