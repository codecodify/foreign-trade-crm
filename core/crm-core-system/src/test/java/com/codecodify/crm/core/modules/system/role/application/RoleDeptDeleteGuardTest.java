package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RoleDeptDeleteGuardTest {

    private final RoleQueryPort queries = mock(RoleQueryPort.class);
    private RoleDeptDeleteGuard guard;

    @BeforeEach
    void setUp() {
        guard = new RoleDeptDeleteGuard(queries);
    }

    @Test
    void checkDeletableAllowsWhenDeptNotReferenced() {
        when(queries.hasActiveDeptReferenceForUpdate(100L)).thenReturn(false);

        assertThatCode(() -> guard.checkDeletable(100L)).doesNotThrowAnyException();
        verify(queries).hasActiveDeptReferenceForUpdate(100L);
    }

    @Test
    void checkDeletableThrowsWhenDeptReferencedByActiveRole() {
        when(queries.hasActiveDeptReferenceForUpdate(200L)).thenReturn(true);

        assertThatThrownBy(() -> guard.checkDeletable(200L))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getErrorCode()).isEqualTo(SystemErrorCodes.ROLE_DATA_SCOPE_DEPT_REFERENCED));
        verify(queries).hasActiveDeptReferenceForUpdate(200L);
    }
}
