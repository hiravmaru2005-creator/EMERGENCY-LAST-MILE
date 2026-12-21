package com.emergencylastmile.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.emergencylastmile.auth.dto.ProvisionProfileRequest;
import com.emergencylastmile.auth.service.ProvisioningResult;
import com.emergencylastmile.auth.service.UserProvisioningService;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.common.exception.ApiException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * Live PostgreSQL verification of provisioning against the isolated TEST database only: real
 * {@code INSERT ... ON CONFLICT (user_id) DO NOTHING} atomicity under concurrent transactions, preservation of an
 * existing role, and the {@code auth.users} foreign key.
 *
 * <p><strong>Unlike {@code PostgresDatabaseIntegrationTest}, this test must commit</strong> (concurrency cannot be
 * observed inside a single rolled-back transaction). It touches only one random UUID, inserts exactly one temporary
 * {@code auth.users} row, and deletes it in {@code finally}; {@code ON DELETE CASCADE} removes the {@code app_users}
 * row. The final assertion verifies that zero rows remain.
 *
 * <p>Requires: RUN_POSTGRES_INTEGRATION_TESTS=true, DB_URL, DB_USERNAME, DB_PASSWORD (TEST project only).
 */
@SpringBootTest
@Tag("postgres-integration")
@EnabledIfEnvironmentVariable(named = "RUN_POSTGRES_INTEGRATION_TESTS", matches = "true")
@TestPropertySource(properties = {
        "app.security.supabase.issuer-uri=https://integration-test.supabase.invalid/auth/v1",
        "app.security.supabase.jwks-uri=https://integration-test.supabase.invalid/auth/v1/.well-known/jwks.json",
        "app.security.supabase.expected-audience=authenticated"
})
class PostgresUserProvisioningIntegrationTest {

    private static final int CONCURRENT_CALLERS = 6;

    @Autowired
    private UserProvisioningService provisioningService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void concurrentProvisioningCreatesOneCommunityMemberAndPreservesExistingRoles() throws Exception {
        UUID userId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO auth.users (id) VALUES (?)", userId);
        try {
            List<ProvisioningResult> results = provisionConcurrently(userId);

            assertThat(results).filteredOn(ProvisioningResult::created).hasSize(1);
            assertThat(results).allSatisfy(result -> {
                assertThat(result.profile().getUserId()).isEqualTo(userId);
                assertThat(result.profile().getRole()).isEqualTo(UserRole.COMMUNITY_MEMBER);
            });
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM app_users WHERE user_id = ?", Integer.class, userId)).isEqualTo(1);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT role::text FROM app_users WHERE user_id = ?", String.class, userId))
                    .isEqualTo("COMMUNITY_MEMBER");

            // An administrator-assigned role must survive repeated provisioning.
            jdbcTemplate.update("UPDATE app_users SET role = 'AMBULANCE_DRIVER' WHERE user_id = ?", userId);
            ProvisioningResult again = provisioningService.provision(userId, request("Renamed Attempt"));
            assertThat(again.created()).isFalse();
            assertThat(again.profile().getRole()).isEqualTo(UserRole.AMBULANCE_DRIVER);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT role::text FROM app_users WHERE user_id = ?", String.class, userId))
                    .isEqualTo("AMBULANCE_DRIVER");
        } finally {
            jdbcTemplate.update("DELETE FROM auth.users WHERE id = ?", userId);
        }
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_users WHERE user_id = ?", Integer.class, userId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auth.users WHERE id = ?", Integer.class, userId)).isZero();
    }

    @Test
    void identityWithoutSupabaseAuthUserCannotBeProvisioned() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> provisioningService.provision(unknown, request("Ghost")))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("AUTH_USER_NOT_FOUND"));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM app_users WHERE user_id = ?", Integer.class, unknown)).isZero();
    }

    private List<ProvisioningResult> provisionConcurrently(UUID userId) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_CALLERS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ProvisioningResult>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < CONCURRENT_CALLERS; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return provisioningService.provision(userId, request("Live Provisioning Test"));
                }));
            }
            start.countDown();
            List<ProvisioningResult> results = new ArrayList<>();
            for (Future<ProvisioningResult> future : futures) {
                results.add(future.get(60, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    private static ProvisionProfileRequest request(String fullName) {
        ProvisionProfileRequest request = new ProvisionProfileRequest();
        request.setFullName(fullName);
        return request;
    }
}
