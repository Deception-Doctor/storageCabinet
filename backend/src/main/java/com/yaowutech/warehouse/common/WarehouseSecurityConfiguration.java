package com.yaowutech.warehouse.common;

import com.yaowutech.helix.sdk.useraccess.common.UserAccessError;
import com.yaowutech.helix.sdk.useraccess.common.UserAccessResponse;
import com.yaowutech.helix.sdk.useraccess.security.UserAccessAuthenticationFilter;
import com.yaowutech.helix.sdk.useraccess.security.UserAccessSecurityErrors;
import com.yaowutech.helix.sdk.useraccess.service.AccessService;
import com.yaowutech.helix.sdk.useraccess.service.AuthService;
import com.yaowutech.helix.sdk.useraccess.service.SessionService;
import com.yaowutech.helix.sdk.useraccess.service.TokenService;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

/**
 * 复用用户权限 SDK 的 JWT 校验与会话服务，仅声明本应用的接口边界。
 * SDK 默认链是 anyRequest().denyAll()，宿主必须显式放行自己的业务路径。
 * @author warehouse
 * @since 2026-12-11
 */
@Configuration
@EnableMethodSecurity
public class WarehouseSecurityConfiguration {
    /** 开放登录和刷新，保护本人信息、权限管理和出入库接口。 */
    @Bean
    public SecurityFilterChain warehouseSecurity(HttpSecurity http, TokenService tokens, AuthService auth,
            AccessService access, SessionService sessions, ObjectMapper json) throws Exception {
        UserAccessSecurityErrors errors = (response, error) -> {
            response.setStatus(error.getError().getHttpStatus());
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(json.writeValueAsString(UserAccessResponse.failure(error)));
        };
        var filter = new UserAccessAuthenticationFilter(tokens, auth, access, sessions, errors);
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        .requestMatchers("/ui/auth/login", "/ui/auth/refresh").permitAll()
                        .requestMatchers("/ui/auth/**").authenticated()
                        .requestMatchers("/ui/system/**").hasAuthority("menu:basic-info")
                        .requestMatchers("/api/**").authenticated()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().denyAll())
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint((request, response, error) ->
                                errors.write(response, UserAccessError.AUTH_SESSION_EXPIRED.exception()))
                        .accessDeniedHandler((request, response, error) ->
                                errors.write(response, UserAccessError.ACCESS_DENIED.exception())))
                .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
