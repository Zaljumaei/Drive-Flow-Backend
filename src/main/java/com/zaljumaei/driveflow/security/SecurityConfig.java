package com.zaljumaei.driveflow.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;

import com.zaljumaei.driveflow.security.user.UserAccountRepository;

/** Configures JWT authentication and authorization for requests and service methods. */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /** Applies role rules before the general API rule and denies unmatched requests. */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UserAccountRepository accounts,
                                            JwtAuthenticationConverter jwtAuthenticationConverter) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(
                        oauth2 -> oauth2
                                .jwt(jwt -> jwt
                                        .jwtAuthenticationConverter(jwtAuthenticationConverter))
                )
                .addFilterAfter(new JwtTenantFilter(accounts), BearerTokenAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth

                        .requestMatchers("/api/admin/driving-schools/**")
                        .hasRole("SYSTEM_ADMIN")

                        .requestMatchers(HttpMethod.POST,
                                "/api/admin/students/*/account", "/api/admin/instructors/*/account",
                                "/api/instructor/create", "/api/student-enrollment/create",
                                "/api/theory-topic/add").hasRole("SCHOOL_ADMIN")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/driving-schools/edit/*", "/api/student-enrollment/**")
                                .hasRole("SCHOOL_ADMIN")
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/instructor/update/**", "/api/student-enrollment/**", "/api/theory-topic/**")
                                .hasRole("SCHOOL_ADMIN")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/instructor/**", "/api/student/**",
                                "/api/student-enrollment/**", "/api/theory-topic/**")
                                .hasRole("SCHOOL_ADMIN")

                        .requestMatchers(HttpMethod.POST,
                                "/api/student/create", "/api/theory-lessons", "/api/theory-lesson-attendances")
                                .hasAnyRole("SCHOOL_ADMIN", "INSTRUCTOR")
                        .requestMatchers(HttpMethod.PUT,
                                "/api/student/update/*", "/api/theory-lessons/**", "/api/theory-lesson-attendances/**")
                                .hasAnyRole("SCHOOL_ADMIN", "INSTRUCTOR")
                        .requestMatchers(HttpMethod.DELETE,
                                "/api/theory-lessons/**", "/api/theory-lesson-attendances/**")
                                .hasAnyRole("SCHOOL_ADMIN", "INSTRUCTOR")

                        .requestMatchers("/api/**").authenticated()
                )
                .build();
    }


    /** Preserves OAuth scopes and maps Keycloak realm roles to authorities prefixed with {@code ROLE_}. */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {

        JwtGrantedAuthoritiesConverter scopeConverter =
                new JwtGrantedAuthoritiesConverter();

        JwtAuthenticationConverter converter =
                new JwtAuthenticationConverter();

        converter.setJwtGrantedAuthoritiesConverter(jwt -> {

            Collection<GrantedAuthority> authorities =
                    new ArrayList<>(scopeConverter.convert(jwt));

            Map<String, Object> realmAccess =
                    jwt.getClaimAsMap("realm_access");

            if (realmAccess != null
                    && realmAccess.get("roles") instanceof Collection<?> roles) {

                for (Object role : roles) {
                    if (role instanceof String roleName) {
                        authorities.add(
                                new SimpleGrantedAuthority("ROLE_" + roleName)
                        );
                    }
                }
            }

            return authorities;
        });

        return converter;
    }

}