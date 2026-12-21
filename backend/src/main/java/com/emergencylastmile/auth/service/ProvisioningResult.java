package com.emergencylastmile.auth.service;

import com.emergencylastmile.common.entity.AppUser;

/**
 * @param profile the caller's application profile
 * @param created {@code true} if this call created it, {@code false} if it already existed
 */
public record ProvisioningResult(AppUser profile, boolean created) {
}
