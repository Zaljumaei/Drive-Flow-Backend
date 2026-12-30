package com.zaljumaei.driveflow.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import com.zaljumaei.driveflow.security.user.Role;
import com.zaljumaei.driveflow.security.user.UserAccount;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import com.zaljumaei.driveflow.security.user.UserAccountRepository;
import com.zaljumaei.driveflow.tenantmanagement.TenantContext;

/** Establishes the driving school context for authenticated JWT requests. */
public class JwtTenantFilter extends OncePerRequestFilter {

    private final UserAccountRepository accounts;

    /** Uses the account repository to verify the identity and role in the token. */
    public JwtTenantFilter(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    /** Skips tenant resolution for global driving school administration. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());

        return path.equals("/api/admin/driving-schools") || path.startsWith("/api/admin/driving-schools/");
    }

    /** Checks the active school account and clears the tenant context even if request processing fails. */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        var authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)) {
            chain.doFilter(request, response);
            return;
        }

        var jwt = jwtAuthentication.getToken();

        // Require both the tenant ID and the user ID.
        if (!(jwt.getClaims().get("tenant_id") instanceof String tenantId)
                || !StringUtils.hasText(tenantId)
                || !StringUtils.hasText(jwt.getSubject())) {

            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        TenantContext.setCurrentTenant(tenantId);

        try {
            // Verify the active account and its school role within this tenant.
            boolean activeAccount = accounts
                    .findByKeycloakUserIdAndTenantId(
                            jwt.getSubject(), tenantId)
                    .filter(UserAccount::isActive)
                    .filter(account -> matchesSchoolRole(jwtAuthentication, account.getRole()))
                    .isPresent();

            if (!activeAccount) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            chain.doFilter(request, response);

        } finally {
            TenantContext.removeCurrentTenant();
        }
    }

    /** Requires exactly the local school role among the school roles granted by the token. */
    private boolean matchesSchoolRole(JwtAuthenticationToken authentication, Role localRole) {
        for (Role role : Role.values()) {
            if (role == Role.SYSTEM_ADMIN) {
                continue;
            }
            boolean granted = authentication.getAuthorities().contains(
                    new SimpleGrantedAuthority("ROLE_" + role.name()));
            if (granted != (role == localRole)) {
                return false;
            }
        }
        return localRole != Role.SYSTEM_ADMIN;
    }
}
