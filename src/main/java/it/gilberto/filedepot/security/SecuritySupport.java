package it.gilberto.filedepot.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

public final class SecuritySupport {

    private SecuritySupport() {
    }

    public static DepotPrincipal principal(Authentication authentication) {
        var root = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_ROOT"::equals);
        return new DepotPrincipal(authentication.getName(), root);
    }
}
