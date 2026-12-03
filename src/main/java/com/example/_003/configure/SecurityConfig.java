package com.example._003.configure;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // 关闭 CSRF
                .csrf(csrf -> csrf.disable())
                // 允许跨域
                .cors(Customizer.withDefaults())
                // 不需要创建 Session（无状态认证）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> response.setStatus(401)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/login/**", "/api/register/**", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/warehouse/getWarehouse").permitAll()
                        .requestMatchers("/api/Manager/**").denyAll()
                        .requestMatchers(HttpMethod.POST, "/api/orders/createOrder").hasRole("USER")
                        .requestMatchers("/api/orders/dispatch-batch", "/api/orders/rider/**",
                                "/api/orders/dispatch/**").hasRole("RIDER")
                        .anyRequest().authenticated()
                )
                // 将 JWT 过滤器放到 UsernamePasswordAuthenticationFilter 之前
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
