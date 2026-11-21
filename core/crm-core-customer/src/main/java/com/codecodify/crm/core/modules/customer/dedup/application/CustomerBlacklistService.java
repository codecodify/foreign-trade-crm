package com.codecodify.crm.core.modules.customer.dedup.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistCreateCommand;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistPageQuery;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistPageView;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistEntry;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistMatchType;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistStatus;
import com.codecodify.crm.core.modules.customer.dedup.domain.repository.CustomerBlacklistRepository;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerBlacklistPort;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 客户建档黑名单应用服务，负责黑名单条目的新增、启停、逻辑删除与分页查询。
 */
@Service
@RequiredArgsConstructor
public class CustomerBlacklistService {

    private final CustomerBlacklistRepository repository;
    private final CustomerBlacklistPort queryPort;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerWriteTransactions writeTransactions;
    private final Clock clock;

    /**
     * 新增建档黑名单条目：
     * 按匹配类型规范化输入值（拒绝公共邮箱域名作为域名黑名单），并校验唯一性。
     */
    public long createBlacklist(BlacklistCreateCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        BlacklistMatchType matchType = BlacklistMatchType.fromCode(command.matchType());
        BlacklistStatus status = BlacklistStatus.fromCodeOrDefault(command.status());
        BlacklistEntry entry = BlacklistEntry.create(matchType, command.matchValue(), command.reason(), status);

        return writeTransactions.required(() -> {
            if (repository.existsActiveByTypeAndValue(entry.matchType(), entry.normalizedValue())) {
                throw new BusinessException(CustomerErrorCodes.BLACKLIST_ALREADY_EXISTS);
            }
            try {
                return repository.create(entry, operatorResolver.resolve(), clock.instant());
            } catch (DuplicateKeyException _) {
                throw new BusinessException(CustomerErrorCodes.BLACKLIST_ALREADY_EXISTS);
            }
        });
    }

    /** 启用或停用黑名单条目。 */
    public boolean updateBlacklistStatus(long id, int statusCode) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        BlacklistStatus newStatus = BlacklistStatus.fromCode(statusCode);
        return writeTransactions.required(() -> {
            BlacklistEntry entry = repository.lockById(id)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.BLACKLIST_NOT_FOUND));
            entry.changeStatus(newStatus);
            if (!repository.update(entry, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(CustomerErrorCodes.BLACKLIST_NOT_FOUND);
            }
            return true;
        });
    }

    /** 逻辑删除黑名单条目。 */
    public void deleteBlacklist(long id) {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            repository.lockById(id)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.BLACKLIST_NOT_FOUND));
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!repository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(CustomerErrorCodes.BLACKLIST_NOT_FOUND);
            }
        });
    }

    /** 分页查询黑名单列表。 */
    @Transactional(readOnly = true)
    public BlacklistPageView getBlacklistPage(BlacklistPageQuery query) {
        BlacklistPageQuery effective = query == null ? BlacklistPageQuery.defaultQuery() : query;
        if (effective.matchType() != null) {
            BlacklistMatchType.fromCode(effective.matchType());
        }
        if (effective.status() != null) {
            BlacklistStatus.fromCode(effective.status());
        }
        return queryPort.getBlacklistPage(effective);
    }
}
