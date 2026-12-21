package com.emergencylastmile.common.repository;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    List<AppUser> findByRoleAndActiveTrue(UserRole role);

    /**
     * Atomically creates a {@code COMMUNITY_MEMBER} profile for a Supabase Auth user unless one already exists.
     *
     * <p>The role is a SQL literal and cannot be supplied by callers. {@code ON CONFLICT (user_id) DO NOTHING} on the
     * primary key makes concurrent first-time provisioning race-safe: exactly one insert succeeds and the others
     * affect zero rows. The {@code auth.users} foreign key rejects identities that do not exist in Supabase Auth.
     *
     * @return 1 if a profile was created, 0 if one already existed
     */
    @Modifying
    @Query(value = "INSERT INTO app_users (user_id, full_name, phone_number, role) "
            + "VALUES (:userId, :fullName, CAST(:phoneNumber AS VARCHAR), 'COMMUNITY_MEMBER') "
            + "ON CONFLICT (user_id) DO NOTHING",
            nativeQuery = true)
    int insertCommunityMemberIfAbsent(@Param("userId") UUID userId, @Param("fullName") String fullName,
            @Param("phoneNumber") String phoneNumber);
}
