package com.kobo.kobo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // CSRF 보호는 기본값(켬). Thymeleaf th:action 폼에는 _csrf 토큰이 자동으로 들어감
                // 결제사에서 돌아오는 성공/실패 주소는 전부 GET 이라 예외로 둘 곳이 없음
                .authorizeHttpRequests(auth -> auth
                        // 업로드 폴더는 썸네일·프로필·미리보기만 공개. 판매 파일 폴더는 절대 열리면 안 됨
                        .requestMatchers("/", "/auth/**", "/products/**", "/notices", "/notices/**", "/uploads/thumbnails/**", "/uploads/profiles/**", "/uploads/previews/**", "/css/**", "/js/**", "/images/**").permitAll()
                        // 오류 페이지(/error)는 로그인 없이도 보여야 함 (403·404 화면이 다시 로그인 화면으로 튕기지 않게)
                        .requestMatchers("/error", "/error/**").permitAll()
                        // 크리에이터 공개 프로필은 보기(GET)만 로그인 없이 공개. 팔로우/해제(POST)는 로그인이 필요
                        .requestMatchers(HttpMethod.GET, "/creators/*").permitAll()
                        .requestMatchers("/creator/**").hasRole("CREATOR")
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .formLogin(login -> login
                        .loginPage("/auth/login")
                        .loginProcessingUrl("/auth/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", true)
                        // 정지된 계정(LockedException)은 별도 안내 문구로 보냄
                        .failureHandler((req, res, ex) -> res.sendRedirect(req.getContextPath()
                                + (ex instanceof LockedException ? "/auth/login?suspended=true" : "/auth/login?error=true")))
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/auth/logout")
                        .logoutSuccessUrl("/")
                        .invalidateHttpSession(true)
                );
        return http.build();
    }
}
