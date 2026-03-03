package com.example.demo.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger logger = LoggerFactory.getLogger(SecurityConfig.class);

    @Autowired
    private CustomUserDetailsService userDetailsService;

    @Autowired
    private CustomOAuth2UserService customOAuth2UserService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ClientRegistrationRepository clientRegistrationRepository;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        // Public Pages
                        .requestMatchers("/", "/home", "/login", "/register", "/forgot-password", "/verify-code",
                                "/reset-password")
                        .permitAll()
                        .requestMatchers("/homestays/**", "/search", "/contact", "/about", "/api/ai/**").permitAll()
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/uploads/**", "/webjars/**").permitAll()

                        // User (Guest) Pages
                        .requestMatchers("/user/**", "/api/user/**").hasRole("USER")

                        // Homestay Owner Pages
                        .requestMatchers("/homestay/**", "/api/homestay/**").hasRole("HOMESTAY")

                        // Admin Pages
                        .requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")

                        // Any other request must be authenticated
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .successHandler((request, response, authentication) -> {
                            String username = authentication.getName();
                            String role = authentication.getAuthorities().stream()
                                    .findFirst()
                                    .map(a -> a.getAuthority())
                                    .orElse("");

                            logger.info("Đăng nhập thành công - Username: {}, Role: {}", username, role);

                            if (role.equals("ROLE_ADMIN")) {
                                logger.info("Chuyển hướng người dùng {} đến trang Admin Dashboard", username);
                                response.sendRedirect("/admin/dashboard");
                            } else if (role.equals("ROLE_HOMESTAY")) {
                                logger.info("Chuyển hướng người dùng {} đến trang Homestay Dashboard", username);
                                response.sendRedirect("/homestay/dashboard");
                            } else if (role.equals("ROLE_USER")) {
                                logger.info("Chuyển hướng người dùng {} đến Trang Chủ", username);
                                response.sendRedirect("/");
                            } else {
                                logger.warn("Vai trò không xác định cho người dùng {}, chuyển hướng về trang chủ",
                                        username);
                                response.sendRedirect("/");
                            }
                        })
                        .failureHandler((request, response, exception) -> {
                            String username = request.getParameter("username");
                            logger.error("Đăng nhập thất bại cho username: {} - Lý do: {}", username,
                                    exception.getMessage());

                            if (exception instanceof org.springframework.security.authentication.DisabledException) {
                                response.sendRedirect("/login?error=true&locked=true");
                            } else {
                                response.sendRedirect("/login?error=true");
                            }
                        })
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessHandler((request, response, authentication) -> {
                            if (authentication != null) {
                                String username = authentication.getName();
                                logger.info("Người dùng {} đã đăng xuất", username);
                            }
                            response.sendRedirect("/login?logout=true");
                        })
                        .permitAll())
                .oauth2Login(oauth2 -> oauth2
                        .loginPage("/login")
                        .authorizationEndpoint(authorization -> authorization
                                .authorizationRequestResolver(
                                        authorizationRequestResolver(clientRegistrationRepository)))
                        .userInfoEndpoint(userInfo -> userInfo
                                .userService(customOAuth2UserService))
                        .successHandler((request, response, authentication) -> {
                            String role = authentication.getAuthorities().stream()
                                    .findFirst()
                                    .map(a -> a.getAuthority())
                                    .orElse("");

                            if (role.equals("ROLE_ADMIN")) {
                                response.sendRedirect("/admin/dashboard");
                            } else if (role.equals("ROLE_HOMESTAY")) {
                                response.sendRedirect("/homestay/dashboard");
                            } else {
                                response.sendRedirect("/");
                            }
                        }))
                // CSRF is enabled by default - ignore for AI endpoints to simplify chatbot
                // integration
                .csrf(csrf -> csrf
                        .ignoringRequestMatchers("/api/ai/**"))
                .exceptionHandling(ex -> ex
                        .accessDeniedPage("/403") // Forbidden
                );

        return http.build();
    }

    @Autowired
    public void configureGlobal(AuthenticationManagerBuilder auth) throws Exception {
        auth.userDetailsService(userDetailsService)
                .passwordEncoder(passwordEncoder);
    }

    private OAuth2AuthorizationRequestResolver authorizationRequestResolver(
            ClientRegistrationRepository clientRegistrationRepository) {

        DefaultOAuth2AuthorizationRequestResolver authorizationRequestResolver = new DefaultOAuth2AuthorizationRequestResolver(
                clientRegistrationRepository, "/oauth2/authorization");

        authorizationRequestResolver.setAuthorizationRequestCustomizer(
                customizer -> customizer.additionalParameters(params -> params.put("prompt", "select_account")));

        return authorizationRequestResolver;
    }
}
