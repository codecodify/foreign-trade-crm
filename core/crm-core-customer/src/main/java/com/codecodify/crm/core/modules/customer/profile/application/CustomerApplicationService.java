package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCreateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportCommitCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportError;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportPreviewView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportResultView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportRowData;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerUpdateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerStatisticsView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerDedupGuard;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerPoolLifecyclePort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 客户管理应用服务，负责客户建档、局部更新、删除校验、详情查询、场景分页与脱敏导出。
 * 访问权限校验与 CSV 格式化分别委派给同包内聚组件 {@link CustomerAccessAuthorizer} 与 {@link CustomerCsvExporter}。
 */
@Service
@RequiredArgsConstructor
public class CustomerApplicationService {

    static final int EXPORT_MAX_ROWS = 2_000;

    /** 供看板使用的排行最大条数。 */
    static final int MAX_RANKING_LIMIT = 100;

    private final CustomerRepository customerRepository;
    private final CustomerQueryPort customerQueries;
    private final ContactRepository contactRepository;
    private final ContactQueryPort contactQueries;
    private final List<CustomerReferenceDeleteGuard> deleteGuards;
    private final Optional<CustomerDedupGuard> dedupGuard;
    private final Optional<CustomerPoolLifecyclePort> poolLifecyclePort;
    private final CurrentUserAccessor currentUserAccessor;
    private final DataPermissionApi dataPermissionApi;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerProfileValidator profileValidator;
    private final CustomerAccessAuthorizer accessAuthorizer;
    private final CustomerCsvExporter csvExporter;
    private final CustomerCsvImporter csvImporter;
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

        var assignment = accessAuthorizer.resolveAndValidateOwner(command.ownerUserId());

        return writeTransactions.required(() -> {
            dedupGuard.ifPresent(guard -> guard.validateBeforeCustomerCreate(
                    command.name(),
                    command.website(),
                    initialContact == null ? null : initialContact.email(),
                    initialContact == null ? null : initialContact.mobile(),
                    initialContact == null ? null : initialContact.whatsapp()));
            poolLifecyclePort.ifPresent(port -> port.validateOwnerQuotaBeforeCreate(assignment.ownerUserId()));
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            Customer customer = Customer.createPrivate(
                    command.name(), command.website(), command.countryCode(),
                    level, stage, command.source(), command.tags(),
                    assignment.ownerUserId(), assignment.deptId(),
                    now, command.contactNextTime(), command.remark());
            long customerId = customerRepository.create(customer, operator, now);
            if (initialContact != null) {
                Contact primary = Contact.create(
                        customerId, initialContact.name(), initialContact.title(),
                        initialContact.email(), initialContact.mobile(), initialContact.whatsapp(),
                        true, initialContact.remark());
                contactRepository.create(primary, operator, now);
            }
            poolLifecyclePort.ifPresent(port ->
                    port.recordCustomerCreated(customerId, assignment.ownerUserId(), operator, now));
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
            Customer customer = accessAuthorizer.lockWritablePrivateCustomer(command.id());
            if (command.name().supplied() || command.website().supplied()) {
                dedupGuard.ifPresent(guard -> guard.validateBeforeCustomerUpdate(
                        command.id(),
                        command.name().orElseNull(),
                        command.website().orElseNull()));
            }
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
            Customer customer = accessAuthorizer.lockDeletableByOwnerOrSupervisor(id);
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
            for (BizMemberDto member : dataPermissionApi.getMembers(CustomerAccessAuthorizer.BIZ_TYPE_CUSTOMER, id)) {
                dataPermissionApi.removeMember(CustomerAccessAuthorizer.BIZ_TYPE_CUSTOMER, id, member.userId());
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
        Integer myPermissionLevel = accessAuthorizer.checkReadPermissionAndResolveLevel(customer);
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
        return csvExporter.export(customers, primaries);
    }

    /** 下载客户批量导入 CSV 模板字节流（UTF-8 BOM）。 */
    public byte[] downloadCsvImportTemplate() {
        return csvImporter.templateBytes();
    }

    /** 解析并逐行预校验上传的客户 CSV 文件（包含格式校验、全公司查重与当前用户私海名额提示）。 */
    @Transactional(readOnly = true)
    public CustomerCsvImportPreviewView previewCsvImport(byte[] rawBytes) {
        long currentUserId = currentUserAccessor.getCurrentUser()
                .map(LoginUser::id)
                .orElseGet(operatorResolver::resolve);
        return csvImporter.preview(rawBytes, currentUserId, profileValidator, dedupGuard, poolLifecyclePort);
    }

    /** 逐行提交确认导入的客户记录（每行独立写事务，单行失败不影响其余已成功行）。 */
    public CustomerCsvImportResultView commitCsvImport(CustomerCsvImportCommitCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        int importedCount = 0;
        List<CustomerCsvImportError> failures = new ArrayList<>();
        for (CustomerCsvImportRowData row : command.rows()) {
            if (row == null) {
                failures.add(new CustomerCsvImportError(0, "行数据", "导入行不能为空"));
                continue;
            }
            try {
                this.createCustomer(csvImporter.toCreateCommand(row));
                importedCount++;
            } catch (BusinessException | InvalidParameterException ex) {
                failures.add(new CustomerCsvImportError(row.rowNo(), "导入失败", ex.getMessage()));
            }
        }
        return new CustomerCsvImportResultView(
                command.rows().size(),
                importedCount,
                failures.size(),
                failures);
    }

    /** 供跨模块 CustomerApi 按主键查询单个未删除客户。 */
    @Transactional(readOnly = true)
    public Optional<CustomerView> getCustomerRaw(long id) {
        return customerQueries.getCustomer(id);
    }

    /**
     * 供跨模块 CustomerApi 在下游模块的写事务内对客户行加排他锁（先锁客户行、再写子记录）。
     * 要求调用方已开启写事务，否则加锁没有意义，直接拒绝。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<CustomerView> lockCustomerRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return customerQueries.lockCustomer(id);
    }

    /** 供跨模块 CustomerApi 汇总期内新增客户、期末等级分布与新增客户排行（供看板统计，受当前用户数据范围约束）。 */
    @Transactional(readOnly = true)
    public CustomerStatisticsView getStatisticsRaw(Instant startTime, Instant endTime, int rankingLimit) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("统计时间区间无效：startTime 必须早于 endTime");
        }
        if (rankingLimit <= 0 || rankingLimit > MAX_RANKING_LIMIT) {
            throw new InvalidParameterException("排行条数必须在 1 到 " + MAX_RANKING_LIMIT + " 之间");
        }
        return customerQueries.getStatistics(startTime, endTime, rankingLimit);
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
            Customer customer = accessAuthorizer.lockCustomerOrThrow(customerId);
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
            Customer customer = accessAuthorizer.lockCustomerOrThrow(customerId);
            customer.recordFollowUp(followUpTime, nextContactTime);
            if (!customerRepository.updateSystemState(customer, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }
        });
    }

    /** 供跨模块 CustomerApi 触发公海超期自动回收。 */
    public int recycleExpiredCustomers(int batchSize) {
        if (batchSize <= 0) {
            throw new InvalidParameterException("batchSize 必须大于 0");
        }
        return poolLifecyclePort.map(port -> port.recycleExpiredCustomers(batchSize)).orElse(0);
    }

    /** 供跨模块提醒中心查询指定负责人名下的未删除私海客户。 */
    @Transactional(readOnly = true)
    public List<CustomerView> listOwnedCustomersForReminder(long ownerUserId) {
        if (ownerUserId <= 0L) {
            return List.of();
        }
        return customerQueries.listActivePrivateByOwner(ownerUserId);
    }

    /** 供跨模块提醒中心查询当前登录用户可见范围内即将进公海的预警客户。 */
    @Transactional(readOnly = true)
    public List<CustomerView> listExpiringPoolCustomersForReminder() {
        return poolLifecyclePort.map(CustomerPoolLifecyclePort::listExpiringCustomers).orElse(List.of());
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
}
