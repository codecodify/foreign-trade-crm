package com.codecodify.crm.core.modules.customer.dedup.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistCreateCommand;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistView;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckQuery;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupCheckResult;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.DedupMatchItem;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerBlacklistPort;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerDedupQueryPort;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistMatchType;
import com.codecodify.crm.core.modules.customer.dedup.domain.repository.CustomerBlacklistRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 建档黑名单与多维度查重服务单元测试。
 */
class CustomerBlacklistAndDedupServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-21T11:00:00Z");

    private final CustomerBlacklistRepository blacklistRepository = mock(CustomerBlacklistRepository.class);
    private final CustomerBlacklistPort blacklistPort = mock(CustomerBlacklistPort.class);
    private final CustomerDedupQueryPort dedupQueryPort = mock(CustomerDedupQueryPort.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final SensitiveFormatter sensitiveFormatter = mock(SensitiveFormatter.class);
    private final CustomerAuditOperatorResolver operatorResolver = () -> 10L;
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private CustomerBlacklistService blacklistService;
    private CustomerDedupService dedupService;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenAnswer(_ -> new SimpleTransactionStatus());
        var writeTx = new CustomerWriteTransactions(tm);
        blacklistService = new CustomerBlacklistService(
                blacklistRepository, blacklistPort, operatorResolver, writeTx, clock);
        dedupService = new CustomerDedupService(
                blacklistPort, dedupQueryPort, userApi, deptApi, sensitiveFormatter);
    }

    @Test
    void createBlacklistRejectsDuplicateEntryAndPublicEmailDomain() {
        when(blacklistRepository.existsActiveByTypeAndValue(BlacklistMatchType.DOMAIN, "competitor.de"))
                .thenReturn(true);

        assertThatThrownBy(() -> blacklistService.createBlacklist(
                new BlacklistCreateCommand(2, "https://www.competitor.de", "同行", 0)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.BLACKLIST_ALREADY_EXISTS);

        assertThatThrownBy(() -> blacklistService.createBlacklist(
                new BlacklistCreateCommand(2, "gmail.com", "公共邮箱", 0)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.BLACKLIST_PUBLIC_DOMAIN_FORBIDDEN);
    }

    @Test
    void activeCheckMasksSensitiveMatchedValuesAndEnrichesOwnerAndDeptSummary() {
        when(blacklistPort.findEnabledMatches(eq("john@acme.de"), eq(Set.of("acme.de")), eq("acme tools")))
                .thenReturn(List.of(new BlacklistView(1L, 1, "john@acme.de", "john@acme.de", "投诉客户", 0, NOW)));
        when(dedupQueryPort.findExactMatches(
                eq("acme tools"), eq(Set.of("acme.de")), eq("john@acme.de"),
                eq("+4989123456"), any(), any(), any(), eq(false)))
                .thenReturn(List.of(new DedupMatchItem(
                        5001L, "Acme Tools GmbH", "PRIVATE", 20L, null, 100L, null,
                        "EMAIL", "john@acme.de")));
        when(dedupQueryPort.findFuzzyCompanyMatches(eq("acme tools"), eq(Set.of(5001L))))
                .thenReturn(List.of(new DedupMatchItem(
                        5002L, "Acme Tools International", "POOL", null, null, null, null,
                        "COMPANY_NAME", "Acme Tools International")));
        when(userApi.getUsers(Set.of(20L)))
                .thenReturn(List.of(new UserDto(20L, "sales2", "李业务", 100L, null, null, 0)));
        when(deptApi.getDepts(Set.of(100L)))
                .thenReturn(List.of(new DeptDto(100L, 0L, "欧洲一部", 20L, 0)));
        when(sensitiveFormatter.format(SensitiveType.EMAIL, "john@acme.de", MaskingMode.ALWAYS_MASKED, "customer:contact:plain"))
                .thenReturn("j***@acme.de");

        DedupCheckResult result = dedupService.check(new DedupCheckQuery(
                "Acme Tools Co., Ltd.", "https://www.acme.de", "John@Acme.de", "0049-89-123456", null, null, null));

        assertThat(result.blocked()).isTrue();
        assertThat(result.blacklistHits()).singleElement().satisfies(hit -> {
            assertThat(hit.matchType()).isEqualTo(1);
            assertThat(hit.maskedValue()).isEqualTo("j***@acme.de");
            assertThat(hit.reason()).isEqualTo("投诉客户");
        });
        assertThat(result.exactMatches()).singleElement().satisfies(match -> {
            assertThat(match.customerId()).isEqualTo(5001L);
            assertThat(match.ownershipState()).isEqualTo("PRIVATE");
            assertThat(match.ownerNickname()).isEqualTo("李业务");
            assertThat(match.deptName()).isEqualTo("欧洲一部");
            assertThat(match.maskedMatchedValue()).isEqualTo("j***@acme.de");
        });
        assertThat(result.fuzzyMatches()).singleElement().satisfies(fuzzy -> {
            assertThat(fuzzy.customerId()).isEqualTo(5002L);
            assertThat(fuzzy.ownershipState()).isEqualTo("POOL");
            assertThat(fuzzy.ownerNickname()).isNull();
            assertThat(fuzzy.deptName()).isNull();
        });
    }

    @Test
    void validateBeforeCreateDistinguishesBlacklistPrivateDuplicateAndPoolDuplicate() {
        // 1. 命中黑名单
        when(blacklistPort.findEnabledMatches(any(), any(), eq("blacklisted tech")))
                .thenReturn(List.of(new BlacklistView(1L, 3, "Blacklisted Tech", "blacklisted tech", "黑名单", 0, NOW)));
        assertThatThrownBy(() -> dedupService.validateBeforeCustomerCreate(
                "Blacklisted Tech Co., Ltd.", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_BLACKLISTED);

        // 2. 命中他人私海客户
        when(blacklistPort.findEnabledMatches(any(), any(), eq("private tech"))).thenReturn(List.of());
        when(dedupQueryPort.findExactMatches(eq("private tech"), any(), any(), any(), any(), any(), any(), anyBoolean()))
                .thenReturn(List.of(new DedupMatchItem(
                        5001L, "Private Tech Co", "PRIVATE", 20L, null, 100L, null, "COMPANY_NAME", "Private Tech Co")));
        assertThatThrownBy(() -> dedupService.validateBeforeCustomerCreate(
                "Private Tech Co", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_DUPLICATE_IN_PRIVATE);

        // 3. 命中公海客户
        when(blacklistPort.findEnabledMatches(any(), any(), eq("pool tech"))).thenReturn(List.of());
        when(dedupQueryPort.findExactMatches(eq("pool tech"), any(), any(), any(), any(), any(), any(), anyBoolean()))
                .thenReturn(List.of(new DedupMatchItem(
                        5002L, "Pool Tech Co", "POOL", null, null, null, null, "COMPANY_NAME", "Pool Tech Co")));
        assertThatThrownBy(() -> dedupService.validateBeforeCustomerCreate(
                "Pool Tech Co", null, null, null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_DUPLICATE_IN_POOL);
    }
}
