package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.datapermission.application.dto.BizMemberItem;
import com.codecodify.crm.core.modules.system.datapermission.application.port.BizMemberPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.testing.system.DirectSystemTransactions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 协作成员应用服务测试：参数校验、用户存在校验及读写持久化委派。 */
class BizMemberServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-10T08:00:00Z");

    private final BizMemberPort port = mock(BizMemberPort.class);
    private final UserApi userApi = mock(UserApi.class);
    private final AuditOperatorResolver operatorResolver = mock(AuditOperatorResolver.class);

    private BizMemberService service;

    @BeforeEach
    void setUp() {
        when(operatorResolver.resolve()).thenReturn(99L);
        service = new BizMemberService(port, userApi, operatorResolver,
                Clock.fixed(NOW, ZoneOffset.UTC), DirectSystemTransactions.stub());
    }

    @Test
    void addMemberValidatesUserAndDelegatesUpsert() {
        service.addMember(" customer ", 1001L, 2002L, BizMemberItem.READ_WRITE);

        verify(userApi).validateUsersExist(List.of(2002L));
        verify(port).upsert("customer", 1001L, 2002L, 10, 99L, NOW);
    }

    @Test
    void addMemberRejectsInvalidInputsAndMissingUser() {
        assertThatThrownBy(() -> service.addMember(" ", 1L, 2L, 10))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> service.addMember("customer", 0L, 2L, 10))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> service.addMember("customer", 1L, 2L, 99))
                .isInstanceOf(InvalidParameterException.class);
        verifyNoInteractions(port);

        doThrow(new BusinessException(SystemErrorCodes.USER_NOT_FOUND))
                .when(userApi).validateUsersExist(List.of(404L));
        assertThatThrownBy(() -> service.addMember("customer", 1L, 404L, 20))
                .isInstanceOf(BusinessException.class);
        verifyNoInteractions(port);
    }

    @Test
    void removeGetAndFindLevelDelegateToPort() {
        when(port.findActiveMembers("order", 88L))
                .thenReturn(List.of(new BizMemberItem(10L, 10), new BizMemberItem(11L, 20)));
        when(port.findPermissionLevel("order", 88L, 11L)).thenReturn(Optional.of(20));

        service.removeMember("order", 88L, 10L);
        verify(port).deleteByMember("order", 88L, 10L, 99L, NOW);
        assertThat(service.getMembers("order", 88L)).hasSize(2);
        assertThat(service.findPermissionLevel("order", 88L, 11L)).contains(20);
        assertThat(service.findPermissionLevel("order", 0L, 11L)).isEmpty();
    }
}
