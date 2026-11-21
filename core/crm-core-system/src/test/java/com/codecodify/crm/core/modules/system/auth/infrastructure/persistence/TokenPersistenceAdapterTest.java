package com.codecodify.crm.core.modules.system.auth.infrastructure.persistence;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageQuery;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageView;
import com.codecodify.crm.core.modules.system.auth.application.dto.StoredToken;
import com.codecodify.crm.core.modules.system.auth.application.dto.TokenEntry;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 令牌持久化适配器测试：验证落库与查询仅传 SHA-256 十六进制摘要，不传明文令牌。 */
@ExtendWith(MockitoExtension.class)
class TokenPersistenceAdapterTest {

    private static final Instant NOW = Instant.parse("2026-11-10T08:00:00Z");

    @Mock
    private UserTokenMapper tokenMapper;
    @Mock
    private LoginLogMapper loginLogMapper;

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), LoginLogPO.class);
    }

    private TokenPersistenceAdapter adapter() {
        return new TokenPersistenceAdapter(tokenMapper, loginLogMapper, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void insertStoresSha256HexDigestInsteadOfRawToken() {
        String raw = "raw-secret-token";
        String expectedHash = TokenHashes.sha256(raw);
        assertThat(expectedHash).hasSize(64).isLowerCase().isNotEqualTo(raw);

        when(tokenMapper.insert(any(UserTokenPO.class))).thenAnswer(invocation -> {
            UserTokenPO row = invocation.getArgument(0);
            row.setId(55L);
            return 1;
        });

        long id = adapter().insert(
                new TokenEntry(7L, raw, NOW.plusSeconds(3600), NOW, "127.0.0.1", "agent"),
                7L, NOW);

        assertThat(id).isEqualTo(55L);
        ArgumentCaptor<UserTokenPO> captor = ArgumentCaptor.forClass(UserTokenPO.class);
        verify(tokenMapper).insert(captor.capture());
        assertThat(captor.getValue().getToken()).isEqualTo(expectedHash).isNotEqualTo(raw);
    }

    @Test
    void findValidByTokenQueriesBySha256HashAndSkipsBlankInput() {
        var adapter = adapter();
        assertThat(adapter.findValidByToken(null, NOW)).isEmpty();
        assertThat(adapter.findValidByToken("   ", NOW)).isEmpty();
        verifyNoInteractions(tokenMapper);

        String raw = "raw-secret-token";
        String expectedHash = TokenHashes.sha256(raw);
        StoredToken expected = new StoredToken(55L, 7L, NOW.plusSeconds(1200), NOW);
        when(tokenMapper.selectValidByToken(expectedHash, NOW)).thenReturn(expected);

        assertThat(adapter.findValidByToken(raw, NOW)).contains(expected);
        verify(tokenMapper).selectValidByToken(expectedHash, NOW);
    }

    @Test
    void revokeByTokenDeletesBySha256Hash() {
        var adapter = adapter();
        adapter.revokeByToken(" ", 7L, NOW);
        verifyNoInteractions(tokenMapper);

        String raw = "raw-secret-token";
        String expectedHash = TokenHashes.sha256(raw);
        adapter.revokeByToken(raw, 7L, NOW);

        verify(tokenMapper).logicalDeleteByToken(expectedHash, 7L, NOW, NOW.toEpochMilli());
    }

    @Test
    @SuppressWarnings("unchecked")
    void queryPageMapsFiltersPaginationAndRows() {
        LoginLogPO row = LoginLogPO.of("alice", true, "10.0.0.1", "Mozilla", "OK", NOW);
        row.setId(88L);
        Page<LoginLogPO> mapperPage = new Page<>(2, 20);
        mapperPage.setTotal(15);
        mapperPage.setRecords(List.of(row));
        when(loginLogMapper.selectPage(any(Page.class), any())).thenReturn(mapperPage);

        Instant start = NOW.minusSeconds(3600);
        Instant end = NOW.plusSeconds(60);
        LoginLogPageView view = adapter().queryPage(
                new LoginLogPageQuery(2, 20, "ali%", "10.0", true, start, end));

        assertThat(view.total()).isEqualTo(15L);
        assertThat(view.items()).hasSize(1);
        assertThat(view.items().getFirst().id()).isEqualTo(88L);
        assertThat(view.items().getFirst().username()).isEqualTo("alice");
        assertThat(view.items().getFirst().success()).isTrue();
        assertThat(view.items().getFirst().ip()).isEqualTo("10.0.0.1");

        ArgumentCaptor<Page<LoginLogPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper<LoginLogPO>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(loginLogMapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2L);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(20L);
        assertThat(wrapperCaptor.getValue().getSqlSegment())
                .contains("username LIKE")
                .contains("ip LIKE")
                .contains("success =")
                .contains("create_time >=")
                .contains("create_time <=")
                .contains("ORDER BY create_time DESC,id DESC");
    }
}
