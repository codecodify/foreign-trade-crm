package com.codecodify.crm.core.modules.customer.profile.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户名下联系人一等公民领域集合（First-Class Domain Collection）：
 * 统一封装“同一客户最多 1 个主联系人、首个联系人自动成为主联系人、切换主联系人时原主联系人降级、
 * 删除主联系人后最早创建的剩余联系人自动递补”的核心领域规则。
 */
public final class CustomerContacts {

    private final long customerId;
    private final List<Contact> contacts;

    private CustomerContacts(long customerId, List<Contact> contacts) {
        this.customerId = customerId;
        this.contacts = List.copyOf(contacts);
    }

    /** 以按创建时间与 ID 升序排列的未删除联系人列表构造领域集合。 */
    public static CustomerContacts of(long customerId, List<Contact> activeContactsOrderedByCreation) {
        return new CustomerContacts(
                customerId,
                activeContactsOrderedByCreation == null ? List.of() : activeContactsOrderedByCreation);
    }

    /**
     * 新增联系人时的主联系人协调：
     * <ul>
     *   <li>若当前客户尚无任何联系人或尚无主联系人，则新联系人强制设为主联系人；</li>
     *   <li>若已有主联系人且本次请求显式指定为主联系人，则将原主联系人降为普通联系人；</li>
     *   <li>否则新联系人为普通联系人。</li>
     * </ul>
     *
     * @param requestedPrimary 调用方请求的主联系人标志（可为 null）
     * @return 新联系人及需要同步更新降级的既有联系人结果
     */
    public AdditionDecision decideForNewContact(Boolean requestedPrimary) {
        boolean hasAnyPrimary = contacts.stream().anyMatch(Contact::primaryContact);
        if (contacts.isEmpty() || !hasAnyPrimary) {
            return new AdditionDecision(true, List.of());
        }
        if (Boolean.TRUE.equals(requestedPrimary)) {
            List<Contact> demoted = new ArrayList<>();
            for (Contact existing : contacts) {
                if (existing.primaryContact()) {
                    existing.markPrimary(false);
                    demoted.add(existing);
                }
            }
            return new AdditionDecision(true, List.copyOf(demoted));
        }
        return new AdditionDecision(false, List.of());
    }

    /**
     * 将指定联系人切换为主联系人，同时将原主联系人降为普通联系人。
     *
     * @param targetContactId    目标联系人 ID
     * @param expectedCustomerId 可选校验的所属客户 ID
     * @return 状态发生变更（需持久化更新）的联系人列表
     */
    public List<Contact> switchPrimaryTo(long targetContactId, Long expectedCustomerId) {
        if (expectedCustomerId != null && expectedCustomerId != customerId) {
            throw new BusinessException(CustomerErrorCodes.CONTACT_CUSTOMER_MISMATCH);
        }
        Contact target = contacts.stream()
                .filter(item -> item.persistedId() == targetContactId)
                .findFirst()
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CONTACT_NOT_FOUND));
        if (expectedCustomerId != null && target.customerId() != expectedCustomerId) {
            throw new BusinessException(CustomerErrorCodes.CONTACT_CUSTOMER_MISMATCH);
        }

        List<Contact> mutated = new ArrayList<>();
        for (Contact contact : contacts) {
            if (contact.persistedId() != targetContactId && contact.primaryContact()) {
                contact.markPrimary(false);
                mutated.add(contact);
            }
        }
        if (!target.primaryContact()) {
            target.markPrimary(true);
            mutated.add(target);
        }
        return List.copyOf(mutated);
    }

    /**
     * 主联系人被删除后的自动递补：若剩余未删除联系人中无主联系人，自动将最早创建的一条提升为主联系人。
     *
     * @return 被提升为主联系人的实体；若无需递补或无剩余联系人则返回空列表
     */
    public List<Contact> promoteEarliestIfNoPrimaryRemains() {
        if (contacts.isEmpty() || contacts.stream().anyMatch(Contact::primaryContact)) {
            return List.of();
        }
        Contact earliest = contacts.getFirst();
        earliest.markPrimary(true);
        return List.of(earliest);
    }

    /** 新增联系人时的主次判定结果。 */
    public record AdditionDecision(boolean primaryForNewContact, List<Contact> demotedContacts) {
        public AdditionDecision {
            demotedContacts = List.copyOf(demotedContacts);
        }
    }
}
