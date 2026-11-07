package com.codecodify.crm.core.modules.system.user.adapter.api;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import com.codecodify.crm.core.modules.system.user.application.UserApplicationService;
import com.codecodify.crm.core.modules.system.user.application.dto.UserView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 用户公开 API 适配的字段映射与错误透传。 */
@ExtendWith(MockitoExtension.class)
class UserApiImplTest {

    @Mock UserApplicationService userService;

    @InjectMocks UserApiImpl api;

    private static UserView view(long id, int status) {
        return new UserView(id, "admin", "管理员", 100L, "a@b.com", "13800001111",
                null, null, false, status, null, Instant.parse("2026-10-25T08:00:00Z"));
    }

    @Test
    void mapsViewToDtoWithoutPasswordOrWorkTime() {
        when(userService.getUser(105L)).thenReturn(Optional.of(view(105L, 0)));
        Optional<UserDto> result = api.getUser(105L);
        assertThat(result).isPresent();
        UserDto dto = result.orElseThrow();
        assertThat(dto.id()).isEqualTo(105L);
        assertThat(dto.username()).isEqualTo("admin");
        assertThat(dto.nickname()).isEqualTo("管理员");
        assertThat(dto.deptId()).isEqualTo(100L);
        assertThat(dto.email()).isEqualTo("a@b.com");
        assertThat(dto.mobile()).isEqualTo("13800001111");
        assertThat(dto.status()).isZero();
    }

    @Test
    void missingUserYieldsEmptyWithoutError() {
        when(userService.getUser(999L)).thenReturn(Optional.empty());
        assertThat(api.getUser(999L)).isEmpty();
    }

    @Test
    void batchQueriesIncludeDisabledUsers() {
        when(userService.getUsers(List.of(1L, 2L))).thenReturn(List.of(view(1L, 0), view(2L, 1)));
        List<UserDto> result = api.getUsers(List.of(1L, 2L));
        assertThat(result).hasSize(2);
        assertThat(result.get(1).status()).isEqualTo(1);
    }

    @Test
    void deptQueryDelegatesAndReturnsSnapshot() {
        when(userService.getUsersByDeptIds(List.of(100L))).thenReturn(List.of(view(1L, 0)));
        assertThat(api.getUsersByDeptIds(List.of(100L))).hasSize(1);
        assertThat(api.getUsersByDeptIds(null)).isEmpty();
    }

    @Test
    void validateUsersExistPropagatesBusinessError() {
        org.mockito.Mockito.doThrow(new BusinessException(SystemErrorCodes.USER_NOT_FOUND))
                .when(userService).validateUsersExist(List.of(404L));
        assertThatThrownBy(() -> api.validateUsersExist(List.of(404L)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.USER_NOT_FOUND));
    }

    @Test
    void disableUserReusesStatusTransition() {
        api.disableUser(105L);
        verify(userService).updateUserStatus(105L, 1);
    }
}
