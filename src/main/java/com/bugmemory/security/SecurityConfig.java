package com.bugmemory.security;

import com.bugmemory.repository.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepository) {
        return username -> userRepository.findByUsername(username)
                .map(u -> new User(
                        u.getUsername(),
                        u.getPassword(),
                        List.of(new SimpleGrantedAuthority(u.getRole()))
                ))
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public TokenHelper tokenHelper(
            @Value("${app.jwt.secret:BugMemoryDefaultSecretKeyChangeInProduction2026!}") String secret,
            @Value("${app.jwt.expiration-ms:86400000}") long expirationMs,
            ObjectMapper objectMapper
    ) {
        return new TokenHelper(secret, expirationMs, objectMapper);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            TokenHelper tokenHelper,
            UserDetailsService userDetailsService
    ) throws Exception {
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(tokenHelper, userDetailsService);

        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/index.html", "/favicon.ico").permitAll()
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/api/health", "/error").permitAll()
                        .requestMatchers("/h2-console/**").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Authentication required\"}");
                }))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(List.of("*"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    public static class TokenHelper {
        private static final String HMAC_ALGORITHM = "HmacSHA256";
        private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
        private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

        private final byte[] secretBytes;
        private final long expirationMs;
        private final ObjectMapper objectMapper;

        public TokenHelper(String secret, long expirationMs, ObjectMapper objectMapper) {
            this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
            this.expirationMs = expirationMs;
            this.objectMapper = objectMapper;
        }

        public String generateToken(String username, String role) {
            try {
                long nowSec = Instant.now().getEpochSecond();
                long expSec = nowSec + Math.max(1, expirationMs / 1000L);

                Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("sub", username);
                payload.put("role", role);
                payload.put("iat", nowSec);
                payload.put("exp", expSec);

                String encodedHeader = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(header));
                String encodedPayload = URL_ENCODER.encodeToString(objectMapper.writeValueAsBytes(payload));
                String signingInput = encodedHeader + "." + encodedPayload;
                String signature = sign(signingInput);
                return signingInput + "." + signature;
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to generate JWT token", ex);
            }
        }

        public String extractUsername(String token) {
            if (token == null || token.isBlank()) {
                return null;
            }
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return null;
            }
            try {
                String signingInput = parts[0] + "." + parts[1];
                String expectedSig = sign(signingInput);
                if (!MessageDigest.isEqual(
                        expectedSig.getBytes(StandardCharsets.UTF_8),
                        parts[2].getBytes(StandardCharsets.UTF_8)
                )) {
                    return null;
                }

                byte[] payloadBytes = URL_DECODER.decode(parts[1]);
                Map<String, Object> claims = objectMapper.readValue(payloadBytes, new TypeReference<>() {});
                Object expObj = claims.get("exp");
                if (expObj instanceof Number expNum) {
                    if (Instant.now().getEpochSecond() >= expNum.longValue()) {
                        return null;
                    }
                }
                Object subObj = claims.get("sub");
                return subObj != null ? subObj.toString() : null;
            } catch (Exception ex) {
                return null;
            }
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        private String sign(String data) throws Exception {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
            byte[] sigBytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return URL_ENCODER.encodeToString(sigBytes);
        }
    }

    public static class JwtAuthenticationFilter extends OncePerRequestFilter {
        private final TokenHelper tokenHelper;
        private final UserDetailsService userDetailsService;

        public JwtAuthenticationFilter(TokenHelper tokenHelper, UserDetailsService userDetailsService) {
            this.tokenHelper = tokenHelper;
            this.userDetailsService = userDetailsService;
        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request,
                HttpServletResponse response,
                FilterChain filterChain
        ) throws ServletException, IOException {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7).trim();
                String username = tokenHelper.extractUsername(token);
                if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                    try {
                        UserDetails userDetails = userDetailsService.loadUserByUsername(username);
                        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                                userDetails,
                                null,
                                userDetails.getAuthorities()
                        );
                        authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authToken);
                    } catch (UsernameNotFoundException ignored) {
                        SecurityContextHolder.clearContext();
                    }
                }
            }
            filterChain.doFilter(request, response);
        }
    }
}
