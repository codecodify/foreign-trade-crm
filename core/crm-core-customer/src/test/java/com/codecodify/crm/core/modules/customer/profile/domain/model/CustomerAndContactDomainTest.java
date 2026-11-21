package com.codecodify.crm.core.modules.customer.profile.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 客户与联系人领域聚合根行为、局部更新及状态约束测试。
 */
class CustomerAndContactDomainTest {

    private static final Instant NOW = Instant.parse("2026-11-21T08:00:00.123Z");

    @Test
    void createPrivateCustomerPopulatesNormalizedFieldsAndDefaults() {
        Customer customer = Customer.createPrivate(
                "  Acme Industrial Co., Ltd. ",
                "https://www.acme-ind.com/index.html",
                "US",
                null,
                null,
                "EXHIBITION",
                "VIP, CantonFair, VIP",
                10L,
                100L,
                NOW,
                null,
                "重点跟进");

        assertThat(customer.name()).isEqualTo("Acme Industrial Co., Ltd.");
        assertThat(customer.normalizedName()).isEqualTo("acme industrial");
        assertThat(customer.domain()).isEqualTo("acme-ind.com");
        assertThat(customer.level()).isEqualTo(CustomerLevel.C);
        assertThat(customer.stage()).isEqualTo(CustomerStage.POTENTIAL);
        assertThat(customer.tags()).isEqualTo("VIP,CantonFair");
        assertThat(customer.dealStatus()).isFalse();
        assertThat(customer.lockStatus()).isFalse();
        assertThat(customer.changes()).isEmpty();
    }

    @Test
    void partialUpdateTracksOnlyChangedColumnsAndRecomputesNormalizedFields() {
        Customer customer = Customer.restore(
                1001L, "Old Name Ltd", "old name", "https://old.com", "old.com",
                "US", CustomerLevel.C, CustomerStage.POTENTIAL, "WEBSITE", "tag1",
                10L, 100L, NOW, null, null, null, 0L, false, false, null, null, "旧备注");

        customer.updateProfile(
                FieldChange.of("New Brand GmbH"),
                FieldChange.of(null),
                FieldChange.absent(),
                FieldChange.of("A"),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.of("tag1, tag2, tag1"),
                FieldChange.absent(),
                FieldChange.of(null));

        assertThat(customer.name()).isEqualTo("New Brand GmbH");
        assertThat(customer.normalizedName()).isEqualTo("new brand");
        assertThat(customer.website()).isNull();
        assertThat(customer.domain()).isNull();
        assertThat(customer.countryCode()).isEqualTo("US");
        assertThat(customer.level()).isEqualTo(CustomerLevel.A);
        assertThat(customer.tags()).isEqualTo("tag1,tag2");
        assertThat(customer.remark()).isNull();
        assertThat(customer.changes()).containsExactlyInAnyOrder(
                Customer.Change.NAME,
                Customer.Change.WEBSITE,
                Customer.Change.LEVEL,
                Customer.Change.TAGS,
                Customer.Change.REMARK);
    }

    @Test
    void markDealtUpgradesLevelBelowBToBAndPreservesA() {
        Customer levelC = Customer.restore(
                1L, "C Customer", "c customer", null, null, "DE",
                CustomerLevel.C, CustomerStage.SAMPLE, null, null,
                10L, 100L, NOW, null, null, null, 0L, false, false, null, null, null);
        levelC.markDealt();
        assertThat(levelC.dealStatus()).isTrue();
        assertThat(levelC.level()).isEqualTo(CustomerLevel.B);
        assertThat(levelC.changes()).containsExactlyInAnyOrder(
                Customer.Change.DEAL_STATUS, Customer.Change.LEVEL);

        Customer levelA = Customer.restore(
                2L, "A Customer", "a customer", null, null, "DE",
                CustomerLevel.A, CustomerStage.DEAL, null, null,
                10L, 100L, NOW, null, null, null, 0L, false, false, null, null, null);
        levelA.markDealt();
        assertThat(levelA.dealStatus()).isTrue();
        assertThat(levelA.level()).isEqualTo(CustomerLevel.A);
        assertThat(levelA.changes()).containsExactly(Customer.Change.DEAL_STATUS);
    }

    @Test
    void assertDeletableAndInPrivatePoolEnforceDomainConstraints() {
        Customer dealt = Customer.restore(
                1L, "Dealt", "dealt", null, null, null,
                CustomerLevel.B, CustomerStage.DEAL, null, null,
                10L, 100L, NOW, null, null, null, 0L, true, false, null, null, null);
        assertThatThrownBy(dealt::assertDeletable)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_DEAL_DELETE_FORBIDDEN);

        Customer locked = Customer.restore(
                2L, "Locked", "locked", null, null, null,
                CustomerLevel.C, CustomerStage.INQUIRY, null, null,
                10L, 100L, NOW, null, null, null, 0L, false, true, null, null, null);
        assertThatThrownBy(locked::assertDeletable)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_LOCKED_CANNOT_DELETE);

        Customer inPool = Customer.restore(
                3L, "Pool", "pool", null, null, null,
                CustomerLevel.C, CustomerStage.POTENTIAL, null, null,
                null, null, null, 10L, NOW, "退回公海", 0L, false, false, null, null, null);
        assertThatThrownBy(inPool::assertInPrivatePool)
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(CustomerErrorCodes.CUSTOMER_IN_POOL_READ_ONLY);
    }

    @Test
    void contactComputesNormalizedFieldsAndTracksChanges() {
        Contact contact = Contact.create(
                1001L, "Hans Mueller", "Purchasing Manager",
                "Hans@Bayern-Tools.DE", "0049-89-123456", "+49 170 987654",
                true, "主采购");
        assertThat(contact.normalizedEmail()).isEqualTo("hans@bayern-tools.de");
        assertThat(contact.emailDomain()).isEqualTo("bayern-tools.de");
        assertThat(contact.normalizedMobile()).isEqualTo("+4989123456");
        assertThat(contact.normalizedWhatsapp()).isEqualTo("+49170987654");

        Contact restored = Contact.restore(
                2001L, 1001L, contact.name(), contact.title(), contact.email(),
                contact.normalizedEmail(), contact.emailDomain(), contact.mobile(),
                contact.normalizedMobile(), contact.whatsapp(), contact.normalizedWhatsapp(),
                true, contact.remark());
        // 切换为公共邮箱后 emailDomain 应自动清空为 null
        restored.updateProfile(
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.of("hans.personal@gmail.com"),
                FieldChange.absent(),
                FieldChange.absent(),
                FieldChange.absent());
        assertThat(restored.normalizedEmail()).isEqualTo("hans.personal@gmail.com");
        assertThat(restored.emailDomain()).isNull();
        assertThat(restored.changes()).containsExactly(Contact.Change.EMAIL);
    }

    @Test
    void customerOwnershipAndCustomerContactsEnforceInvariantsAndPrimaryOrchestration() {
        CustomerOwnership privateOwnership = CustomerOwnership.newPrivate(10L, 100L, NOW);
        assertThat(privateOwnership.isPrivate()).isTrue();
        assertThat(privateOwnership.isInPool()).isFalse();

        assertThat(CustomerLevel.D.upgradeOnFirstDeal()).isEqualTo(CustomerLevel.B);
        assertThat(CustomerLevel.A.upgradeOnFirstDeal()).isEqualTo(CustomerLevel.A);
        assertThat(CustomerLevel.C.higherOf(CustomerLevel.A)).isEqualTo(CustomerLevel.A);
        assertThat(CustomerLevel.B.higherOf(CustomerLevel.E)).isEqualTo(CustomerLevel.B);

        Contact c1 = Contact.restore(
                2001L, 1001L, "First", null, null, null, null, null, null, null, null, true, null);
        Contact c2 = Contact.restore(
                2002L, 1001L, "Second", null, null, null, null, null, null, null, null, false, null);
        CustomerContacts roster = CustomerContacts.of(1001L, List.of(c1, c2));

        var switched = roster.switchPrimaryTo(2002L, 1001L);
        assertThat(switched).containsExactly(c1, c2);
        assertThat(c1.primaryContact()).isFalse();
        assertThat(c2.primaryContact()).isTrue();
    }
}
