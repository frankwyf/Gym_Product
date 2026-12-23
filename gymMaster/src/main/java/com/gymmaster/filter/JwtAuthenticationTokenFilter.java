package com.gymmaster.filter;

import java.io.IOException;
import java.util.Objects;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.gymmaster.entity.LoginUser;
import com.gymmaster.operations.AdminAccessClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.server.ResponseStatusException;
import com.gymmaster.utils.JwtUtil;
import com.gymmaster.utils.RedisCache;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;

/**
 * Servlet filter that validates the JWT on every request.
 * Supports both the legacy {@code token} header and the standard
 * {@code Authorization: Bearer <token>} header.
 */
@Component
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationTokenFilter.class);

    @Autowired
    RedisCache redisCache;

    @Autowired
    AdminAccessClient adminAccess;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (path.startsWith("/ops/v1/")) {
            try {
                var access = adminAccess.verify(request.getHeader("Authorization"));
                var authorities = access.permissions().stream().map(SimpleGrantedAuthority::new).toList();
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(access, null, authorities));
            } catch (ResponseStatusException e) {
                response.setStatus(e.getStatus().value());
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        String token = resolveToken(request);
        if (token == null || token.isEmpty()) {
            chain.doFilter(request, response);
            return;
        }

        String userid;
        String sessionId;
        try {
            Claims claims = JwtUtil.parseJWT(token);
            userid = claims.getSubject();
            sessionId = claims.getId();
        } catch (JwtException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        } catch (Exception e) {
            log.warn("Failed to parse JWT token", e);
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        String redisKey = "login" + userid;
        LoginUser user = redisCache.getCacheObject(redisKey);
        String activeSession = redisCache.getCacheObject("session:" + userid);
        if (Objects.isNull(user) || sessionId == null || !sessionId.equals(activeSession)) {
            // Token valid but session expired from Redis — return 401, not 500.
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
        chain.doFilter(request, response);
    }

    /** Supports {@code token} header (legacy) and {@code Authorization: Bearer} header. */
    private String resolveToken(HttpServletRequest request) {
        String token = request.getHeader("token");
        if (token != null && !token.isEmpty()) {
            return token;
        }
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        return null;
    }
}
