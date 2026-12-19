package com.deepshield.security;

import com.deepshield.entity.User;
import com.deepshield.repository.UserRepository;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import lombok.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.*;
import org.springframework.security.core.context.*;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.*;

@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final UserRepository users;

    @Override
    protected void doFilterInternal(HttpServletRequest r, HttpServletResponse s, FilterChain c)
            throws ServletException, IOException {
        String h = r.getHeader("Authorization");
        if (h != null && h.startsWith("Bearer ")) {
            jwt.validSubject(h.substring(7)).flatMap(users::findByEmailIgnoreCase)
                    .filter(u -> u.getStatus() == User.Status.ACTIVE)
                    .ifPresent(u -> {
                        var a = new UsernamePasswordAuthenticationToken(u, null,
                                AuthorityUtils.createAuthorityList("ROLE_" + u.getRole().getName().name()));
                        SecurityContextHolder.getContext().setAuthentication(a);
                    });
        }
        c.doFilter(r, s);
    }
}
