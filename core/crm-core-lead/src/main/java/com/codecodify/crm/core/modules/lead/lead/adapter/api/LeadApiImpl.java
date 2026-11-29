package com.codecodify.crm.core.modules.lead.lead.adapter.api;

import com.codecodify.crm.core.modules.lead.api.LeadApi;
import com.codecodify.crm.core.modules.lead.api.dto.LeadCreateDto;
import com.codecodify.crm.core.modules.lead.api.dto.LeadDto;
import com.codecodify.crm.core.modules.lead.lead.application.LeadApplicationService;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCreateCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Optional;

/**
 * Lead 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class LeadApiImpl implements LeadApi {

    private final LeadApplicationService leadService;

    @Override
    public Optional<LeadDto> getLead(long id) {
        return leadService.getLeadRaw(id).map(LeadApiImpl::toDto);
    }

    @Override
    public long createLead(LeadCreateDto command) {
        Objects.requireNonNull(command, "LeadCreateDto 不能为空");
        return leadService.createLead(new LeadCreateCommand(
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
                command.ownerUserId(),
                command.contactNextTime(),
                command.remark()));
    }

    private static LeadDto toDto(LeadView view) {
        return new LeadDto(
                view.id(),
                view.name(),
                view.contactName(),
                view.contactTitle(),
                view.email(),
                view.mobile(),
                view.whatsapp(),
                view.website(),
                view.countryCode(),
                view.source(),
                view.productIntent(),
                view.status(),
                view.disqualifyReason(),
                view.customerId(),
                view.transformTime(),
                view.ownerUserId(),
                view.deptId(),
                view.contactLastTime(),
                view.contactNextTime(),
                view.remark(),
                view.createTime());
    }
}
