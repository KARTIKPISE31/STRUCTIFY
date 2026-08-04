package com.structify.config;

import com.structify.service.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Hashing passwords with strength factor of 12
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authenticationProvider(authenticationProvider())
            // Route Authorizations
            .authorizeHttpRequests(authorize -> authorize
                // Public paths
                .requestMatchers(
                    "/",
                    "/db-check",
                    "/demo",
                    "/register",
                    "/register/user",
                    "/register/builder",
                    "/login",
                    "/forgot-password",
                    "/css/**",
                    "/js/**",
                    "/images/**"
                ).permitAll()
                
                // Role-based protected paths
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/builder/**").hasRole("BUILDER")
                .requestMatchers("/user/**", "/projects/**").hasAnyRole("USER", "BUILDER", "ADMIN")
                
                // Any other page requires general authentication
                .anyRequest().authenticated()
            )
            // Custom Form Login
            .formLogin(form -> form
                .loginPage("/login")
                .usernameParameter("email") // Login with email
                .passwordParameter("password")
                .defaultSuccessUrl("/dashboard", true) // Redirect to role-routing dashboard
                .failureUrl("/login?error=true")
                .permitAll()
            )
            // Custom Logout configuration
            .logout(logout -> logout
                .logoutRequestMatcher(new AntPathRequestMatcher("/logout"))
                .logoutSuccessUrl("/login?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            )
            // Enable CSRF protection for Thymeleaf forms
            .csrf(csrf -> csrf.ignoringRequestMatchers("/db-check")) // Ignore check endpoint for utility calls
            .headers(headers -> headers.frameOptions(frame -> frame.disable()));

        return http.build();
    }
}
