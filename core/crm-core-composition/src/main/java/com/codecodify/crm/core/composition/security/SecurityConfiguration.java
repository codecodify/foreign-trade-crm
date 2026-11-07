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
 * 统一安全链与方法安全装配：唯一默认 SecurityFilterChain，默认请求要求登录，
 * 匿名端点由 PublicEndpointRegistry 审核后放行，方法权限经 @EnableMethodSecurity 生效。
 * Token 过滤器与待改密守卫在链内构造（非 Servlet Bean），保证只在安全链执行一次。
 * 仅在 Servlet Web 应用生效；System 不反向依赖本配置。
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
                .addFilterAfter(guardFilter, TokenAuthenticationFilter.class);
        return http.build();
    }
}
