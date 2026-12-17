package com.emergencylastmile.common.repository;

import com.emergencylastmile.common.entity.AppUser;
import com.emergencylastmile.common.entity.UserRole;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    List<AppUser> findByRoleAndActiveTrue(UserRole role);
}
