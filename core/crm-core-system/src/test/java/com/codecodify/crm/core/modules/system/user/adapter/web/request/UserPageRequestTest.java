package com.codecodify.crm.core.modules.system.user.adapter.web.request;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserPageRequestTest {

    @Test
    void onlyAnAbsentDepartmentIdDisablesFiltering() {
        assertThat(request(null).toQuery().deptId()).isNull();
        assertThat(request("0").toQuery().deptId()).isZero();
        assertThat(request("9007199254740993").toQuery().deptId()).isEqualTo(9007199254740993L);
        assertThat(request(Long.toString(Long.MAX_VALUE)).toQuery().deptId()).isEqualTo(Long.MAX_VALUE);
    }

    @Test
    void malformedDepartmentIdsUseTheSharedControlledError() {
        for (String value : new String[]{"", " ", " 100", "100 ", "01", "+1", "-1", "1.0", "1e2",
                "9223372036854775808", "99999999999999999999999999999"}) {
            assertThatThrownBy(() -> request(value).toQuery()).isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("deptId 必须是非负十进制 long 整数");
        }
    }

    private static UserPageRequest request(String deptId) {
        return new UserPageRequest(null, null, deptId, null, null);
    }
}
