package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCreateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerUpdateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Contact;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerLevel;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerStage;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 客户管理应用服务，负责客户建档、局部更新、删除校验、详情查询、场景分页与脱敏导出。
 */
@Service
@RequiredArgsConstructor
public class CustomerApplicationService {

    static final String BIZ_TYPE_CUSTOMER = "customer";
    static final String PERM_CUSTOMER_QUERY = "customer:customer:query";
    static final String PERM_CUSTOMER_UPDATE = "customer:customer:update";
    static final String PERM_POOL_QUERY = "customer:pool:query";
    static final String PERM_CONTACT_PLAIN = "customer:contact:plain";
    static final int EXPORT_MAX_ROWS = 2_000;

    private final CustomerRepository customerRepository;
    private final CustomerQueryPort customerQueries;
    private final ContactRepository contactRepository;
    private final ContactQueryPort contactQueries;
    private final List<CustomerReferenceDeleteGuard> deleteGuards;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final CurrentUserAccessor currentUserAccessor;
    private final PermissionChecker permissionChecker;
    private final DataPermissionApi dataPermissionApi;
    private final SensitiveFormatter sensitiveFormatter;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerProfileValidator profileValidator;
    private final CustomerWriteTransactions writeTransactions;
    private final Clock clock;

    /**
     * 新建私海客户（可同时附带首位主联系人）：
     * 默认归属当前登录用户（或指定的启用负责人），校验负责人及其所属部门处于启用状态。
     */
    public long createCustomer(CustomerCreateCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        profileValidator.validateCustomer(
                command.name(), command.website(), command.countryCode(),
                command.source(), command.tags(), command.remark());
        CustomerLevel level = CustomerLevel.fromCodeOrDefault(command.level());
        CustomerStage stage = CustomerStage.fromCodeOrDefault(command.stage());
        CustomerCreateCommand.InitialContact initialContact = command.initialContact();
        if (initialContact != null) {
            profileValidator.validateContact(
                    initialContact.name(), initialContact.title(), initialContact.email(),
                    initialContact.mobile(), initialContact.whatsapp(), initialContact.remark());
        }

        long ownerUserId = resolveTargetOwnerId(command.ownerUserId());
        Long deptId = validateAndResolveOwnerDept(ownerUserId);

        return writeTransactions.required(() -> {
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            Customer customer = Customer.createPrivate(
                    command.name(), command.website(), command.countryCode(),
                    level, stage, command.source(), command.tags(),
                    ownerUserId, deptId, now, command.contactNextTime(), command.remark());
            long customerId = customerRepository.create(customer, operator, now);
            if (initialContact != null) {
                Contact primary = Contact.create(
                        customerId, initialContact.name(), initialContact.title(),
                        initialContact.email(), initialContact.mobile(), initialContact.whatsapp(),
                        true, initialContact.remark());
                contactRepository.create(primary, operator, now);
            }
            return customerId;
        });
    }

    /**
     * 局部更新客户资料：要求客户处于私海，并校验当前用户对该客户具备写权限。
     */
    public boolean updateCustomer(CustomerUpdateCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        profileValidator.validateCustomer(
                command.name().orElseNull(),
                command.website().orElseNull(),
                command.countryCode().orElseNull(),
                command.source().orElseNull(),
                command.tags().orElseNull(),
                command.remark().orElseNull());
        if (command.level().supplied()) {
            CustomerLevel.fromCode(command.level().value());
        }
        if (command.stage().supplied()) {
            CustomerStage.fromCode(command.stage().value());
        }

        return writeTransactions.required(() -> {
            Customer customer = lockCustomerOrThrow(command.id());
            customer.assertInPrivatePool();
            dataPermissionApi.checkWritePermission(toPermissionContext(customer), PERM_CUSTOMER_UPDATE);
            customer.updateProfile(
                    command.name(), command.website(), command.countryCode(),
                    command.level(), command.stage(), command.source(),
                    command.tags(), command.contactNextTime(), command.remark());
            if (!customerRepository.update(customer, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }
            return true;
        });
    }

    /**
     * 逻辑删除客户：要求客户处于私海、具备写权限、未成交、未锁定、名下无未删除联系人且无关联业务单据。
     */
    public void deleteCustomer(long id) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Customer customer = lockCustomerOrThrow(id);
            customer.assertInPrivatePool();
            dataPermissionApi.checkWritePermission(toPermissionContext(customer), PERM_CUSTOMER_UPDATE);
            customer.assertDeletable();
            if (contactRepository.existsActiveByCustomerIdForUpdate(id)) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_HAS_CONTACTS);
            }
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_REFERENCED_BY_BIZ);
            }
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!customerRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }
            for (BizMemberDto member : dataPermissionApi.getMembers(BIZ_TYPE_CUSTOMER, id)) {
                dataPermissionApi.removeMember(BIZ_TYPE_CUSTOMER, id, member.userId());
            }
        });
    }

    /**
     * 查询客户详情（含主联系人及当前用户对该客户的权限级别）：
     * 私海客户校验行级读权限；公海客户校验具备客户查询或公海查询功能权限。
     */
    @Transactional(readOnly = true)
    public CustomerView getCustomerDetail(long id) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        CustomerView customer = customerQueries.getCustomer(id)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        Integer myPermissionLevel = checkReadPermissionAndResolveLevel(customer);
        ContactView primary = contactQueries.findPrimaryByCustomerId(id).orElse(null);
        return customer.withPrimaryContactAndPermission(primary, myPermissionLevel);
    }

    /**
     * 私海客户分页查询（自动经 CrmDataPermissionInterceptor 注入角色数据范围与协作成员过滤，并支持场景切换）。
     */
    @Transactional(readOnly = true)
    public CustomerPageView getCustomerPage(CustomerPageQuery query) {
        CustomerPageQuery effective = normalizeAndValidatePageQuery(query);
        Long currentUserId = currentUserAccessor.getCurrentUser().map(LoginUser::id).orElse(null);
        CustomerPageView page = customerQueries.getCustomerPage(effective, currentUserId);
        if (page.items().isEmpty()) {
            return page;
        }
        List<Long> customerIds = page.items().stream().map(CustomerView::id).toList();
        Map<Long, ContactView> primaries = contactQueries.findPrimariesByCustomerIds(customerIds);
        List<CustomerView> items = page.items().stream()
                .map(item -> item.withPrimaryContactAndPermission(primaries.get(item.id()), null))
                .toList();
        return new CustomerPageView(page.total(), items);
    }

    /**
     * 导出当前筛选范围内的私海客户与主联系人 CSV（单次上限 2,000 条，敏感联系方式调用 SensitiveFormatter 强制打码）。
     */
    @Transactional(readOnly = true)
    public String exportCustomersCsv(CustomerPageQuery query) {
        CustomerPageQuery effective = normalizeAndValidatePageQuery(query);
        Long currentUserId = currentUserAccessor.getCurrentUser().map(LoginUser::id).orElse(null);
        List<CustomerView> customers = customerQueries.listCustomersForExport(effective, currentUserId, EXPORT_MAX_ROWS);
        Map<Long, ContactView> primaries = customers.isEmpty()
                ? Map.of()
                : contactQueries.findPrimariesByCustomerIds(customers.stream().map(CustomerView::id).toList());

        StringBuilder csv = new StringBuilder(256 + customers.size() * 128);
        csv.append("客户ID,客户名称,网站,国家/地区,客户等级,客户阶段,客户来源,标签,负责人ID,是否成交,主联系人,主联系人邮箱,主联系人电话,主联系人WhatsApp\n");
        for (CustomerView customer : customers) {
            ContactView primary = primaries.get(customer.id());
            String contactName = primary == null ? null : primary.name();
            String maskedEmail = primary == null ? null
                    : sensitiveFormatter.format(SensitiveType.EMAIL, primary.email(), MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN);
            String maskedMobile = primary == null ? null
                    : sensitiveFormatter.format(SensitiveType.MOBILE, primary.mobile(), MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN);
            String maskedWhatsapp = primary == null ? null
                    : sensitiveFormatter.format(SensitiveType.WHATSAPP, primary.whatsapp(), MaskingMode.ALWAYS_MASKED, PERM_CONTACT_PLAIN);

            appendCsvCell(csv, Long.toString(customer.id()), false);
            appendCsvCell(csv, customer.name(), true);
            appendCsvCell(csv, customer.website(), true);
            appendCsvCell(csv, customer.countryCode(), true);
            appendCsvCell(csv, customer.level(), true);
            appendCsvCell(csv, customer.stage(), true);
            appendCsvCell(csv, customer.source(), true);
            appendCsvCell(csv, customer.tags(), true);
            appendCsvCell(csv, customer.ownerUserId() == null ? null : Long.toString(customer.ownerUserId()), true);
            appendCsvCell(csv, Boolean.toString(customer.dealStatus()), true);
            appendCsvCell(csv, contactName, true);
            appendCsvCell(csv, maskedEmail, true);
            appendCsvCell(csv, maskedMobile, true);
            appendCsvCell(csv, maskedWhatsapp, true);
            csv.append('\n');
        }
        return csv.toString();
    }

    /** 供跨模块 CustomerApi 按主键查询单个未删除客户。 */
    @Transactional(readOnly = true)
    public Optional<CustomerView> getCustomerRaw(long id) {
        return customerQueries.getCustomer(id);
    }

    /** 供跨模块 CustomerApi 批量按主键查询未删除客户。 */
    @Transactional(readOnly = true)
    public List<CustomerView> getCustomersRaw(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return List.copyOf(customerQueries.getCustomers(ids));
    }

    /** 供跨模块 CustomerApi 校验客户存在且未删除。 */
    @Transactional(readOnly = true)
    public void validateCustomerExists(long id) {
        if (customerQueries.getCustomer(id).isEmpty()) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
        }
    }

    /** 供跨模块 CustomerApi 标记客户已成交（若等级低于 B 则自动升为 B）。 */
    public void markCustomerDealt(long customerId) {
        writeTransactions.required(() -> {
            Customer customer = lockCustomerOrThrow(customerId);
            customer.markDealt();
            if (!customerRepository.updateSystemState(customer, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }
        });
    }

    /** 供跨模块 CustomerApi 回写客户最近跟进时间与下次联系时间。 */
    public void recordCustomerFollowUp(long customerId, Instant followUpTime, Instant nextContactTime) {
        if (followUpTime == null) {
            throw new InvalidParameterException("followUpTime 不能为空");
        }
        writeTransactions.required(() -> {
            Customer customer = lockCustomerOrThrow(customerId);
            customer.recordFollowUp(followUpTime, nextContactTime);
            if (!customerRepository.updateSystemState(customer, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }
        });
    }

    /** 供跨模块 CustomerApi 触发公海超期自动回收（阶段 3 公海配置表接入前返回 0）。 */
    public int recycleExpiredCustomers(int batchSize) {
        if (batchSize <= 0) {
            throw new InvalidParameterException("batchSize 必须大于 0");
        }
        return 0;
    }

    /** 校验当前用户对指定客户的读权限，并返回权限级别（0 负责人 / 10 读写成员 / 20 只读成员 / null）。 */
    Integer checkReadPermissionAndResolveLevel(CustomerView customer) {
        if (customer.ownerUserId() != null) {
            ResourcePermissionContext ctx = new ResourcePermissionContext(
                    BIZ_TYPE_CUSTOMER, customer.id(), customer.ownerUserId(), customer.deptId());
            dataPermissionApi.checkReadPermission(ctx, PERM_CUSTOMER_QUERY);
            return dataPermissionApi.getMyPermissionLevel(ctx);
        }
        if (!permissionChecker.hasPermission(PERM_CUSTOMER_QUERY)
                && !permissionChecker.hasPermission(PERM_POOL_QUERY)) {
            throw new AccessDeniedException("缺少公海或客户查看权限");
        }
        return null;
    }

    /** 加行锁读取私海客户并校验写权限，供客户与联系人写操作共用。 */
    Customer lockWritablePrivateCustomer(long customerId) {
        Customer customer = lockCustomerOrThrow(customerId);
        customer.assertInPrivatePool();
        dataPermissionApi.checkWritePermission(toPermissionContext(customer), PERM_CUSTOMER_UPDATE);
        return customer;
    }

    private Customer lockCustomerOrThrow(long id) {
        return customerRepository.lockById(id)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
    }

    private long resolveTargetOwnerId(Long requestedOwnerId) {
        if (requestedOwnerId != null) {
            return requestedOwnerId;
        }
        long currentId = operatorResolver.resolve();
        if (currentId <= 0) {
            throw new InvalidParameterException("未指定负责人且当前无登录用户上下文");
        }
        return currentId;
    }

    private Long validateAndResolveOwnerDept(long ownerUserId) {
        UserDto owner = userApi.getUser(ownerUserId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID));
        if (owner.status() != 0) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID);
        }
        Long deptId = owner.deptId();
        if (deptId != null) {
            DeptDto dept = deptApi.getDept(deptId)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID));
            if (dept.status() != 0) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID);
            }
        }
        return deptId;
    }

    private static CustomerPageQuery normalizeAndValidatePageQuery(CustomerPageQuery query) {
        CustomerPageQuery effective = query == null ? CustomerPageQuery.defaultQuery() : query;
        if (effective.level() != null && !effective.level().isBlank()) {
            CustomerLevel.fromCode(effective.level());
        }
        if (effective.stage() != null && !effective.stage().isBlank()) {
            CustomerStage.fromCode(effective.stage());
        }
        return effective;
    }

    private static ResourcePermissionContext toPermissionContext(Customer customer) {
        return new ResourcePermissionContext(
                BIZ_TYPE_CUSTOMER, customer.persistedId(), customer.ownerUserId(), customer.deptId());
    }

    private static void appendCsvCell(StringBuilder sb, String value, boolean prependComma) {
        if (prependComma) {
            sb.append(',');
        }
        if (value == null || value.isEmpty()) {
            return;
        }
        String safe = switch (value.charAt(0)) {
            case '=', '-', '@' -> "'" + value;
            case '+' -> isMaskedPhone(value) ? value : "'" + value;
            default -> value;
        };
        boolean needsQuotes = safe.indexOf(',') >= 0 || safe.indexOf('"') >= 0
                || safe.indexOf('\n') >= 0 || safe.indexOf('\r') >= 0;
        if (!needsQuotes) {
            sb.append(safe);
            return;
        }
        sb.append('"');
        for (int i = 0; i < safe.length(); i++) {
            char ch = safe.charAt(i);
            if (ch == '"') {
                sb.append("\"\"");
            } else {
                sb.append(ch);
            }
        }
        sb.append('"');
    }

    private static boolean isMaskedPhone(String text) {
        for (int i = 1; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (!(Character.isDigit(ch) || ch == '*' || ch == ' ' || ch == '-')) {
                return false;
            }
        }
        return true;
    }
}
