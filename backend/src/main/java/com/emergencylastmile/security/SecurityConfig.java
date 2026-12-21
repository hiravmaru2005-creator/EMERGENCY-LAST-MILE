package com.emergencylastmile.security;

import com.emergencylastmile.common.entity.UserRole;
import jakarta.servlet.DispatcherType;
import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Stateless bearer-token API security.
 *
 * <ul>
 *   <li>Authentication: Supabase access tokens via OAuth2 Resource Server (see {@link SupabaseJwtDecoderConfig}).</li>
 *   <li>Authorization: {@code GET /actuator/health} is public; {@code POST /api/v1/auth/provision} and
 *       {@code GET /api/v1/auth/me} need only a valid token (so unprovisioned users can onboard); every other
 *       {@code /api/**} endpoint requires an active, provisioned application role; everything else is denied.
 *       Method security ({@code @PreAuthorize}) adds per-permission checks.</li>
 *   <li>CSRF is disabled because the API authenticates only with the {@code Authorization} header: no cookies and no
 *       HTTP session are used. Re-enable CSRF if cookie-based authentication is ever introduced.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties({SupabaseJwtProperties.class, CorsProperties.class})
public class SecurityConfig {

    public static final String PROVISION_PATH = "/api/v1/auth/provision";
    public static final String CURRENT_USER_PATH = "/api/v1/auth/me";
    public static final String HEALTH_PATH = "/actuator/health";

    private static final String[] APPLICATION_ROLES =
            Arrays.stream(UserRole.values()).map(Enum::name).toArray(String[]::new);

    @Bean
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http,
            SupabaseJwtAuthenticationConverter jwtAuthenticationConverter,
            JsonAuthenticationEntryPoint authenticationEntryPoint,
            JsonAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize
                        // Error dispatches render the response for an already-authorized request.
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(HttpMethod.GET, HEALTH_PATH).permitAll()
                        .requestMatchers(HttpMethod.POST, PROVISION_PATH).authenticated()
                        .requestMatchers(HttpMethod.GET, CURRENT_USER_PATH).authenticated()
                        .requestMatchers("/api/**").hasAnyRole(APPLICATION_ROLES)
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resourceServer -> resourceServer
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler));
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties corsProperties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(corsProperties.allowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}
