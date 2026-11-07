package com.codecodify.crm.core.modules.system.user.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 用户聚合的创建恢复、局部变更与值对象校验。 */
class UserTest {

    @Test
    void newInstanceRejectsBlankUsernameOrNickname() {
        assertThatThrownBy(() -> User.newInstance(" ", "hash", "张三", null, null, null,
                new User.LocalTimePair(null, null), false, 0, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("username");
        assertThatThrownBy(() -> User.newInstance("admin", "hash", "", null, null, null,
                new User.LocalTimePair(null, null), false, 0, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nickname");
    }

    @Test
    void newInstanceRejectsOverlongUsernameOrNickname() {
        assertThatThrownBy(() -> User.newInstance("u".repeat(65), "hash", "张三", null, null, null,
                new User.LocalTimePair(null, null), false, 0, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("username");
        assertThatThrownBy(() -> User.newInstance("admin", "hash", "张".repeat(65), null, null, null,
                new User.LocalTimePair(null, null), false, 0, null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("nickname");
    }

    @Test
    void restoreKeepsWorkTimePairAndHasNoPendingChanges() {
        User user = restored();
        assertThat(user.id()).isEqualTo(9L);
        assertThat(user.username().value()).isEqualTo("admin");
        assertThat(user.nickname().value()).isEqualTo("管理员");
        assertThat(user.deptId()).isEqualTo(100L);
        assertThat(user.workTime().overridden()).isTrue();
        assertThat(user.workTime().requireStart()).isEqualTo(LocalTime.of(8, 30));
        assertThat(user.passwordChangeRequired()).isTrue();
        assertThat(user.status()).isEqualTo(UserStatus.ENABLED);
        assertThat(user.changes()).isEmpty();
    }

    @Test
    void fieldMutationsRecordChangesIndependently() {
        User user = restored();
        user.rename(new Nickname("新名字"));
        user.assignDept(null);
        user.changeEmail(null);
        user.changeMobile("13800001111");
        user.changeRemark("备注");
        assertThat(user.changes()).containsExactlyInAnyOrder(User.Change.NICKNAME, User.Change.DEPT_ID,
                User.Change.EMAIL, User.Change.MOBILE, User.Change.REMARK);
        assertThat(user.deptId()).isNull();
        assertThat(user.email()).isNull();
    }

    @Test
    void changePasswordClearsChangeRequiredFlagInSameChange() {
        User user = restored();
        user.changePassword("new-hash");
        assertThat(user.password()).isEqualTo("new-hash");
        assertThat(user.passwordChangeRequired()).isFalse();
        assertThat(user.changes()).containsExactlyInAnyOrder(User.Change.PASSWORD,
                User.Change.PASSWORD_CHANGE_REQUIRED);
    }

    @Test
    void changeWorkTimeRejectsInvalidPairs() {
        User user = restored();
        user.changeWorkTime(WorkTime.FOLLOW_GLOBAL);
        assertThat(user.workTime().overridden()).isFalse();

        assertThatThrownBy(() -> new WorkTime(LocalTime.of(9, 0), null))
                .isInstanceOf(com.codecodify.crm.core.common.error.BusinessException.class);
        assertThatThrownBy(() -> new WorkTime(LocalTime.of(18, 0), LocalTime.of(9, 0)))
                .isInstanceOf(com.codecodify.crm.core.common.error.BusinessException.class);
        assertThatThrownBy(() -> new WorkTime(LocalTime.of(9, 0), LocalTime.of(9, 0)))
                .isInstanceOf(com.codecodify.crm.core.common.error.BusinessException.class);
    }

    @Test
    void persistedIdRejectsUnsavedInstance() {
        User user = User.newInstance("admin", "hash", "管理员", null, null, null,
                new User.LocalTimePair(null, null), false, 0, null);
        assertThat(user.id()).isNull();
        assertThatThrownBy(user::persistedId).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void usernameRemainsImmutable() {
        User user = restored();
        user.assertUsernameUnchanged("admin");
        assertThatThrownBy(() -> user.assertUsernameUnchanged("root"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("username");
    }

    private static User restored() {
        return User.restore(9L, "admin", "hash", "管理员", 100L, "a@b.com", "13800000000",
                new User.LocalTimePair(LocalTime.of(8, 30), LocalTime.of(17, 30)), true, 0, "备注");
    }
}
