package com.emergencylastmile.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.emergencylastmile.auth.dto.ProvisionProfileRequest;
import com.emergencylastmile.auth.service.ProvisioningResult;
import com.emergencylastmile.auth.service.UserProvisioningService;
import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import com.emergencylastmile.common.exception.ApiException;
import com.emergencylastmile.common.repository.AppUserRepository;
import java.lang.reflect.Method;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.Query;

/**
 * Provisioning service logic. Database-level atomicity of {@code ON CONFLICT DO NOTHING} is verified separately
 * against PostgreSQL in {@code PostgresUserProvisioningIntegrationTest}; here an atomic in-memory store models it.
 */
class UserProvisioningServiceTest {

    private final AppUserRepository repository = mock(AppUserRepository.class);
    private final Map<UUID, AppUser> store = new ConcurrentHashMap<>();
    private final AtomicInteger insertAttempts = new AtomicInteger();
    private final UserProvisioningService service = new UserProvisioningService(repository);

    UserProvisioningServiceTest() {
        given(repository.findById(any(UUID.class)))
                .willAnswer(invocation -> Optional.ofNullable(store.get(invocation.<UUID>getArgument(0))));
        given(repository.insertCommunityMemberIfAbsent(any(UUID.class), anyString(), any()))
                .willAnswer(invocation -> {
                    insertAttempts.incrementAndGet();
                    AppUser profile = new AppUser();
                    profile.setUserId(invocation.getArgument(0));
                    profile.setFullName(invocation.getArgument(1));
                    profile.setPhoneNumber(invocation.getArgument(2));
                    profile.setRole(UserRole.COMMUNITY_MEMBER);
                    profile.setActive(true);
                    return store.putIfAbsent(profile.getUserId(), profile) == null ? 1 : 0;
                });
    }

    @Test
    void concurrentFirstTimeProvisioningCreatesExactlyOneProfile() throws Exception {
        UUID userId = UUID.randomUUID();
        int threads = 32;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<ProvisioningResult>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    return service.provision(userId, request("Concurrent User"));
                }));
            }
            start.countDown();
            List<ProvisioningResult> results = new ArrayList<>();
            for (Future<ProvisioningResult> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }

            assertThat(store).hasSize(1);
            assertThat(results).filteredOn(ProvisioningResult::created).hasSize(1);
            assertThat(results).allSatisfy(result -> {
                assertThat(result.profile().getUserId()).isEqualTo(userId);
                assertThat(result.profile().getRole()).isEqualTo(UserRole.COMMUNITY_MEMBER);
                assertThat(result.profile()).isSameAs(store.get(userId));
            });
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void existingProfileIsReturnedUnchangedWithoutInsert() {
        UUID userId = UUID.randomUUID();
        AppUser admin = new AppUser();
        admin.setUserId(userId);
        admin.setFullName("Existing Admin");
        admin.setRole(UserRole.MAP_ADMINISTRATOR);
        admin.setActive(true);
        store.put(userId, admin);

        ProvisioningResult result = service.provision(userId, request("Overwrite Attempt"));

        assertThat(result.created()).isFalse();
        assertThat(result.profile().getRole()).isEqualTo(UserRole.MAP_ADMINISTRATOR);
        assertThat(result.profile().getFullName()).isEqualTo("Existing Admin");
        assertThat(insertAttempts).hasValue(0);
    }

    @Test
    void missingSupabaseAuthUserIsReportedAsForbidden() {
        given(repository.insertCommunityMemberIfAbsent(any(UUID.class), anyString(), any()))
                .willThrow(new DataIntegrityViolationException("fk", new SQLException("fk violation", "23503")));

        assertThatThrownBy(() -> service.provision(UUID.randomUUID(), request("Ghost")))
                .isInstanceOfSatisfying(ApiException.class, ex -> assertThat(ex.getCode())
                        .isEqualTo("AUTH_USER_NOT_FOUND"));
    }

    @Test
    void otherIntegrityViolationsAreNotMasked() {
        DataIntegrityViolationException checkViolation =
                new DataIntegrityViolationException("check", new SQLException("check violation", "23514"));
        given(repository.insertCommunityMemberIfAbsent(any(UUID.class), anyString(), any())).willThrow(checkViolation);

        assertThatThrownBy(() -> service.provision(UUID.randomUUID(), request("Someone"))).isSameAs(checkViolation);
    }

    @Test
    void insertStatementHardCodesCommunityMemberAndIsConflictSafe() throws NoSuchMethodException {
        Method insert = AppUserRepository.class.getMethod("insertCommunityMemberIfAbsent",
                UUID.class, String.class, String.class);
        String sql = insert.getAnnotation(Query.class).value();

        assertThat(sql).contains("'COMMUNITY_MEMBER'");
        assertThat(sql).contains("ON CONFLICT (user_id) DO NOTHING");
        assertThat(sql).doesNotContain(":role");
        assertThat(Arrays.asList(insert.getParameterTypes())).doesNotContain(UserRole.class);
    }

    private static ProvisionProfileRequest request(String fullName) {
        ProvisionProfileRequest request = new ProvisionProfileRequest();
        request.setFullName(fullName);
        return request;
    }
}
