package com.emergencylastmile.auth.service;

import com.emergencylastmile.auth.dto.ProvisionProfileRequest;
import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.exception.ApiException;
import com.emergencylastmile.common.repository.AppUserRepository;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * First-time application-profile provisioning for Supabase Auth users.
 *
 * <ul>
 *   <li>The identity is the verified JWT subject passed in by the controller, never a request field.</li>
 *   <li>An existing profile is returned unchanged, whatever its role. Provisioning never modifies roles.</li>
 *   <li>A new profile is always {@code COMMUNITY_MEMBER} (the role is a literal in the insert statement).</li>
 *   <li>Idempotent and race-safe: {@code INSERT ... ON CONFLICT (user_id) DO NOTHING} on the primary key under READ
 *       COMMITTED means concurrent calls create exactly one row and all callers then read that row.</li>
 * </ul>
 */
@Service
public class UserProvisioningService {

    private static final String FOREIGN_KEY_VIOLATION = "23503";

    private final AppUserRepository appUserRepository;

    public UserProvisioningService(AppUserRepository appUserRepository) {
        this.appUserRepository = appUserRepository;
    }

    @Transactional
    public ProvisioningResult provision(UUID supabaseUserId, ProvisionProfileRequest request) {
        Objects.requireNonNull(supabaseUserId, "supabaseUserId");
        Optional<AppUser> existing = appUserRepository.findById(supabaseUserId);
        if (existing.isPresent()) {
            return new ProvisioningResult(existing.get(), false);
        }

        String fullName = requiredFullName(request);
        String phoneNumber = optionalPhoneNumber(request);
        int inserted;
        try {
            inserted = appUserRepository.insertCommunityMemberIfAbsent(supabaseUserId, fullName, phoneNumber);
        } catch (DataIntegrityViolationException ex) {
            if (hasSqlState(ex, FOREIGN_KEY_VIOLATION)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "AUTH_USER_NOT_FOUND",
                        "No Supabase Auth user exists for the authenticated subject");
            }
            throw ex;
        }

        AppUser profile = appUserRepository.findById(supabaseUserId).orElseThrow(() -> new IllegalStateException(
                "Application profile missing after provisioning for subject " + supabaseUserId));
        return new ProvisioningResult(profile, inserted == 1);
    }

    @Transactional(readOnly = true)
    public Optional<AppUser> findProfile(UUID supabaseUserId) {
        return appUserRepository.findById(supabaseUserId);
    }

    private static String requiredFullName(ProvisionProfileRequest request) {
        String fullName = request == null ? null : request.getFullName();
        if (fullName == null || fullName.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "FULL_NAME_REQUIRED",
                    "fullName is required to create an application profile");
        }
        return fullName.trim();
    }

    private static String optionalPhoneNumber(ProvisionProfileRequest request) {
        String phoneNumber = request == null ? null : request.getPhoneNumber();
        return phoneNumber == null || phoneNumber.isBlank() ? null : phoneNumber.trim();
    }

    private static boolean hasSqlState(Throwable failure, String sqlState) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current instanceof SQLException sqlException && sqlState.equals(sqlException.getSQLState())) {
                return true;
            }
            if (current.getCause() == current) {
                break;
            }
        }
        return false;
    }
}
