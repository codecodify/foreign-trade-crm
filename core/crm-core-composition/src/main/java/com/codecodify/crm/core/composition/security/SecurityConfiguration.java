package com.codecodify.crm.core.composition.security;

import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.security.InitialPasswordGuardFilter;
import com.codecodify.crm.core.modules.system.security.JsonAccessDeniedHandler;
import com.codecodify.crm.core.modules.system.security.JsonAuthenticationEntryPoint;
import com.codecodify.crm.core.modules.system.security.TokenAuthenticationFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.savedrequest.NullRequestCache;
import tools.jackson.databind.ObjectMapper;

/**
 * 全局安全过滤链与方法级权限配置：默认所有请求需要认证，
 * 匿名接口由 PublicEndpointRegistry 校验后放行，方法权限通过 @EnableMethodSecurity 启用。
 * Token 过滤器与强制改密守卫直接构造在安全链内部（不注册为 Servlet Bean），避免在链路外重复执行。
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity(jsr250Enabled = true)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import({EndpointAuthorizationAudit.class, PublicEndpointRegistry.class})
public class SecurityConfiguration {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthApplicationService authService,
                                                   PublicEndpointRegistry publicEndpoints, ObjectMapper objectMapper)
            throws Exception {
        JsonAuthenticationEntryPoint entryPoint = new JsonAuthenticationEntryPoint(objectMapper);
        JsonAccessDeniedHandler deniedHandler = new JsonAccessDeniedHandler(objectMapper);
        TokenAuthenticationFilter tokenFilter =
                new TokenAuthenticationFilter(authService, publicEndpoints, entryPoint, objectMapper);
        MaskingContextCleanupFilter maskingCleanupFilter = new MaskingContextCleanupFilter();
        InitialPasswordGuardFilter guardFilter = new InitialPasswordGuardFilter(objectMapper);
        http
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(deniedHandler))
                .authorizeHttpRequests(rules -> rules
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(publicEndpoints).permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(tokenFilter, AnonymousAuthenticationFilter.class)
                .addFilterBefore(maskingCleanupFilter, TokenAuthenticationFilter.class)
                .addFilterAfter(guardFilter, TokenAuthenticationFilter.class);
        return http.build();
    }
}
