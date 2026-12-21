package com.emergencylastmile.security;

import com.emergencylastmile.common.entity.UserRole;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * Maps the trusted application role ({@code app_users.role}) to Spring Security authorities.
 *
 * <p>Authorities granted:
 * <ul>
 *   <li>Unprovisioned (no {@code app_users} row): none. The user is authenticated but may only reach the
 *       provisioning and profile endpoints.</li>
 *   <li>Provisioned but inactive: {@value #PROFILE_PROVISIONED} and {@value #PROFILE_INACTIVE} only.</li>
 *   <li>Provisioned and active: {@value #PROFILE_PROVISIONED}, {@code ROLE_<role>}, the role's {@code PERM_*}
 *       permissions, and {@value #GROUP_EMERGENCY_RESPONSE_TEAM} for drivers and medical responders.</li>
 * </ul>
 *
 * <p>The Supabase JWT {@code role} claim ({@code authenticated}) and any user/app metadata are never consulted.
 */
public final class ApplicationAuthorities {

    public static final String PROFILE_PROVISIONED = "APP_PROFILE_PROVISIONED";
    public static final String PROFILE_INACTIVE = "APP_PROFILE_INACTIVE";
    public static final String GROUP_EMERGENCY_RESPONSE_TEAM = "GROUP_EMERGENCY_RESPONSE_TEAM";
    public static final String ROLE_PREFIX = "ROLE_";

    private static final Map<UserRole, Set<Permission>> ROLE_PERMISSIONS = buildRolePermissions();

    private ApplicationAuthorities() {
    }

    public static Set<Permission> permissionsFor(UserRole role) {
        return role == null ? Set.of() : ROLE_PERMISSIONS.get(role);
    }

    public static boolean isEmergencyResponseTeam(UserRole role) {
        return role == UserRole.AMBULANCE_DRIVER || role == UserRole.MEDICAL_RESPONDER;
    }

    public static String roleAuthority(UserRole role) {
        return ROLE_PREFIX + role.name();
    }

    public static List<GrantedAuthority> forUser(AuthenticatedUser user) {
        if (!user.provisioned()) {
            return List.of();
        }
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(PROFILE_PROVISIONED));
        if (!user.active()) {
            authorities.add(new SimpleGrantedAuthority(PROFILE_INACTIVE));
            return List.copyOf(authorities);
        }
        authorities.add(new SimpleGrantedAuthority(roleAuthority(user.role())));
        if (isEmergencyResponseTeam(user.role())) {
            authorities.add(new SimpleGrantedAuthority(GROUP_EMERGENCY_RESPONSE_TEAM));
        }
        for (Permission permission : permissionsFor(user.role())) {
            authorities.add(new SimpleGrantedAuthority(permission.authority()));
        }
        return List.copyOf(authorities);
    }

    private static Map<UserRole, Set<Permission>> buildRolePermissions() {
        Map<UserRole, Set<Permission>> map = new EnumMap<>(UserRole.class);
        map.put(UserRole.COMMUNITY_MEMBER, EnumSet.of(
                Permission.INCIDENT_CREATE,
                Permission.INCIDENT_READ_OWN,
                Permission.PATH_REPORT_SUBMIT));
        map.put(UserRole.AMBULANCE_DRIVER, EnumSet.of(
                Permission.EMERGENCY_RESPONSE_READ_ASSIGNED,
                Permission.ROUTE_VEHICLE_READ_ASSIGNED,
                Permission.RESPONSE_STATUS_UPDATE_VEHICLE_LEG));
        map.put(UserRole.MEDICAL_RESPONDER, EnumSet.of(
                Permission.EMERGENCY_RESPONSE_READ_ASSIGNED,
                Permission.ROUTE_PEDESTRIAN_READ_ASSIGNED,
                Permission.RESPONSE_STATUS_UPDATE_PEDESTRIAN_LEG));
        map.put(UserRole.MAP_ADMINISTRATOR, EnumSet.of(
                Permission.INCIDENT_READ_ALL,
                Permission.PATH_REPORT_VERIFY,
                Permission.EMERGENCY_RESPONSE_READ_ALL,
                Permission.MAP_ADMINISTER,
                Permission.HANDOFF_APPROVE,
                Permission.GRAPH_VERSION_PUBLISH,
                Permission.EMERGENCY_RESPONSE_CREATE,
                Permission.EMERGENCY_TEAM_ASSIGN,
                Permission.ROUTE_PLANNING_INITIATE));
        for (UserRole role : UserRole.values()) {
            if (!map.containsKey(role)) {
                throw new IllegalStateException("No permission mapping defined for role " + role);
            }
            map.put(role, Collections.unmodifiableSet(map.get(role)));
        }
        return Collections.unmodifiableMap(map);
    }
}
