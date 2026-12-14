package com.falcon.booking.security.config;

import com.falcon.booking.security.jwt.JwtFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtFilter jwtFilter;

    @Autowired
    public SecurityConfig(JwtFilter jwtFilter) {
        this.jwtFilter = jwtFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        //AUTH & DOCS
                        .requestMatchers("/v1/auth/register-admin").hasRole("ADMIN")
                        .requestMatchers("/v1/auth/**").permitAll()
                        .requestMatchers("/v1/health/**", "/error").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()

                        // FLIGHTS GENERATIONS
                        .requestMatchers("/v1/flights/generations", "/v1/flights/generations/**").hasRole("ADMIN")

                        // FLIGHTS
                        .requestMatchers(HttpMethod.POST, "/v1/flights", "/v1/flights/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/v1/flights", "/v1/flights/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/v1/flights", "/v1/flights/**").permitAll()

                        // MY PROFILE
                        .requestMatchers("/v1/passengers/me", "/v1/passengers/me/**").hasAnyRole("CLIENT", "ADMIN")

                        // MY RESERVATIONS
                        .requestMatchers(HttpMethod.GET, "/v1/reservations/me").hasAnyRole("CLIENT", "ADMIN")

                        // RESERVATIONS
                        .requestMatchers(HttpMethod.GET, "/v1/reservations/flight/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/v1/reservations/*/with-details").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/v1/reservations/*").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/v1/reservations/*/cancel").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/v1/reservations/*/cancel/passenger").permitAll()
                        .requestMatchers(HttpMethod.PATCH, "/v1/reservations/*/cancel/passenger/*").permitAll()

                        // CHECK-IN
                        .requestMatchers("/v1/check-in", "/v1/check-in/**").permitAll()

                        // BOARDING PASSES
                        .requestMatchers(HttpMethod.GET, "/v1/boarding-passes/*/download").permitAll()
                        .requestMatchers(HttpMethod.GET, "/v1/boarding-passes/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/v1/boarding-passes/board/*").hasRole("ADMIN")

                        //PAYMENTS
                        .requestMatchers("/v1/payments", "/v1/payments/**").permitAll()

                        //COUNTRIES
                        .requestMatchers(HttpMethod.GET, "/v1/countries", "/v1/countries/**").permitAll()

                        //ROUTES
                        .requestMatchers(HttpMethod.GET, "/v1/routes", "/v1/routes/**").permitAll()

                        //CATALOG
                        .requestMatchers("/v1/catalog", "/v1/catalog/**").permitAll()

                        //ADMIN ONLY
                        .requestMatchers(
                                "/v1/airplane-types", "/v1/airplane-types/**",
                                "/v1/passengers", "/v1/passengers/**",
                                "/v1/airports", "/v1/airports/**",
                                "/v1/routes", "/v1/routes/**"
                        ).hasRole("ADMIN")

                        .requestMatchers("/v1/admin", "/v1/admin/**").hasRole("ADMIN")

                        .anyRequest().hasRole("ADMIN")

                ).exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Forbidden"))
                ).addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

}
