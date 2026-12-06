package com.codecodify.crm.core.server;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codecodify.crm.core.composition.CrmCoreConfiguration;
import com.codecodify.crm.core.composition.support.persistence.CrmDataPermissionInterceptor;
import com.codecodify.crm.core.composition.unselected.UnselectedCompositionConfiguration;
import com.codecodify.crm.core.modules.activity.ActivityModuleConfiguration;
import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpQueryPort;
import com.codecodify.crm.core.modules.activity.followup.domain.repository.FollowUpRepository;
import com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence.FollowUpMapper;
import com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence.FollowUpPersistenceAdapter;
import com.codecodify.crm.core.modules.activity.task.application.port.ActivityTaskQueryPort;
import com.codecodify.crm.core.modules.activity.task.domain.repository.ActivityTaskRepository;
import com.codecodify.crm.core.modules.activity.task.infrastructure.persistence.ActivityTaskMapper;
import com.codecodify.crm.core.modules.activity.task.infrastructure.persistence.ActivityTaskPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.CustomerModuleConfiguration;
import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.infra.InfraModuleConfiguration;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.infra.api.file.FileStorageApi;
import com.codecodify.crm.core.modules.infra.file.application.port.BizAttachmentQueryPort;
import com.codecodify.crm.core.modules.infra.file.application.port.FileBinaryStoragePort;
import com.codecodify.crm.core.modules.infra.file.domain.repository.BizAttachmentRepository;
import com.codecodify.crm.core.modules.infra.file.domain.repository.FileObjectRepository;
import com.codecodify.crm.core.modules.infra.file.infrastructure.persistence.BizAttachmentMapper;
import com.codecodify.crm.core.modules.infra.file.infrastructure.persistence.FileObjectMapper;
import com.codecodify.crm.core.modules.infra.file.infrastructure.persistence.FilePersistenceAdapter;
import com.codecodify.crm.core.modules.inquiry.InquiryModuleConfiguration;
import com.codecodify.crm.core.modules.inquiry.api.InquiryApi;
import com.codecodify.crm.core.modules.inquiry.api.InquiryClassifier;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.repository.InquiryRepository;
import com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence.InquiryMapper;
import com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence.InquiryPersistenceAdapter;
import com.codecodify.crm.core.modules.inquiry.webhook.application.port.InquiryWebhookChannelQueryPort;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.repository.InquiryWebhookChannelRepository;
import com.codecodify.crm.core.modules.inquiry.webhook.infrastructure.persistence.InquiryWebhookChannelMapper;
import com.codecodify.crm.core.modules.inquiry.webhook.infrastructure.persistence.InquiryWebhookChannelPersistenceAdapter;
import com.codecodify.crm.core.modules.lead.LeadModuleConfiguration;
import com.codecodify.crm.core.modules.lead.api.LeadReferenceDeleteGuard;
import com.codecodify.crm.core.modules.mail.MailModuleConfiguration;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailHtmlSanitizerPort;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailQueryPort;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailSecretCipherPort;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailTransportPort;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailAccountRepository;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailMessageRepository;
import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence.MailAccountMapper;
import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence.MailMessageMapper;
import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence.MailPersistenceAdapter;
import com.codecodify.crm.core.modules.opportunity.OpportunityModuleConfiguration;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityReferenceDeleteGuard;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository.OpportunityRepository;
import com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence.OpportunityItemMapper;
import com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence.OpportunityMapper;
import com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence.OpportunityPersistenceAdapter;
import com.codecodify.crm.core.modules.quotation.QuotationModuleConfiguration;
import com.codecodify.crm.core.modules.quotation.api.PricingCalculator;
import com.codecodify.crm.core.modules.quotation.api.QuotationApi;
import com.codecodify.crm.core.modules.quotation.api.QuotationReferenceDeleteGuard;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import com.codecodify.crm.core.modules.quotation.quote.domain.repository.QuotationRepository;
import com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence.QuotationItemMapper;
import com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence.QuotationMapper;
import com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence.QuotationPersistenceAdapter;
import com.codecodify.crm.core.modules.order.OrderModuleConfiguration;
import com.codecodify.crm.core.modules.order.api.OrderApi;
import com.codecodify.crm.core.modules.order.api.OrderReferenceDeleteGuard;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.order.contract.domain.repository.OrderRepository;
import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderItemMapper;
import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderMapper;
import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderPersistenceAdapter;
import com.codecodify.crm.core.modules.receipt.ReceiptModuleConfiguration;
import com.codecodify.crm.core.modules.receipt.api.ReceiptApi;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptPlanRepository;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptRepository;
import com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence.ReceiptMapper;
import com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence.ReceiptPersistenceAdapter;
import com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence.ReceiptPlanMapper;
import com.codecodify.crm.core.modules.statistics.StatisticsModuleConfiguration;
import com.codecodify.crm.core.modules.lead.api.LeadApi;
import com.codecodify.crm.core.modules.lead.lead.application.port.LeadQueryPort;
import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence.LeadMapper;
import com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence.LeadPersistenceAdapter;
import com.codecodify.crm.core.modules.product.ProductModuleConfiguration;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.ProductReferenceDeleteGuard;
import com.codecodify.crm.core.modules.product.catalog.application.port.ProductQueryPort;
import com.codecodify.crm.core.modules.product.catalog.domain.repository.ProductRepository;
import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductMapper;
import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductPersistenceAdapter;
import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductPriceTierMapper;
import com.codecodify.crm.core.modules.product.category.application.port.CategoryProductReferencePort;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import com.codecodify.crm.core.modules.product.category.domain.repository.ProductCategoryRepository;
import com.codecodify.crm.core.modules.product.category.infrastructure.persistence.ProductCategoryMapper;
import com.codecodify.crm.core.modules.product.category.infrastructure.persistence.ProductCategoryPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerBlacklistPort;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerDedupQueryPort;
import com.codecodify.crm.core.modules.customer.dedup.domain.repository.CustomerBlacklistRepository;
import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistMapper;
import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerClaimLogPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerPoolConfigPort;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerClaimLogMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerOwnerRecordMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerPoolConfigMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerPoolPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.ContactMapper;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.ContactPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.CustomerMapper;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.CustomerPersistenceAdapter;
import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.company.CompanyProfileApi;
import com.codecodify.crm.core.modules.system.api.currency.CurrencyApi;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.role.RoleApi;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.LoginLogMapper;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.TokenPersistenceAdapter;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.UserTokenMapper;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration;
import com.codecodify.crm.core.modules.system.datapermission.application.port.BizMemberPort;
import com.codecodify.crm.core.modules.system.datapermission.infrastructure.persistence.BizMemberMapper;
import com.codecodify.crm.core.modules.system.datapermission.infrastructure.persistence.BizMemberPersistenceAdapter;
import com.codecodify.crm.core.modules.system.company.domain.repository.CompanyProfileRepository;
import com.codecodify.crm.core.modules.system.company.infrastructure.persistence.CompanyBankAccountMapper;
import com.codecodify.crm.core.modules.system.company.infrastructure.persistence.CompanyProfileMapper;
import com.codecodify.crm.core.modules.system.company.infrastructure.persistence.CompanyProfilePersistenceAdapter;
import com.codecodify.crm.core.modules.system.currency.domain.repository.CurrencyConfigRepository;
import com.codecodify.crm.core.modules.system.currency.infrastructure.persistence.CurrencyConfigMapper;
import com.codecodify.crm.core.modules.system.currency.infrastructure.persistence.CurrencyPersistenceAdapter;
import com.codecodify.crm.core.modules.system.currency.infrastructure.persistence.CurrencyRateMapper;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptQueryPort;
import com.codecodify.crm.core.modules.system.dept.domain.repository.DeptRepository;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptPersistenceAdapter;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.UnannotatedMapperProbe;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.MenuMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleDeptMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleMenuMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RolePersistenceAdapter;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.UserRoleMapper;
import com.codecodify.crm.core.modules.system.scanning.OutsidePersistenceMapperProbe;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import com.codecodify.crm.core.modules.system.user.domain.repository.UserRepository;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserMapper;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserPersistenceAdapter;
import com.codecodify.crm.core.modules.unselected.UnselectedModuleConfiguration;
import com.codecodify.crm.probe.RuntimeApplicationProbe;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import javax.sql.DataSource;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = CoreApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.datasource.url=jdbc:mysql://127.0.0.1:1/assembly_check?connectTimeout=250&socketTimeout=250",
                "spring.datasource.username=assembly-check",
                "spring.datasource.password=assembly-check",
                "spring.flyway.enabled=false"})
class ModuleAssemblyTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void applicationExplicitlyAssemblesCoreWithoutScanningUnselectedPackages() {
        assertThat(context.getBeansOfType(CrmCoreConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(SystemModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(InfraModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(CustomerModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(ActivityModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(ProductModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(LeadModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(InquiryModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(OpportunityModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(QuotationModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(OrderModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(ReceiptModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(StatisticsModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(MailModuleConfiguration.class)).hasSize(1);
        assertThat(context.getBeansOfType(DataSource.class)).hasSize(1);
        assertThat(context.containsBean("unselectedMarker")).isFalse();
        assertThat(context.getBeansOfType(MybatisPlusInterceptor.class)).hasSize(1);
        assertThat(context.getBean(MybatisPlusInterceptor.class).getInterceptors())
                .satisfiesExactly(
                        first -> assertThat(first)
                                .isInstanceOf(CrmDataPermissionInterceptor.class)
                                .isInstanceOf(DataPermissionInterceptor.class),
                        second -> assertThat(second).isInstanceOf(PaginationInnerInterceptor.class));
    }

    @Test
    void topLevelTestConfigurationsAreExcludedUnlessExplicitlyImported() {
        assertThat(context.containsBean("systemTestOnlyMarker")).isFalse();
        assertThat(context.containsBean("serverTestOnlyMarker")).isFalse();
    }

    @Test
    void componentScanningDoesNotSelectUnimportedModuleOrCompositionConfigurations() {
        assertThat(context.getBeansOfType(UnselectedModuleConfiguration.class)).isEmpty();
        assertThat(context.getBeansOfType(UnselectedCompositionConfiguration.class)).isEmpty();
        assertThat(context.containsBean("unselectedModuleMarker")).isFalse();
        assertThat(context.containsBean("unselectedCompositionMarker")).isFalse();
    }

    @Test
    void assemblyDeclarationsKeepComponentScopesAndImportsExplicit() {
        RuntimeApplicationProbe.verifyAssemblyDeclarations();
    }

    @Test
    void mapperScanIsLimitedToRegisteredPersistencePackagesAndRequiresMapperAnnotation() {
        var scan = SystemModuleConfiguration.class.getAnnotation(MapperScan.class);
        assertThat(scan).isNotNull();
        assertThat(scan.basePackageClasses()).containsExactlyInAnyOrder(DeptMapper.class, UserMapper.class,
                UserTokenMapper.class, LoginLogMapper.class, RoleMapper.class, MenuMapper.class,
                UserRoleMapper.class, RoleMenuMapper.class, RoleDeptMapper.class, BizMemberMapper.class,
                CurrencyConfigMapper.class, CurrencyRateMapper.class,
                CompanyProfileMapper.class, CompanyBankAccountMapper.class);
        assertThat(scan.basePackages()).isEmpty();
        assertThat(scan.value()).isEmpty();
        assertThat(scan.annotationClass()).isEqualTo(Mapper.class);
        assertThat(scan.markerInterface()).isEqualTo(Class.class);
    }

    @Test
    void userPersistenceBeansAreUniqueAndPortsAreNotMappers() {
        var adapter = context.getBean(UserPersistenceAdapter.class);
        assertThat(context.getBeansOfType(UserRepository.class)).containsOnlyKeys("userPersistenceAdapter");
        assertThat(context.getBeansOfType(UserQueryPort.class)).containsOnlyKeys("userPersistenceAdapter");
        assertThat(context.getBean(UserRepository.class)).isSameAs(adapter);
        assertThat(context.getBean(UserQueryPort.class)).isSameAs(adapter);
        assertThat(context.getBeansOfType(UserMapper.class)).containsOnlyKeys("userMapper");
        assertThat(context.getBean("&userMapper")).isInstanceOf(MapperFactoryBean.class);
        assertThat(context.containsBean("userRepository")).isFalse();
        assertThat(context.containsBean("userQueryPort")).isFalse();
    }

    @Test
    void departmentPersistenceBeansAreUniqueAndPortsAreNotMappers() {
        var adapter = context.getBean(DeptPersistenceAdapter.class);
        assertThat(context.getBeansOfType(DeptRepository.class)).containsOnlyKeys("deptPersistenceAdapter");
        assertThat(context.getBeansOfType(DeptQueryPort.class)).containsOnlyKeys("deptPersistenceAdapter");
        assertThat(context.getBeansOfType(UserDeptPort.class)).containsOnlyKeys("deptPersistenceAdapter");
        assertThat(context.getBean(DeptRepository.class)).isSameAs(adapter);
        assertThat(context.getBean(DeptQueryPort.class)).isSameAs(adapter);
        assertThat(context.getBean(UserDeptPort.class)).isSameAs(adapter);
        assertThat(context.getBeansOfType(DeptMapper.class)).containsOnlyKeys("deptMapper");
        assertThat(context.getBean("&deptMapper")).isInstanceOf(MapperFactoryBean.class);
        assertThat(context.containsBean("deptRepository")).isFalse();
        assertThat(context.containsBean("deptQueryPort")).isFalse();
        assertThat(context.containsBean("userDeptPort")).isFalse();

        // 两个接口确实在测试类路径上：包外有 @Mapper，包内没有 @Mapper，均不应被注册。
        assertThat(OutsidePersistenceMapperProbe.class.isAnnotationPresent(Mapper.class)).isTrue();
        assertThat(UnannotatedMapperProbe.class.isAnnotationPresent(Mapper.class)).isFalse();
        assertThat(context.getBeansOfType(OutsidePersistenceMapperProbe.class)).isEmpty();
        assertThat(context.getBeansOfType(UnannotatedMapperProbe.class)).isEmpty();
        assertThat(context.getBean(SqlSessionFactory.class).getConfiguration().getMapperRegistry().getMappers())
                .containsExactlyInAnyOrder(DeptMapper.class, UserMapper.class, UserTokenMapper.class,
                        LoginLogMapper.class, RoleMapper.class, MenuMapper.class, UserRoleMapper.class,
                        RoleMenuMapper.class, RoleDeptMapper.class, BizMemberMapper.class,
                        CurrencyConfigMapper.class, CurrencyRateMapper.class,
                        CompanyProfileMapper.class, CompanyBankAccountMapper.class,
                        CustomerMapper.class, ContactMapper.class, CustomerBlacklistMapper.class,
                        CustomerPoolConfigMapper.class, CustomerOwnerRecordMapper.class, CustomerClaimLogMapper.class,
                        FollowUpMapper.class, ActivityTaskMapper.class,
                        ProductCategoryMapper.class, ProductMapper.class, ProductPriceTierMapper.class,
                        LeadMapper.class, InquiryMapper.class, InquiryWebhookChannelMapper.class,
                        FileObjectMapper.class, BizAttachmentMapper.class,
                        OpportunityMapper.class, OpportunityItemMapper.class,
                        QuotationMapper.class, QuotationItemMapper.class,
                        OrderMapper.class, OrderItemMapper.class,
                        ReceiptPlanMapper.class, ReceiptMapper.class,
                        MailAccountMapper.class, MailMessageMapper.class);
        assertThat(context.getBean(HikariDataSource.class).isRunning()).isFalse();
    }

    @Test
    void authRoleAndPermissionBeansAreUniqueAndPortsAreNotMappers() {
        var tokenAdapter = context.getBean(TokenPersistenceAdapter.class);
        assertThat(context.getBeansOfType(UserTokenPort.class)).containsOnlyKeys("tokenPersistenceAdapter");
        assertThat(context.getBean(UserTokenPort.class)).isSameAs(tokenAdapter);
        var roleAdapter = context.getBean(RolePersistenceAdapter.class);
        assertThat(context.getBeansOfType(RoleQueryPort.class)).containsOnlyKeys("rolePersistenceAdapter");
        assertThat(context.getBeansOfType(RoleAssignmentPort.class)).containsOnlyKeys("rolePersistenceAdapter");
        assertThat(context.getBean(RoleQueryPort.class)).isSameAs(roleAdapter);
        assertThat(context.getBean(RoleAssignmentPort.class)).isSameAs(roleAdapter);
        assertThat(context.getBeansOfType(RoleApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(PermissionChecker.class)).hasSize(1);
        assertThat(context.getBeansOfType(CurrentUserAccessor.class)).hasSize(1);
        assertThat(context.getBeansOfType(AuditOperatorResolver.class)).hasSize(1);
        assertThat(context.getBeansOfType(DataPermissionApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(SensitiveFormatter.class)).hasSize(1);
        var bizMemberAdapter = context.getBean(BizMemberPersistenceAdapter.class);
        assertThat(context.getBeansOfType(BizMemberPort.class)).containsOnlyKeys("bizMemberPersistenceAdapter");
        assertThat(context.getBean(BizMemberPort.class)).isSameAs(bizMemberAdapter);
        var customerAdapter = context.getBean(CustomerPersistenceAdapter.class);
        assertThat(context.getBeansOfType(CustomerRepository.class)).containsOnlyKeys("customerPersistenceAdapter");
        assertThat(context.getBeansOfType(CustomerQueryPort.class)).containsOnlyKeys("customerPersistenceAdapter");
        assertThat(context.getBean(CustomerRepository.class)).isSameAs(customerAdapter);
        assertThat(context.getBean(CustomerQueryPort.class)).isSameAs(customerAdapter);
        var contactAdapter = context.getBean(ContactPersistenceAdapter.class);
        assertThat(context.getBeansOfType(ContactRepository.class)).containsOnlyKeys("contactPersistenceAdapter");
        assertThat(context.getBeansOfType(ContactQueryPort.class)).containsOnlyKeys("contactPersistenceAdapter");
        assertThat(context.getBean(ContactRepository.class)).isSameAs(contactAdapter);
        assertThat(context.getBean(ContactQueryPort.class)).isSameAs(contactAdapter);
        var blacklistAdapter = context.getBean(CustomerBlacklistPersistenceAdapter.class);
        assertThat(context.getBeansOfType(CustomerBlacklistRepository.class))
                .containsOnlyKeys("customerBlacklistPersistenceAdapter");
        assertThat(context.getBeansOfType(CustomerBlacklistPort.class))
                .containsOnlyKeys("customerBlacklistPersistenceAdapter");
        assertThat(context.getBeansOfType(CustomerDedupQueryPort.class))
                .containsOnlyKeys("customerBlacklistPersistenceAdapter");
        assertThat(context.getBean(CustomerBlacklistRepository.class)).isSameAs(blacklistAdapter);
        assertThat(context.getBean(CustomerBlacklistPort.class)).isSameAs(blacklistAdapter);
        assertThat(context.getBean(CustomerDedupQueryPort.class)).isSameAs(blacklistAdapter);
        var poolAdapter = context.getBean(CustomerPoolPersistenceAdapter.class);
        assertThat(context.getBeansOfType(CustomerPoolConfigRepository.class))
                .containsOnlyKeys("customerPoolPersistenceAdapter");
        assertThat(context.getBeansOfType(CustomerPoolConfigPort.class))
                .containsOnlyKeys("customerPoolPersistenceAdapter");
        assertThat(context.getBeansOfType(CustomerOwnerRecordPort.class))
                .containsOnlyKeys("customerPoolPersistenceAdapter");
        assertThat(context.getBeansOfType(CustomerClaimLogPort.class))
                .containsOnlyKeys("customerPoolPersistenceAdapter");
        assertThat(context.getBean(CustomerPoolConfigRepository.class)).isSameAs(poolAdapter);
        assertThat(context.getBean(CustomerPoolConfigPort.class)).isSameAs(poolAdapter);
        assertThat(context.getBean(CustomerOwnerRecordPort.class)).isSameAs(poolAdapter);
        assertThat(context.getBean(CustomerClaimLogPort.class)).isSameAs(poolAdapter);
        var followUpAdapter = context.getBean(FollowUpPersistenceAdapter.class);
        assertThat(context.getBeansOfType(FollowUpRepository.class))
                .containsOnlyKeys("followUpPersistenceAdapter");
        assertThat(context.getBeansOfType(FollowUpQueryPort.class))
                .containsOnlyKeys("followUpPersistenceAdapter");
        assertThat(context.getBean(FollowUpRepository.class)).isSameAs(followUpAdapter);
        assertThat(context.getBean(FollowUpQueryPort.class)).isSameAs(followUpAdapter);
        var taskAdapter = context.getBean(ActivityTaskPersistenceAdapter.class);
        assertThat(context.getBeansOfType(ActivityTaskRepository.class))
                .containsOnlyKeys("activityTaskPersistenceAdapter");
        assertThat(context.getBeansOfType(ActivityTaskQueryPort.class))
                .containsOnlyKeys("activityTaskPersistenceAdapter");
        assertThat(context.getBean(ActivityTaskRepository.class)).isSameAs(taskAdapter);
        assertThat(context.getBean(ActivityTaskQueryPort.class)).isSameAs(taskAdapter);
        var categoryAdapter = context.getBean(ProductCategoryPersistenceAdapter.class);
        assertThat(context.getBeansOfType(ProductCategoryRepository.class))
                .containsOnlyKeys("productCategoryPersistenceAdapter");
        assertThat(context.getBeansOfType(ProductCategoryQueryPort.class))
                .containsOnlyKeys("productCategoryPersistenceAdapter");
        assertThat(context.getBean(ProductCategoryRepository.class)).isSameAs(categoryAdapter);
        assertThat(context.getBean(ProductCategoryQueryPort.class)).isSameAs(categoryAdapter);
        var productAdapter = context.getBean(ProductPersistenceAdapter.class);
        assertThat(context.getBeansOfType(ProductRepository.class))
                .containsOnlyKeys("productPersistenceAdapter");
        assertThat(context.getBeansOfType(ProductQueryPort.class))
                .containsOnlyKeys("productPersistenceAdapter");
        assertThat(context.getBeansOfType(CategoryProductReferencePort.class))
                .containsOnlyKeys("productPersistenceAdapter");
        assertThat(context.getBean(ProductRepository.class)).isSameAs(productAdapter);
        assertThat(context.getBean(ProductQueryPort.class)).isSameAs(productAdapter);
        assertThat(context.getBean(CategoryProductReferencePort.class)).isSameAs(productAdapter);
        var leadAdapter = context.getBean(LeadPersistenceAdapter.class);
        assertThat(context.getBeansOfType(LeadRepository.class))
                .containsOnlyKeys("leadPersistenceAdapter");
        assertThat(context.getBeansOfType(LeadQueryPort.class))
                .containsOnlyKeys("leadPersistenceAdapter");
        assertThat(context.getBean(LeadRepository.class)).isSameAs(leadAdapter);
        assertThat(context.getBean(LeadQueryPort.class)).isSameAs(leadAdapter);
        var inquiryAdapter = context.getBean(InquiryPersistenceAdapter.class);
        assertThat(context.getBeansOfType(InquiryRepository.class))
                .containsOnlyKeys("inquiryPersistenceAdapter");
        assertThat(context.getBeansOfType(InquiryQueryPort.class))
                .containsOnlyKeys("inquiryPersistenceAdapter");
        assertThat(context.getBean(InquiryRepository.class)).isSameAs(inquiryAdapter);
        assertThat(context.getBean(InquiryQueryPort.class)).isSameAs(inquiryAdapter);
        var webhookAdapter = context.getBean(InquiryWebhookChannelPersistenceAdapter.class);
        assertThat(context.getBeansOfType(InquiryWebhookChannelRepository.class))
                .containsOnlyKeys("inquiryWebhookChannelPersistenceAdapter");
        assertThat(context.getBeansOfType(InquiryWebhookChannelQueryPort.class))
                .containsOnlyKeys("inquiryWebhookChannelPersistenceAdapter");
        assertThat(context.getBean(InquiryWebhookChannelRepository.class)).isSameAs(webhookAdapter);
        assertThat(context.getBean(InquiryWebhookChannelQueryPort.class)).isSameAs(webhookAdapter);
        var fileAdapter = context.getBean(FilePersistenceAdapter.class);
        assertThat(context.getBeansOfType(FileObjectRepository.class)).containsOnlyKeys("filePersistenceAdapter");
        assertThat(context.getBeansOfType(BizAttachmentRepository.class)).containsOnlyKeys("filePersistenceAdapter");
        assertThat(context.getBeansOfType(BizAttachmentQueryPort.class)).containsOnlyKeys("filePersistenceAdapter");
        assertThat(context.getBean(FileObjectRepository.class)).isSameAs(fileAdapter);
        assertThat(context.getBean(BizAttachmentRepository.class)).isSameAs(fileAdapter);
        assertThat(context.getBean(BizAttachmentQueryPort.class)).isSameAs(fileAdapter);
        assertThat(context.getBeansOfType(FileBinaryStoragePort.class)).containsOnlyKeys("localFileStorageAdapter");
        var opportunityAdapter = context.getBean(OpportunityPersistenceAdapter.class);
        assertThat(context.getBeansOfType(OpportunityRepository.class))
                .containsOnlyKeys("opportunityPersistenceAdapter");
        assertThat(context.getBeansOfType(OpportunityQueryPort.class))
                .containsOnlyKeys("opportunityPersistenceAdapter");
        assertThat(context.getBean(OpportunityRepository.class)).isSameAs(opportunityAdapter);
        assertThat(context.getBean(OpportunityQueryPort.class)).isSameAs(opportunityAdapter);
        var quotationAdapter = context.getBean(QuotationPersistenceAdapter.class);
        assertThat(context.getBeansOfType(QuotationRepository.class))
                .containsOnlyKeys("quotationPersistenceAdapter");
        assertThat(context.getBeansOfType(QuotationQueryPort.class))
                .containsOnlyKeys("quotationPersistenceAdapter");
        assertThat(context.getBean(QuotationRepository.class)).isSameAs(quotationAdapter);
        assertThat(context.getBean(QuotationQueryPort.class)).isSameAs(quotationAdapter);
        var orderAdapter = context.getBean(OrderPersistenceAdapter.class);
        assertThat(context.getBeansOfType(OrderRepository.class))
                .containsOnlyKeys("orderPersistenceAdapter");
        assertThat(context.getBeansOfType(OrderQueryPort.class))
                .containsOnlyKeys("orderPersistenceAdapter");
        assertThat(context.getBean(OrderRepository.class)).isSameAs(orderAdapter);
        assertThat(context.getBean(OrderQueryPort.class)).isSameAs(orderAdapter);
        var receiptAdapter = context.getBean(ReceiptPersistenceAdapter.class);
        assertThat(context.getBeansOfType(ReceiptPlanRepository.class))
                .containsOnlyKeys("receiptPersistenceAdapter");
        assertThat(context.getBeansOfType(ReceiptRepository.class))
                .containsOnlyKeys("receiptPersistenceAdapter");
        assertThat(context.getBeansOfType(ReceiptQueryPort.class))
                .containsOnlyKeys("receiptPersistenceAdapter");
        assertThat(context.getBean(ReceiptPlanRepository.class)).isSameAs(receiptAdapter);
        assertThat(context.getBean(ReceiptRepository.class)).isSameAs(receiptAdapter);
        assertThat(context.getBean(ReceiptQueryPort.class)).isSameAs(receiptAdapter);
        var mailAdapter = context.getBean(MailPersistenceAdapter.class);
        assertThat(context.getBeansOfType(MailAccountRepository.class))
                .containsOnlyKeys("mailPersistenceAdapter");
        assertThat(context.getBeansOfType(MailMessageRepository.class))
                .containsOnlyKeys("mailPersistenceAdapter");
        assertThat(context.getBeansOfType(MailQueryPort.class))
                .containsOnlyKeys("mailPersistenceAdapter");
        assertThat(context.getBean(MailAccountRepository.class)).isSameAs(mailAdapter);
        assertThat(context.getBean(MailMessageRepository.class)).isSameAs(mailAdapter);
        assertThat(context.getBean(MailQueryPort.class)).isSameAs(mailAdapter);
        assertThat(context.getBeansOfType(MailSecretCipherPort.class)).containsOnlyKeys("aesGcmMailSecretCipher");
        assertThat(context.getBeansOfType(MailHtmlSanitizerPort.class)).containsOnlyKeys("jsoupMailHtmlSanitizer");
        assertThat(context.getBeansOfType(MailTransportPort.class)).containsOnlyKeys("jakartaMailTransportAdapter");
        assertThat(context.getBeansOfType(CustomerApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(ContactApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(ActivityApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(ProductApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(LeadApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(InquiryApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(InquiryClassifier.class)).hasSize(1);
        assertThat(context.getBeansOfType(OpportunityApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(QuotationApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(PricingCalculator.class)).hasSize(1);
        assertThat(context.getBeansOfType(OrderApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(ReceiptApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(FileStorageApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(BizAttachmentAccessChecker.class)).containsOnlyKeys(
                "companyLogoAttachmentAccessChecker", "customerBizAttachmentAccessChecker",
                "inquiryBizAttachmentAccessChecker", "quotationBizAttachmentAccessChecker",
                "orderBizAttachmentAccessChecker");
        assertThat(context.containsBean("permission")).isTrue();
    }

    @Test
    void referenceDeleteGuardsAreRegisteredByEveryReferencingModuleAndExemptFromRowLevelFiltering() {
        // 每个在数据里引用客户、产品、线索、商机、报价单或销售订单的模块都要登记自己的删除保护实现；少一个就能删掉仍被引用的数据。
        assertThat(context.getBeansOfType(CustomerReferenceDeleteGuard.class))
                .containsOnlyKeys("activityCustomerReferenceDeleteGuard", "leadCustomerReferenceDeleteGuard",
                        "inquiryCustomerReferenceDeleteGuard", "opportunityCustomerReferenceDeleteGuard",
                        "quotationCustomerReferenceDeleteGuard", "orderCustomerReferenceDeleteGuard",
                        "receiptCustomerReferenceDeleteGuard");
        assertThat(context.getBeansOfType(ProductReferenceDeleteGuard.class))
                .containsOnlyKeys("inquiryProductReferenceDeleteGuard",
                        "opportunityProductReferenceDeleteGuard",
                        "quotationProductReferenceDeleteGuard",
                        "orderProductReferenceDeleteGuard");
        assertThat(context.getBeansOfType(LeadReferenceDeleteGuard.class))
                .containsOnlyKeys("inquiryLeadReferenceDeleteGuard");
        assertThat(context.getBeansOfType(OpportunityReferenceDeleteGuard.class))
                .containsOnlyKeys("quotationOpportunityReferenceDeleteGuard",
                        "orderOpportunityReferenceDeleteGuard");
        assertThat(context.getBeansOfType(QuotationReferenceDeleteGuard.class))
                .containsOnlyKeys("orderQuotationReferenceDeleteGuard");
        assertThat(context.getBeansOfType(OrderReferenceDeleteGuard.class))
                .containsOnlyKeys("receiptOrderReferenceDeleteGuard");

        // 受数据权限保护的表上，保护语句若未登记豁免，会被按当前操作人的行级范围过滤，
        // 漏掉他人名下的引用后放行删除，所以逐条确认语句存在且已豁免。
        var queryConfiguration = context.getBean(DataPermissionQueryConfiguration.class);
        var mappedStatements = context.getBean(SqlSessionFactory.class).getConfiguration();
        for (String statementId : List.of(
                ActivityTaskMapper.class.getName() + ".selectActiveIdByCustomerIdForUpdate",
                ActivityTaskMapper.class.getName() + ".selectActiveIdByBizForUpdate",
                LeadMapper.class.getName() + ".selectActiveIdByCustomerForUpdate",
                InquiryMapper.class.getName() + ".selectActiveIdByCustomerForUpdate",
                InquiryMapper.class.getName() + ".selectActiveIdByProductForUpdate",
                InquiryMapper.class.getName() + ".selectActiveIdByLeadForUpdate",
                OpportunityMapper.class.getName() + ".selectActiveIdByCustomerIdForUpdate",
                QuotationMapper.class.getName() + ".selectActiveIdByCustomerIdForUpdate",
                QuotationMapper.class.getName() + ".selectActiveIdByOpportunityIdForUpdate",
                OrderMapper.class.getName() + ".selectActiveIdByCustomerIdForUpdate",
                OrderMapper.class.getName() + ".selectActiveIdByOpportunityIdForUpdate",
                OrderMapper.class.getName() + ".selectActiveIdByQuotationIdForUpdate",
                ReceiptPlanMapper.class.getName() + ".selectActiveIdByCustomerIdForUpdate",
                ReceiptPlanMapper.class.getName() + ".selectActiveIdByOrderIdForUpdate",
                ReceiptMapper.class.getName() + ".selectActiveIdByCustomerIdForUpdate",
                ReceiptMapper.class.getName() + ".selectActiveIdByOrderIdForUpdate")) {
            assertThat(mappedStatements.hasStatement(statementId))
                    .as("删除保护语句必须存在：%s", statementId).isTrue();
            assertThat(queryConfiguration.isStatementExempted(statementId))
                    .as("删除保护语句必须豁免数据权限：%s", statementId).isTrue();
        }
    }

    @Test
    void customerMergeReachesEveryModuleThatReferencesCustomers() {
        // 合并会删掉源客户，每个在数据里引用客户的模块都必须参与级联，否则它的记录会指向一条已不存在的客户
        assertThat(context.getBeansOfType(CustomerHandoverParticipant.class))
                .containsOnlyKeys("activityCustomerHandoverAdapter", "opportunityCustomerHandoverParticipant",
                        "quotationCustomerHandoverParticipant", "leadCustomerHandoverParticipant",
                        "inquiryCustomerHandoverParticipant", "orderCustomerHandoverParticipant",
                        "receiptCustomerHandoverParticipant");

        var queryConfiguration = context.getBean(DataPermissionQueryConfiguration.class);
        var mappedStatements = context.getBean(SqlSessionFactory.class).getConfiguration();
        for (String statementId : List.of(
                LeadMapper.class.getName() + ".rebindCustomerLeads",
                InquiryMapper.class.getName() + ".rebindCustomerInquiries",
                OrderMapper.class.getName() + ".rebindCustomerOrders",
                ReceiptPlanMapper.class.getName() + ".rebindCustomerPlans",
                ReceiptMapper.class.getName() + ".rebindCustomerReceipts")) {
            assertThat(mappedStatements.hasStatement(statementId))
                    .as("客户合并的归并语句必须存在：%s", statementId).isTrue();
            assertThat(queryConfiguration.isStatementExempted(statementId))
                    .as("客户合并的归并语句必须豁免数据权限：%s", statementId).isTrue();
        }
    }

    @Test
    void dashboardStatisticsStatementsStayUnderRowLevelDataPermission() {
        // 看板不查业务表，数字全部来自各业务域的聚合语句。这些语句必须留在数据权限拦截之下，
        // 一旦被登记豁免，业务员就会在自己的看板上看到全公司的数字，所以逐条确认它们存在且没有豁免。
        var queryConfiguration = context.getBean(DataPermissionQueryConfiguration.class);
        var mappedStatements = context.getBean(SqlSessionFactory.class).getConfiguration();
        for (String statementId : List.of(
                InquiryMapper.class.getName() + ".selectStatisticsRow",
                OpportunityMapper.class.getName() + ".selectFunnelRows",
                OpportunityMapper.class.getName() + ".selectWinLossRow",
                OrderMapper.class.getName() + ".selectApprovedAmountRows",
                OrderMapper.class.getName() + ".selectOutstandingAmountRows",
                OrderMapper.class.getName() + ".selectPerformanceRankingRows",
                ReceiptMapper.class.getName() + ".selectApprovedAmountRows",
                ReceiptMapper.class.getName() + ".selectReceivedAmountRows",
                ReceiptMapper.class.getName() + ".selectOwnerRankingRows",
                CustomerMapper.class.getName() + ".selectNewCustomerCount",
                CustomerMapper.class.getName() + ".selectLevelCountRows",
                CustomerMapper.class.getName() + ".selectNewCustomerRankingRows",
                CustomerMapper.class.getName() + ".selectCountryCountRows",
                CustomerMapper.class.getName() + ".selectSourceCountRows",
                InquiryMapper.class.getName() + ".selectFirstReplyRows",
                OrderMapper.class.getName() + ".selectDeptAmountRows")) {
            assertThat(mappedStatements.hasStatement(statementId))
                    .as("看板统计语句必须存在：%s", statementId).isTrue();
            assertThat(queryConfiguration.isStatementExempted(statementId))
                    .as("看板统计语句必须受数据权限过滤，不得登记豁免：%s", statementId).isFalse();
        }
    }

    @Test
    void statisticsOnTablesWithoutOwnerColumnKeepTheirExplicitlyScopedStatements() {
        // 跟进记录与客户归属流水没有登记行级规则，拦截器不会自动过滤。看板在这两张表上的统计语句必须存在，
        // 它们由应用层按当前登录用户的数据范围显式限定记录人或原负责人、领取人；真实的范围效果由集成测试覆盖。
        var queryConfiguration = context.getBean(DataPermissionQueryConfiguration.class);
        for (String table : List.of("crm_follow_up", "crm_customer_owner_record")) {
            assertThat(queryConfiguration.isExempted(table)).as("表 %s 应保持豁免", table).isTrue();
        }
        var mappedStatements = context.getBean(SqlSessionFactory.class).getConfiguration();
        for (String statementId : List.of(
                FollowUpMapper.class.getName() + ".countDuePlans",
                FollowUpMapper.class.getName() + ".countDonePlans",
                CustomerOwnerRecordMapper.class.getName() + ".countByFromUser",
                CustomerOwnerRecordMapper.class.getName() + ".countByToUser",
                CustomerOwnerRecordMapper.class.getName() + ".countClaimedThenDealt")) {
            assertThat(mappedStatements.hasStatement(statementId))
                    .as("看板在豁免表上的统计语句必须存在：%s", statementId).isTrue();
        }
    }

    @Test
    void currencyConfigBeansAreUniqueAndItsTablesStayOutsideRowLevelFiltering() {
        var adapter = context.getBean(CurrencyPersistenceAdapter.class);
        assertThat(context.getBeansOfType(CurrencyConfigRepository.class))
                .containsOnlyKeys("currencyPersistenceAdapter");
        assertThat(context.getBean(CurrencyConfigRepository.class)).isSameAs(adapter);
        assertThat(context.getBeansOfType(CurrencyApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(CurrencyConfigMapper.class)).containsOnlyKeys("currencyConfigMapper");
        assertThat(context.getBeansOfType(CurrencyRateMapper.class)).containsOnlyKeys("currencyRateMapper");

        // 币种设置全公司共享，按功能权限控制，不按行级数据范围过滤
        var queryConfiguration = context.getBean(DataPermissionQueryConfiguration.class);
        assertThat(queryConfiguration.isExempted("sys_currency_config")).isTrue();
        assertThat(queryConfiguration.isExempted("sys_currency_rate")).isTrue();

        var companyAdapter = context.getBean(CompanyProfilePersistenceAdapter.class);
        assertThat(context.getBeansOfType(CompanyProfileRepository.class))
                .containsOnlyKeys("companyProfilePersistenceAdapter");
        assertThat(context.getBean(CompanyProfileRepository.class)).isSameAs(companyAdapter);
        assertThat(context.getBeansOfType(CompanyProfileApi.class)).hasSize(1);
        assertThat(context.getBeansOfType(CompanyProfileMapper.class)).containsOnlyKeys("companyProfileMapper");
        assertThat(context.getBeansOfType(CompanyBankAccountMapper.class))
                .containsOnlyKeys("companyBankAccountMapper");
        assertThat(queryConfiguration.isExempted("sys_company_profile")).isTrue();
        assertThat(queryConfiguration.isExempted("sys_company_bank_account")).isTrue();
    }

    @Test
    void offboardingHandoverReachesEveryModuleAndExemptsItsQueries() {
        assertThat(context.getBeansOfType(UserOffboardingHandoverParticipant.class))
                .containsOnlyKeys("customerUserOffboardingParticipant", "leadUserOffboardingParticipant",
                        "inquiryUserOffboardingParticipant", "taskUserOffboardingParticipant");

        var queryConfiguration = context.getBean(DataPermissionQueryConfiguration.class);
        var mappedStatements = context.getBean(SqlSessionFactory.class).getConfiguration();
        for (String statementId : List.of(
                LeadMapper.class.getName() + ".countActiveByOwner",
                LeadMapper.class.getName() + ".reassignActiveByOwner",
                InquiryMapper.class.getName() + ".countActiveByOwner",
                InquiryMapper.class.getName() + ".reassignActiveByOwner",
                ActivityTaskMapper.class.getName() + ".countPendingByAssignee",
                ActivityTaskMapper.class.getName() + ".reassignPendingByAssignee")) {
            assertThat(mappedStatements.hasStatement(statementId))
                    .as("离职交接语句必须存在：%s", statementId).isTrue();
            assertThat(queryConfiguration.isStatementExempted(statementId))
                    .as("离职交接语句必须豁免数据权限：%s", statementId).isTrue();
        }
        assertThat(queryConfiguration.isExempted("crm_inquiry_webhook_channel")).isTrue();
        assertThat(queryConfiguration.isExempted("sys_file_object")).isTrue();
        assertThat(queryConfiguration.isExempted("crm_biz_attachment")).isTrue();
        assertThat(queryConfiguration.isExempted("crm_mail_account")).isTrue();
        assertThat(queryConfiguration.isExempted("crm_mail_message")).isTrue();
    }
}
