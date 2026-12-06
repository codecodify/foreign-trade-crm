package com.codecodify.crm.core.modules.lead.lead.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerCreateFromLeadDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupCheckQuery;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.lead.LeadErrorCodes;
import com.codecodify.crm.core.modules.lead.api.LeadReferenceDeleteGuard;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCreateCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportCommitCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportError;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportPreviewView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportResultView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportRowData;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadDuplicateMatchView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadPageQuery;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadPageView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadTransformCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadTransformResultView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadUpdateCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadView;
import com.codecodify.crm.core.modules.lead.lead.application.port.LeadQueryPort;
import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadContactProfile;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadStatus;
import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.support.audit.LeadAuditOperatorResolver;
import com.codecodify.crm.core.modules.lead.support.transaction.LeadWriteTransactions;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 外贸线索管理与转化应用服务：
 * 负责线索建档、局部更新、删除、查重预览、一键转化为私海客户及主联系人（含迁移跟进记录）、
 * 标记无效、主管恢复与负责人转移。
 */
@Service
@RequiredArgsConstructor
public class LeadApplicationService {

    private static final String PERM_LEAD_QUERY = "lead:lead:query";
    private static final String PERM_LEAD_UPDATE = "lead:lead:update";
    private static final String PERM_LEAD_DELETE = "lead:lead:delete";
    private static final String PERM_LEAD_TRANSFORM = "lead:lead:transform";
    private static final String PERM_LEAD_DISQUALIFY = "lead:lead:disqualify";
    private static final String PERM_LEAD_REOPEN = "lead:lead:reopen";
    private static final String PERM_LEAD_TRANSFER = "lead:lead:transfer";

    private final LeadRepository leadRepository;
    private final LeadQueryPort leadQueries;
    private final List<LeadReferenceDeleteGuard> deleteGuards;
    private final CustomerApi customerApi;
    private final ActivityApi activityApi;
    private final UserApi userApi;
    private final LeadAccessAuthorizer accessAuthorizer;
    private final LeadCsvImporter csvImporter;
    private final LeadAuditOperatorResolver operatorResolver;
    private final LeadWriteTransactions writeTransactions;
    private final Clock clock;

    /** 新建外贸线索（初始状态为未跟进）。 */
    public long createLead(LeadCreateCommand command) {
        Objects.requireNonNull(command, "LeadCreateCommand 不能为空");
        LeadContactProfile contactProfile = new LeadContactProfile(
                command.contactName(),
                command.contactTitle(),
                command.email(),
                command.mobile(),
                command.whatsapp(),
                command.website(),
                command.countryCode());
        var owner = accessAuthorizer.resolveAndValidateOwner(command.ownerUserId());
        Lead lead = Lead.create(
                command.name(),
                contactProfile,
                command.source(),
                command.productIntent(),
                owner.ownerUserId(),
                owner.deptId(),
                command.contactNextTime(),
                command.remark());
        return writeTransactions.required(() ->
                leadRepository.create(lead, operatorResolver.resolve(), clock.instant()));
    }

    /** 局部更新未转化且非无效线索的基础资料。 */
    public boolean updateLead(LeadUpdateCommand command) {
        Objects.requireNonNull(command, "LeadUpdateCommand 不能为空");
        return writeTransactions.required(() -> {
            Lead lead = leadRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
            accessAuthorizer.checkWritable(lead, PERM_LEAD_UPDATE);
            lead.updateProfile(
                    command.name(),
                    command.contactName(),
                    command.contactTitle(),
                    command.email(),
                    command.mobile(),
                    command.whatsapp(),
                    command.website(),
                    command.countryCode(),
                    command.source(),
                    command.productIntent(),
                    command.contactNextTime(),
                    command.remark());
            if (!lead.changes().isEmpty()) {
                if (!leadRepository.update(lead, operatorResolver.resolve(), clock.instant())) {
                    throw new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND);
                }
            }
            return true;
        });
    }

    /** 逻辑删除未转化的线索（已转化的线索禁止删除以保留客户来源溯源）。 */
    public void deleteLead(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Lead lead = leadRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
            accessAuthorizer.checkWritable(lead, PERM_LEAD_DELETE);
            lead.status().assertDeletable();
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))
                    || activityApi.hasActiveBizReferenceForUpdate(LeadAccessAuthorizer.BIZ_TYPE_LEAD, id)) {
                throw new BusinessException(LeadErrorCodes.LEAD_REFERENCED_BY_BIZ);
            }
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!leadRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND);
            }
        });
    }

    /** 查询单条线索详情（含行级读权限校验与负责人姓名填充）。 */
    @Transactional(readOnly = true)
    public LeadView getLead(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        LeadView lead = leadQueries.getLead(id)
                .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
        accessAuthorizer.checkReadable(lead, PERM_LEAD_QUERY);
        return enrichOwnerNames(List.of(lead)).getFirst();
    }

    /** 分页查询线索列表。 */
    @Transactional(readOnly = true)
    public LeadPageView getLeadPage(LeadPageQuery query) {
        LeadPageQuery effective = query == null ? LeadPageQuery.defaultQuery() : query;
        if (effective.status() != null) {
            LeadStatus.fromCode(effective.status());
        }
        LeadPageView page = leadQueries.getLeadPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new LeadPageView(page.total(), enrichOwnerNames(page.items()));
    }

    /** 基于指定线索的资料调用客户查重接口，返回精确或模糊命中的疑似撞单客户摘要。 */
    @Transactional(readOnly = true)
    public List<LeadDuplicateMatchView> checkDuplicatesForLead(long leadId) {
        if (leadId <= 0L) {
            throw new InvalidParameterException("leadId 必须大于 0");
        }
        LeadView lead = leadQueries.getLead(leadId)
                .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
        accessAuthorizer.checkReadable(lead, PERM_LEAD_QUERY);
        List<CustomerDupMatchDto> matches = customerApi.checkDuplicates(new CustomerDupCheckQuery(
                lead.name(),
                lead.website(),
                lead.email(),
                lead.mobile(),
                lead.whatsapp(),
                null));
        return matches.stream()
                .map(m -> new LeadDuplicateMatchView(
                        m.customerId(),
                        m.customerName(),
                        m.ownershipState(),
                        m.ownerUserId(),
                        m.ownerNickname(),
                        m.deptName(),
                        m.matchedDimension(),
                        m.maskedMatchedValue(),
                        m.exact()))
                .toList();
    }

    /**
     * 一键将线索转化为私海客户与主联系人，并同事务将线索期间的跟进记录迁移到新客户名下。
     */
    public LeadTransformResultView transformLead(LeadTransformCommand command) {
        Objects.requireNonNull(command, "LeadTransformCommand 不能为空");
        return writeTransactions.required(() -> {
            Lead lead = leadRepository.lockById(command.leadId())
                    .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
            accessAuthorizer.checkWritable(lead, PERM_LEAD_TRANSFORM);
            lead.status().assertTransformable();

            String targetCustomerName = (command.customerName() != null && !command.customerName().isBlank())
                    ? command.customerName().trim()
                    : lead.name();

            CustomerCreateFromLeadDto.InitialContactDto initialContact = null;
            if (lead.contactProfile().hasAnyContactInfo()) {
                String primaryContactName = lead.contactName() != null
                        ? lead.contactName()
                        : targetCustomerName;
                initialContact = new CustomerCreateFromLeadDto.InitialContactDto(
                        primaryContactName,
                        lead.contactTitle(),
                        lead.email(),
                        lead.mobile(),
                        lead.whatsapp(),
                        lead.productIntent());
            }

            long customerId = customerApi.createCustomerFromLead(new CustomerCreateFromLeadDto(
                    targetCustomerName,
                    lead.website(),
                    lead.countryCode(),
                    command.level(),
                    command.stage(),
                    lead.source(),
                    command.tags(),
                    lead.ownerUserId(),
                    lead.contactNextTime(),
                    lead.remark(),
                    initialContact));

            int migratedCount = activityApi.migrateFollowUps(
                    LeadAccessAuthorizer.BIZ_TYPE_LEAD,
                    lead.persistedId(),
                    "customer",
                    customerId,
                    customerId);

            Instant now = clock.instant();
            lead.markTransformed(customerId, now);
            if (!leadRepository.update(lead, operatorResolver.resolve(), now)) {
                throw new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND);
            }
            return new LeadTransformResultView(lead.persistedId(), customerId, migratedCount);
        });
    }

    /** 标记线索为无效（必填无效原因）。 */
    public void disqualifyLead(long id, String disqualifyReason) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Lead lead = leadRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
            accessAuthorizer.checkWritable(lead, PERM_LEAD_DISQUALIFY);
            lead.markDisqualified(disqualifyReason);
            if (!leadRepository.update(lead, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND);
            }
        });
    }

    /** 主管将无效线索重新恢复为未跟进或跟进中状态。 */
    public void reopenLead(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            Lead lead = leadRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
            accessAuthorizer.checkWritable(lead, PERM_LEAD_REOPEN);
            lead.reopen();
            if (!leadRepository.update(lead, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND);
            }
        });
    }

    /** 转移未转化线索的负责人。 */
    public void transferLead(long id, long targetOwnerUserId) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        if (targetOwnerUserId <= 0L) {
            throw new InvalidParameterException("targetOwnerUserId 必须大于 0");
        }
        var targetOwner = accessAuthorizer.validateActiveOwner(targetOwnerUserId);
        writeTransactions.required(() -> {
            Lead lead = leadRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
            accessAuthorizer.checkWritable(lead, PERM_LEAD_TRANSFER);
            lead.transferOwnership(targetOwner.ownerUserId(), targetOwner.deptId());
            if (!lead.changes().isEmpty()) {
                if (!leadRepository.update(lead, operatorResolver.resolve(), clock.instant())) {
                    throw new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND);
                }
            }
        });
    }

    /** 下载线索批量导入 CSV 模板字节流（UTF-8 BOM）。 */
    public byte[] downloadCsvImportTemplate() {
        return csvImporter.templateBytes();
    }

    /** 解析并逐行预校验上传的线索 CSV 文件（自动提示疑似已有客户，但不阻断导入）。 */
    @Transactional(readOnly = true)
    public LeadCsvImportPreviewView previewCsvImport(byte[] rawBytes) {
        return csvImporter.preview(rawBytes, customerApi);
    }

    /** 逐行提交确认导入的线索记录（每行独立写事务，单行失败不影响其余已成功行）。 */
    public LeadCsvImportResultView commitCsvImport(LeadCsvImportCommitCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        int importedCount = 0;
        List<LeadCsvImportError> failures = new ArrayList<>();
        for (LeadCsvImportRowData row : command.rows()) {
            if (row == null) {
                failures.add(new LeadCsvImportError(0, "行数据", "导入行不能为空"));
                continue;
            }
            try {
                this.createLead(csvImporter.toCreateCommand(row));
                importedCount++;
            } catch (BusinessException | InvalidParameterException ex) {
                failures.add(new LeadCsvImportError(row.rowNo(), "导入失败", ex.getMessage()));
            }
        }
        return new LeadCsvImportResultView(
                command.rows().size(),
                importedCount,
                failures.size(),
                failures);
    }

    /** 供跨模块 LeadApi 按主键查询未删除线索。 */
    @Transactional(readOnly = true)
    public Optional<LeadView> getLeadRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return leadQueries.getLead(id);
    }

    private List<LeadView> enrichOwnerNames(List<LeadView> views) {
        Set<Long> ownerIds = views.stream()
                .map(LeadView::ownerUserId)
                .collect(Collectors.toSet());
        Map<Long, String> userNames = ownerIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(ownerIds).stream()
                .collect(Collectors.toMap(UserDto::id, UserDto::nickname));
        return views.stream()
                .map(v -> v.withOwnerUserName(userNames.get(v.ownerUserId())))
                .toList();
    }
}
