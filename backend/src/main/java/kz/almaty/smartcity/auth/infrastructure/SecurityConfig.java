package kz.almaty.smartcity.auth.infrastructure;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Stateless JWT security chain. There is no server-side session and no Spring Security
 * {@code AuthenticationManager}/{@code UserDetailsService} indirection for login —
 * {@code LoginUseCase} checks credentials directly against the {@code identity.users}
 * table. {@link JwtAuthenticationFilter} is solely responsible for turning a validated
 * bearer token into a populated {@code SecurityContext} for every subsequent request.
 *
 * <p><b>Single authorization boundary:</b> since v1's separate API-Gateway layer is
 * gone, method-level {@code @PreAuthorize} (enabled below via
 * {@link EnableMethodSecurity}) is the ONLY authorization enforcement point in this
 * system. Every protected controller method must carry an explicit
 * {@code @PreAuthorize}; Phase 14's ArchUnit suite adds an automated check for this
 * (see roadmap Phase 14, Security Considerations).
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final MfaEnforcementFilter mfaEnforcementFilter;
    private final LoginRateLimitFilter loginRateLimitFilter;
    private final CorsConfigurationSource corsConfigurationSource;
    private final kz.almaty.smartcity.audit.infrastructure.SecurityAudit audit;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                           MfaEnforcementFilter mfaEnforcementFilter,
                           LoginRateLimitFilter loginRateLimitFilter,
                           CorsConfigurationSource corsConfigurationSource,
                           kz.almaty.smartcity.audit.infrastructure.SecurityAudit audit) {
        this.audit = audit;
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.mfaEnforcementFilter = mfaEnforcementFilter;
        this.loginRateLimitFilter = loginRateLimitFilter;
        this.corsConfigurationSource = corsConfigurationSource;
    }

    // Filters belong inside the Spring Security chain only. Prevent Spring Boot from
    // registering the same @Component filters as additional servlet-container filters.
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<LoginRateLimitFilter> rateLimitRegistration(LoginRateLimitFilter filter) {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<JwtAuthenticationFilter> jwtRegistration(JwtAuthenticationFilter filter) {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
    @Bean
    public org.springframework.boot.web.servlet.FilterRegistrationBean<MfaEnforcementFilter> mfaRegistration(MfaEnforcementFilter filter) {
        var registration = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, org.springframework.core.env.Environment environment) throws Exception {
        http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        // Swagger UI / OpenAPI docs (Рисунок 6 в дипломе) -- read-only API
                        // documentation, safe to expose without a token in this dev/demo setup.
                        // API documentation: open in development, absent in production (springdoc is disabled there).
                        .requestMatchers("/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").access((currentUser, requestContext) ->
                                new org.springframework.security.authorization.AuthorizationDecision(
                                        environment.acceptsProfiles(org.springframework.core.env.Profiles.of("dev"))))
                        // Only the truly anonymous auth endpoints are public. Everything else
                        // under /api/auth/** (mfa/enroll, mfa/verify, logout, sessions) needs a
                        // valid — possibly mfaPending — bearer token, which is why they fall
                        // through to the .authenticated() rule just below instead.
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register", "/api/auth/email-verify", "/api/auth/email-verify/resend",
                                "/api/auth/refresh", "/api/auth/password-reset/request",
                                "/api/auth/password-reset/confirm").permitAll()
                        .requestMatchers("/api/auth/**").authenticated()
                        // Mini-projects pass (see CONTINUATION.md "Mini-projects"): every
                        // genuinely public endpoint is listed explicitly here, never
                        // default-permitted, per this class's own rule above.
                        .requestMatchers(HttpMethod.GET, "/api/reference-data/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/fleet/vehicles/*/positions").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/complaints/*/attachments").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/complaints/attachments/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/complaints").permitAll()          // BR-CMP-08 anonymous submission
                        .requestMatchers(HttpMethod.GET, "/api/complaints/track/**").permitAll()   // reference-number / anonymous-token tracking
                        .requestMatchers(HttpMethod.GET, "/api/gis/map").permitAll()               // public city map
                        .requestMatchers(HttpMethod.GET, "/api/opendata/**").permitAll()           // open data portal
                        .requestMatchers(HttpMethod.POST, "/api/ai/chat").permitAll()              // AI assistant, incl. anonymous
                        .requestMatchers(HttpMethod.GET, "/api/ai/chat/**").permitAll()            // replay a conversation by session id
                        .requestMatchers(HttpMethod.GET, "/api/appointments/slots").permitAll()    // browse availability before login
                        .requestMatchers(HttpMethod.POST, "/api/security/csp-report").permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(eh -> eh
                        .authenticationEntryPoint((request, response, ex) -> writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                "UNAUTHORIZED", "Authentication required."))
                        .accessDeniedHandler((request, response, ex) -> { audit.refused("ACCESS_DENIED", request.getMethod(), request.getRequestURI()); writeJsonError(response, HttpServletResponse.SC_FORBIDDEN,
                                "FORBIDDEN", "You do not have permission to perform this action."); })
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(loginRateLimitFilter, JwtAuthenticationFilter.class)
                .addFilterAfter(mfaEnforcementFilter, LoginRateLimitFilter.class);
        return http.build();
    }

    private void writeJsonError(HttpServletResponse response, int status, String errorCode, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"errorCode\":\"" + errorCode + "\",\"message\":\"" + message + "\"}");
    }
}
