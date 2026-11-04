package com.ddip.backend.common.config;

import com.ddip.backend.common.handler.OAuth2SuccessHandler;
import com.ddip.backend.common.security.auth.CustomUserDetailsService;
import com.ddip.backend.common.security.utils.CustomAccessDeniedHandler;
import com.ddip.backend.common.security.utils.CustomAuthenticationEntryPoint;
import com.ddip.backend.common.security.auth.JwtAuthenticationFilter;
import com.ddip.backend.common.security.auth.JwtTokenFilter;
import com.ddip.backend.common.security.auth.JwtUtils;
import com.ddip.backend.common.security.oauth2.CustomOAuth2UserService;
import com.ddip.backend.common.security.utils.ProfileCompleteAuthorizationManager;
import com.ddip.backend.common.security.service.TokenBlackListService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtUtils jwtUtils;
    private final CustomAuthenticationEntryPoint entryPoint;
    private final OAuth2SuccessHandler oAuth2SuccessHandler;
    private final TokenBlackListService tokenBlackListService;
    private final CustomAccessDeniedHandler accessDeniedHandler;
    private final CustomOAuth2UserService customOAuth2UserService;
    private final CustomUserDetailsService customUserDetailsService;
    private final ProfileCompleteAuthorizationManager profileCompleteAuthorizationManager;


    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        AuthenticationManager authenticationManager = authenticationManager(http.getSharedObject(AuthenticationConfiguration.class));

        JwtAuthenticationFilter jwtAuthenticationFilter =
                new JwtAuthenticationFilter(authenticationManager, tokenBlackListService, jwtUtils);

        JwtTokenFilter jwtTokenFilter =
                new JwtTokenFilter(jwtUtils, tokenBlackListService, customUserDetailsService);

        http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        .requestMatchers("/error",
                                "/oauth2/**", "/login/oauth2/**", "/login/oauth2/code/**", "/api/users/login",
                                "/oauth2/callback/**", "/api/users/refresh-token", "/api/users/register",
                                "/api/users/find-password","/api/users/update-profile","/api/search/**",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html","/ws/**").permitAll()

                        // /api/crowd/{projectId} 아래 permitAll보다 먼저 검증되어야 함 (liked가 projectId 자리와 겹침)
                        .requestMatchers(HttpMethod.GET, "/api/crowd/liked").access(profileCompleteAuthorizationManager)

                        .requestMatchers(HttpMethod.GET, "/api/auction", "/api/auction/{auctionId}",
                                "/api/crowd","/api/crowd/{projectId}").permitAll()

                        // admin 먼저 검증 절대 바꾸지 말것
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")

                        // 이후 일반 User 검증
                        .requestMatchers("/api/**").access(profileCompleteAuthorizationManager)
                        .anyRequest().authenticated()
                )

                .oauth2Login(oauth2 -> oauth2
                        .userInfoEndpoint(userInfo -> userInfo
                                .userService(customOAuth2UserService))
                        .successHandler(oAuth2SuccessHandler)
                )
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .addFilterBefore(jwtTokenFilter,
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterAt(jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        // 운영 프론트(Vercel) + 로컬 개발.
        // allowCredentials(true) 와 함께 쓰려면 와일드카드는 Origins 가 아닌 OriginPatterns 로 지정해야 한다.
        config.setAllowedOriginPatterns(List.of(
                "https://ddip-web.vercel.app",
                "https://ddip-eight.vercel.app",
                // Vercel 프리뷰/개별 배포 URL (kanghanseo2015-4052 스코프)
                "https://ddip-*-kanghanseo2015-4052s-projects.vercel.app",
                "http://localhost:3000"
        ));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(List.of("Authorization", "X-Requested-With", "Content-Type"));
        config.setExposedHeaders(List.of("Authorization", "access_token"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
