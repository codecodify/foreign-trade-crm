package com.codecodify.crm.core.modules.system.security;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Token 过滤器测试：匿名跳过、无 Bearer 放行、有效建身份、无效 401、服务故障 503、结束清理上下文。 */
class TokenAuthenticationFilterTest {

    private final AuthApplicationService authService = mock(AuthApplicationService.class);
    private final RequestMatcher publicEndpoints = mock(RequestMatcher.class);
    private final AuthenticationEntryPoint entryPoint = mock(AuthenticationEntryPoint.class);
    private final ObjectMapper objectMapper = new JsonMapper();
    private TokenAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new TokenAuthenticationFilter(authService, publicEndpoints, entryPoint, objectMapper);
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest request(String uri, String bearer) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", uri);
        if (bearer != null) {
            request.addHeader("Authorization", "Bearer " + bearer);
        }
        return request;
    }

    @Test
    void publicEndpointSkipsTokenAuthenticationEvenWithStaleBearer() throws Exception {
        when(publicEndpoints.matches(any())).thenReturn(true);
        var chain = mock(FilterChain.class);
        filter.doFilter(request("/admin-api/system/auth/login", "stale"), new MockHttpServletResponse(), chain);
        verify(chain).doFilter(any(), any());
        verify(authService, never()).authenticate(any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void missingBearerProceedsWithoutAuthentication() throws Exception {
        when(publicEndpoints.matches(any())).thenReturn(false);
        var chain = mock(FilterChain.class);
        filter.doFilter(request("/admin-api/system/user/page", null), new MockHttpServletResponse(), chain);
        verify(chain).doFilter(any(), any());
        verify(authService, never()).authenticate(any());
    }

    @Test
    void validTokenEstablishesAuthenticationAndClearsAfterRequest() throws Exception {
        when(publicEndpoints.matches(any())).thenReturn(false);
        LoginUser user = new LoginUser(7L, 100L, Set.of("system:dept:query"), Set.of("BOSS"), false);
        when(authService.authenticate("good")).thenReturn(Optional.of(user));
        var seen = new java.util.concurrent.atomic.AtomicReference<Object>();
        FilterChain chain = (req, res) -> seen.set(SecurityContextHolder.getContext().getAuthentication());

        filter.doFilter(request("/admin-api/system/dept/get", "good"), new MockHttpServletResponse(), chain);

        assertThat(seen.get()).isInstanceOf(TokenAuthentication.class);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void invalidTokenInvokesEntryPointForUnauthorized() throws Exception {
        when(publicEndpoints.matches(any())).thenReturn(false);
        when(authService.authenticate("bad")).thenReturn(Optional.empty());
        var chain = mock(FilterChain.class);

        filter.doFilter(request("/admin-api/system/dept/get", "bad"), new MockHttpServletResponse(), chain);

        verify(entryPoint).commence(any(), any(), any(InsufficientAuthenticationException.class));
        verify(chain, never()).doFilter(any(), any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void serviceFaultReturnsServiceUnavailableNotCredentialError() throws Exception {
        when(publicEndpoints.matches(any())).thenReturn(false);
        when(authService.authenticate("tok")).thenThrow(mock(DataAccessException.class));
        var response = new MockHttpServletResponse();
        var chain = mock(FilterChain.class);

        filter.doFilter(request("/admin-api/system/dept/get", "tok"), response, chain);

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(response.getContentAsString()).contains("\"code\":503");
        verify(entryPoint, never()).commence(any(), any(), any());
    }
}
