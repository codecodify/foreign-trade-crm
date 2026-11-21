package com.codecodify.crm.core.modules.system.datapermission.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration.TableDataPermissionRule;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 数据权限规则登记与系统表显式豁免配置测试。 */
class DataPermissionQueryConfigurationTest {

    @Test
    void preRegistersAllCoreSystemTablesWithExemptionReasons() {
        var config = new DataPermissionQueryConfiguration();
        assertThat(config.exemptedReasons()).containsKeys(
                "sys_dept", "sys_user", "sys_user_token", "sys_login_log",
                "sys_role", "sys_menu", "sys_user_role", "sys_role_menu",
                "sys_role_dept", "sys_biz_member");
        assertThat(config.isExempted("`SYS_USER`")).isTrue();
    }

    @Test
    void enforcesRuleValidationAndPreventsContradictoryExemptionOverrides() {
        var config = new DataPermissionQueryConfiguration();
        var rule = new TableDataPermissionRule("crm_customer", "customer", "id", "dept_id", "owner_user_id",
                "crm:customer:query");
        config.registerTableRule(rule);
        config.registerStatementRule("com.codecodify.crm.CustomerMapper.updateById", "crm:customer:update", true);

        assertThat(config.findTableRule("CRM_CUSTOMER")).isPresent();
        assertThat(config.resolvePermission("com.codecodify.crm.CustomerMapper.updateById", rule))
                .isEqualTo("crm:customer:update");
        assertThat(config.isWriteOperation("com.codecodify.crm.CustomerMapper.selectList", false)).isFalse();
        assertThat(config.isWriteOperation("com.codecodify.crm.CustomerMapper.updateById", false)).isTrue();

        assertThatThrownBy(() -> config.exemptTable("crm_customer", "企图覆盖已登记业务表"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> config.registerTableRule(
                new TableDataPermissionRule("sys_user", null, null, "dept_id", null, "system:user:query")))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new TableDataPermissionRule("bad;table", null, null, "dept_id", null, "a:b:c"))
                .isInstanceOf(InvalidParameterException.class);
    }
}
