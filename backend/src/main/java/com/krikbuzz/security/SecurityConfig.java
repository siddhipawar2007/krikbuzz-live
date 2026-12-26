package com.krikbuzz.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean SecurityFilterChain filterChain(HttpSecurity http, JwtService jwt) throws Exception {
        http.csrf(c -> c.disable()) // no cookies: the token is sent explicitly in a header
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/admin/**", "/api/matches/*/simulate").hasRole("ADMIN")
                .requestMatchers("/api/auth/**", "/api/health", "/ws", "/error").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/matches", "/api/matches/*", "/api/matches/*/balls",
                        "/api/matches/*/leaderboard", "/api/matches/*/chat", "/api/news").permitAll()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll()) // static pages; admin data is protected by the API rules above
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req, res, ex) -> write(res, 401, "Please log in"))
                .accessDeniedHandler((req, res, ex) -> write(res, 403, "Admin access required")))
            .addFilterBefore(new JwtFilter(jwt), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void write(HttpServletResponse res, int status, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.getWriter().write("{\"status\":" + status + ",\"message\":\"" + message + "\"}");
    }
}
