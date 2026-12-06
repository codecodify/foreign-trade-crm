package com.codecodify.crm.core.modules.lead.application;

import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerCreateFromLeadDto;
import com.codecodify.crm.core.modules.lead.lead.application.LeadApplicationService;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadTransformCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadTransformResultView;
import com.codecodify.crm.core.modules.lead.lead.application.port.LeadQueryPort;
import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadContactProfile;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadLifecycleState;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadStatus;
import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.support.audit.LeadAuditOperatorResolver;
import com.codecodify.crm.core.modules.lead.support.transaction.LeadWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.Constructor;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link LeadApplicationService} 一键转客户与跟进记录迁移单元测试。
 */
class LeadApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    private final LeadRepository leadRepository = mock(LeadRepository.class);
    private final LeadQueryPort leadQueries = mock(LeadQueryPort.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ActivityApi activityApi = mock(ActivityApi.class);
    private final UserApi userApi = mock(UserApi.class);
    private final DeptApi deptApi = mock(DeptApi.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private LeadApplicationService leadService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new LeadWriteTransactions(tm);
        LeadAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> authorizerClass = Class.forName(
                "com.codecodify.crm.core.modules.lead.lead.application.LeadAccessAuthorizer");
        Constructor<?> authorizerCtor = authorizerClass.getDeclaredConstructor(
                CurrentUserAccessor.class, UserApi.class, DeptApi.class, DataPermissionApi.class);
        authorizerCtor.setAccessible(true);
        Object accessAuthorizer = authorizerCtor.newInstance(
                currentUserAccessor, userApi, deptApi, dataPermissionApi);

        Class<?> importerClass = Class.forName(
                "com.codecodify.crm.core.modules.lead.lead.application.LeadCsvImporter");
        Constructor<?> importerCtor = importerClass.getDeclaredConstructor();
        importerCtor.setAccessible(true);
        Object csvImporter = importerCtor.newInstance();

        Constructor<LeadApplicationService> serviceCtor =
                (Constructor<LeadApplicationService>) LeadApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        leadService = serviceCtor.newInstance(
                leadRepository, leadQueries, List.of(), customerApi, activityApi, userApi,
                accessAuthorizer, csvImporter, operatorResolver, writeTransactions, clock);
    }

    @Test
    void transformLeadCreatesPrivateCustomerAndPrimaryContactAndMigratesFollowUps() {
        Lead storedLead = Lead.restore(
                3001L,
                "Nordic Solar ApS",
                new LeadContactProfile(
                        "Hans Muller", "VP Purchasing", "hans@nordicsolar.dk",
                        "+45 20112233", null, "https://nordicsolar.dk", "DK"),
                "EXHIBITION",
                "550W 光伏组件 2MW",
                new LeadLifecycleState(
                        LeadStatus.FOLLOWING, null, null, null,
                        NOW.minusSeconds(3600), NOW.plusSeconds(86400)),
                10L,
                100L,
                "高意向欧洲采购商");

        when(leadRepository.lockById(3001L)).thenReturn(Optional.of(storedLead));
        when(customerApi.createCustomerFromLead(any())).thenReturn(9005L);
        when(activityApi.migrateFollowUps("lead", 3001L, "customer", 9005L, 9005L)).thenReturn(2);
        when(leadRepository.update(any(), eq(10L), eq(NOW))).thenReturn(true);

        LeadTransformResultView result = leadService.transformLead(
                new LeadTransformCommand(3001L, null, "B", "INQUIRY", "光伏,欧洲"));

        assertThat(result.leadId()).isEqualTo(3001L);
        assertThat(result.customerId()).isEqualTo(9005L);
        assertThat(result.migratedFollowUpCount()).isEqualTo(2);

        ArgumentCaptor<CustomerCreateFromLeadDto> captor =
                ArgumentCaptor.forClass(CustomerCreateFromLeadDto.class);
        verify(customerApi).createCustomerFromLead(captor.capture());
        assertThat(captor.getValue().name()).isEqualTo("Nordic Solar ApS");
        assertThat(captor.getValue().level()).isEqualTo("B");
        assertThat(captor.getValue().initialContact()).isNotNull();
        assertThat(captor.getValue().initialContact().name()).isEqualTo("Hans Muller");
        assertThat(captor.getValue().initialContact().email()).isEqualTo("hans@nordicsolar.dk");

        assertThat(storedLead.status()).isEqualTo(LeadStatus.TRANSFORMED);
        assertThat(storedLead.customerId()).isEqualTo(9005L);
        assertThat(storedLead.transformTime()).isEqualTo(NOW);
    }
}
