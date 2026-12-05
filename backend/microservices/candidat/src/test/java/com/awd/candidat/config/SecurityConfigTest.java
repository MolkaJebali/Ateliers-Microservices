package com.awd.candidat.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTest {

    private final SecurityConfig securityConfig = new SecurityConfig();

    @Test
    void mapsRolesFromTheCandidatServiceClient() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("resource_access", Map.of(
                        "candidat-service", Map.of("roles", List.of("user", "admin"))))
                .build();

        var authentication = securityConfig.jwtAuthenticationConverter("candidat-service").convert(jwt);

        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .contains("ROLE_user", "ROLE_admin");
    }

    @Test
    void ignoresRolesAssignedToOtherClients() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .claim("resource_access", Map.of(
                        "gateway", Map.of("roles", List.of("admin"))))
                .build();

        var authentication = securityConfig.jwtAuthenticationConverter("candidat-service").convert(jwt);

        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .doesNotContain("ROLE_admin");
    }
}
