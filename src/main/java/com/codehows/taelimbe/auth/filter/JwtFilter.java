package com.codehows.taelimbe.auth.filter;

import com.codehows.taelimbe.auth.security.UserPrincipal;
import com.codehows.taelimbe.auth.service.JwtService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            try {
                String token = authHeader.substring(7);
                Claims claims = jwtService.parseAllClaims(token);

                if (claims != null) {
                    String username = claims.getSubject();
                    Long userId = claims.get("userId", Long.class);
                    String role = claims.get("role", String.class);
                    Long storeId = claims.get("storeId", Long.class);

                    if (username != null && userId != null) {
                        if (role == null) role = "USER";

                        UserPrincipal principal = new UserPrincipal(
                                userId, username, role, storeId
                        );

                        List<SimpleGrantedAuthority> authorities =
                                List.of(new SimpleGrantedAuthority("ROLE_" + role));

                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(
                                        principal, null, authorities
                                );

                        SecurityContextHolder.getContext().setAuthentication(authentication);
                        log.debug("Authentication successful for user: {} (userId: {})", username, userId);
                    } else {
                        logParseFailure(request);
                    }
                } else {
                    logParseFailure(request);
                }
            } catch (Exception e) {
                log.warn("JWT token validation failed, uri={}, msg={}", request.getRequestURI(), e.getMessage());
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }

    private void logParseFailure(HttpServletRequest request) {
        if (request.getRequestURI().startsWith("/events/notifications")) {
            log.debug("SSE JWT parse skipped, uri={}", request.getRequestURI());
        } else {
            log.warn("Failed to parse JWT token, uri={}", request.getRequestURI());
        }
    }
}
