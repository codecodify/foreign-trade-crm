package com.codecodify.crm.core.modules.system.support.persistence;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** LIKE 模式通配符转义单元测试。 */
class SqlLikesTest {

    @Test
    void returnsNullForNullOrBlankInput() {
        assertThat(SqlLikes.containsPattern(null)).isNull();
        assertThat(SqlLikes.containsPattern("")).isNull();
        assertThat(SqlLikes.containsPattern("   ")).isNull();
    }

    @Test
    void trimsNormalTextAndWrapsWithWildcards() {
        assertThat(SqlLikes.containsPattern("  销售部  ")).isEqualTo("%销售部%");
    }

    @Test
    void escapesBackslashPercentAndUnderscore() {
        assertThat(SqlLikes.containsPattern("100%_a\\b")).isEqualTo("%100\\%\\_a\\\\b%");
    }
}
