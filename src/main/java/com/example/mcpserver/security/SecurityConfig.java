package com.example.mcpserver.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Security configuration for the MCP server.
 *
 * <p>All endpoints (except {@code /actuator/health}) require a valid Bearer token:
 * <pre>
 *   Authorization: Bearer mock-token-12345
 * </pre>
 *
 * <p>Valid tokens are comma-separated in {@code application.properties}:
 * <pre>
 *   mcp.security.tokens=mock-token-12345,test-token-abcde,dev-token-98765
 * </pre>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // -------------------------------------------------------------------------
    // Inner filter bean
    // -------------------------------------------------------------------------

    /**
     * Stateless Bearer-token filter.
     * Reads the {@code Authorization: Bearer <token>} header and
     * compares it against the configured token list.
     */
    @Component
    public static class BearerTokenFilter extends OncePerRequestFilter {

        private static final Logger log = LoggerFactory.getLogger(BearerTokenFilter.class);

        private final List<String> validTokens;

        public BearerTokenFilter(
                @Value("${mcp.security.tokens:mock-token-12345,test-token-abcde,dev-token-98765}")
                String tokensConfig) {
            this.validTokens = List.of(tokensConfig.split(","));
            log.info("BearerTokenFilter – {} token(s) configured", this.validTokens.size());
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request,
                                        HttpServletResponse response,
                                        FilterChain chain)
                throws ServletException, IOException {

            String path = request.getRequestURI();

            // Actuator health/info pass through without authentication
            if (path.startsWith("/actuator/health") || path.startsWith("/actuator/info")) {
                chain.doFilter(request, response);
                return;
            }

            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7).trim();
                if (validTokens.contains(token)) {
                    log.debug("Valid bearer token for [{}]", path);
                    var auth = new UsernamePasswordAuthenticationToken(
                            "mcp-client", null,
                            List.of(new SimpleGrantedAuthority("ROLE_MCP_CLIENT")));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    chain.doFilter(request, response);
                    return;
                }
                log.warn("Invalid bearer token for [{}]", path);
            } else {
                log.debug("No bearer token for [{}]", path);
            }

            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("""
                    {
                      "error": "unauthorized",
                      "message": "Valid Bearer token required.",
                      "hint": "Add header: Authorization: Bearer <token>",
                      "configuredVia": "application.properties → mcp.security.tokens"
                    }
                    """);
        }
    }

    // -------------------------------------------------------------------------
    // Security filter chain
    // -------------------------------------------------------------------------

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   BearerTokenFilter bearerTokenFilter)
            throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .anyRequest().authenticated()
            )
            .addFilterBefore(bearerTokenFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
