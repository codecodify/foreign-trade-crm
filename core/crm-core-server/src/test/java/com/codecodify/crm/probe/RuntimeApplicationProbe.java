package com.codecodify.crm.probe;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codecodify.crm.core.composition.CrmCoreConfiguration;
import com.codecodify.crm.core.composition.security.SecurityConfiguration;
import com.codecodify.crm.core.composition.support.demo.DemoSeedConfiguration;
import com.codecodify.crm.core.composition.support.persistence.CrmDataPermissionInterceptor;
import com.codecodify.crm.core.composition.support.persistence.MybatisPlusConfiguration;
import com.codecodify.crm.core.composition.support.scheduling.SchedulingConfiguration;
import com.codecodify.crm.core.composition.support.web.MaskingResponseAdvice;
import com.codecodify.crm.core.composition.support.web.WebErrorResponseHandler;
import com.codecodify.crm.core.modules.activity.ActivityModuleConfiguration;
import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpQueryPort;
import com.codecodify.crm.core.modules.activity.followup.domain.repository.FollowUpRepository;
import com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence.FollowUpMapper;
import com.codecodify.crm.core.modules.activity.task.application.port.ActivityTaskQueryPort;
import com.codecodify.crm.core.modules.activity.task.domain.repository.ActivityTaskRepository;
import com.codecodify.crm.core.modules.activity.task.infrastructure.persistence.ActivityTaskMapper;
import com.codecodify.crm.core.modules.customer.CustomerModuleConfiguration;
import com.codecodify.crm.core.modules.infra.InfraModuleConfiguration;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.infra.api.file.FileStorageApi;
import com.codecodify.crm.core.modules.infra.file.application.port.BizAttachmentQueryPort;
import com.codecodify.crm.core.modules.infra.file.application.port.FileBinaryStoragePort;
import com.codecodify.crm.core.modules.infra.file.domain.repository.BizAttachmentRepository;
import com.codecodify.crm.core.modules.infra.file.domain.repository.FileObjectRepository;
import com.codecodify.crm.core.modules.infra.file.infrastructure.persistence.BizAttachmentMapper;
import com.codecodify.crm.core.modules.infra.file.infrastructure.persistence.FileObjectMapper;
import com.codecodify.crm.core.modules.inquiry.InquiryModuleConfiguration;
import com.codecodify.crm.core.modules.inquiry.api.InquiryApi;
import com.codecodify.crm.core.modules.inquiry.api.InquiryClassifier;
import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.inquiry.inbox.domain.repository.InquiryRepository;
import com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence.InquiryMapper;
import com.codecodify.crm.core.modules.inquiry.webhook.application.port.InquiryWebhookChannelQueryPort;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.repository.InquiryWebhookChannelRepository;
import com.codecodify.crm.core.modules.inquiry.webhook.infrastructure.persistence.InquiryWebhookChannelMapper;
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
import com.codecodify.crm.core.modules.opportunity.OpportunityModuleConfiguration;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityReferenceDeleteGuard;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.port.OpportunityQueryPort;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository.OpportunityRepository;
import com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence.OpportunityItemMapper;
import com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence.OpportunityMapper;
import com.codecodify.crm.core.modules.quotation.QuotationModuleConfiguration;
import com.codecodify.crm.core.modules.quotation.api.PricingCalculator;
import com.codecodify.crm.core.modules.quotation.api.QuotationApi;
import com.codecodify.crm.core.modules.quotation.api.QuotationReferenceDeleteGuard;
import com.codecodify.crm.core.modules.quotation.quote.application.port.QuotationQueryPort;
import com.codecodify.crm.core.modules.quotation.quote.domain.repository.QuotationRepository;
import com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence.QuotationItemMapper;
import com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence.QuotationMapper;
import com.codecodify.crm.core.modules.order.OrderModuleConfiguration;
import com.codecodify.crm.core.modules.order.api.OrderApi;
import com.codecodify.crm.core.modules.order.api.OrderReferenceDeleteGuard;
import com.codecodify.crm.core.modules.order.contract.application.port.OrderQueryPort;
import com.codecodify.crm.core.modules.order.contract.domain.repository.OrderRepository;
import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderItemMapper;
import com.codecodify.crm.core.modules.order.contract.infrastructure.persistence.OrderMapper;
import com.codecodify.crm.core.modules.receipt.ReceiptModuleConfiguration;
import com.codecodify.crm.core.modules.receipt.api.ReceiptApi;
import com.codecodify.crm.core.modules.receipt.payment.application.port.ReceiptQueryPort;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptPlanRepository;
import com.codecodify.crm.core.modules.receipt.payment.domain.repository.ReceiptRepository;
import com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence.ReceiptMapper;
import com.codecodify.crm.core.modules.receipt.payment.infrastructure.persistence.ReceiptPlanMapper;
import com.codecodify.crm.core.modules.statistics.StatisticsModuleConfiguration;
import com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.DashboardController;
import com.codecodify.crm.core.modules.lead.api.LeadApi;
import com.codecodify.crm.core.modules.lead.lead.application.port.LeadQueryPort;
import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence.LeadMapper;
import com.codecodify.crm.core.modules.product.ProductModuleConfiguration;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.ProductReferenceDeleteGuard;
import com.codecodify.crm.core.modules.product.catalog.application.port.ProductQueryPort;
import com.codecodify.crm.core.modules.product.catalog.domain.repository.ProductRepository;
import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductMapper;
import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductPriceTierMapper;
import com.codecodify.crm.core.modules.product.category.application.port.CategoryProductReferencePort;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import com.codecodify.crm.core.modules.product.category.domain.repository.ProductCategoryRepository;
import com.codecodify.crm.core.modules.product.category.infrastructure.persistence.ProductCategoryMapper;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerBlacklistPort;
import com.codecodify.crm.core.modules.customer.dedup.application.port.CustomerDedupQueryPort;
import com.codecodify.crm.core.modules.customer.dedup.domain.repository.CustomerBlacklistRepository;
import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistMapper;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerClaimLogPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerPoolConfigPort;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerClaimLogMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerOwnerRecordMapper;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerPoolConfigMapper;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.ContactRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.ContactMapper;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.CustomerMapper;
import com.codecodify.crm.core.server.CoreApplication;
import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.role.RoleApi;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.LoginLogMapper;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.TokenPersistenceAdapter;
import com.codecodify.crm.core.modules.system.auth.infrastructure.persistence.UserTokenMapper;
import com.codecodify.crm.core.modules.system.company.infrastructure.persistence.CompanyBankAccountMapper;
import com.codecodify.crm.core.modules.system.company.infrastructure.persistence.CompanyProfileMapper;
import com.codecodify.crm.core.modules.system.currency.infrastructure.persistence.CurrencyConfigMapper;
import com.codecodify.crm.core.modules.system.currency.infrastructure.persistence.CurrencyRateMapper;
import com.codecodify.crm.core.modules.system.datapermission.application.port.BizMemberPort;
import com.codecodify.crm.core.modules.system.datapermission.infrastructure.persistence.BizMemberMapper;
import com.codecodify.crm.core.modules.system.dept.application.port.DeptQueryPort;
import com.codecodify.crm.core.modules.system.dept.domain.repository.DeptRepository;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptMapper;
import com.codecodify.crm.core.modules.system.dept.infrastructure.persistence.DeptPersistenceAdapter;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.MenuMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleDeptMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RolePersistenceAdapter;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.RoleMenuMapper;
import com.codecodify.crm.core.modules.system.role.infrastructure.persistence.UserRoleMapper;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.port.UserTokenPort;
import com.codecodify.crm.core.modules.system.user.domain.repository.UserRepository;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserMapper;
import com.codecodify.crm.core.modules.system.user.infrastructure.persistence.UserPersistenceAdapter;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.Set;

/** 运行时校验入口：只将该校验类加入可执行 JAR 的运行类路径，不携带测试依赖或其他测试类。 */
public final class RuntimeApplicationProbe {

    private RuntimeApplicationProbe() {
    }

    public static void main(String[] args) {
        String source = CoreApplication.class.getResource("CoreApplication.class").toString();
        require(source.contains("BOOT-INF/classes/"), "启动类必须来自正式 Boot JAR：" + source);
        verifyAssemblyDeclarations();
        try (var context = SpringApplication.run(CoreApplication.class,
                "--spring.main.web-application-type=none",
                "--spring.config.location=classpath:/",
                "--spring.profiles.active=runtime-check",
                "--spring.datasource.url=jdbc:mysql://127.0.0.1:1/runtime_check?connectTimeout=250&socketTimeout=250",
                "--spring.datasource.username=runtime-check",
                "--spring.datasource.password=runtime-check",
                "--spring.sql.init.mode=never",
                "--spring.flyway.enabled=false")) {
            require(context.getBeansOfType(DataSource.class).size() == 1, "必须装配唯一 DataSource");
            require(context.getBeansOfType(SqlSessionFactory.class).size() == 1, "必须装配唯一 SqlSessionFactory");
            require(context.getBeansOfType(PlatformTransactionManager.class).size() == 1, "必须装配唯一事务管理器");
            var interceptor = context.getBean(MybatisPlusInterceptor.class);
            require(interceptor.getInterceptors().size() == 2
                    && interceptor.getInterceptors().getFirst() instanceof CrmDataPermissionInterceptor
                    && interceptor.getInterceptors().get(1) instanceof PaginationInnerInterceptor,
                    "必须先挂载数据权限拦截器，再挂载统一分页插件");
            require(!context.getBean(HikariDataSource.class).isRunning(), "装配检查不能启动连接池或访问数据库");
            var configuration = context.getBean(SqlSessionFactory.class).getConfiguration();
            var adapter = context.getBean(DeptPersistenceAdapter.class);
            require(context.getBeansOfType(DeptRepository.class).keySet().equals(Set.of("deptPersistenceAdapter")),
                    "正式包必须只注册一个部门仓储实现");
            require(context.getBeansOfType(DeptQueryPort.class).keySet().equals(Set.of("deptPersistenceAdapter")),
                    "正式包必须只注册一个部门查询实现");
            require(context.getBeansOfType(UserDeptPort.class).keySet().equals(Set.of("deptPersistenceAdapter")),
                    "正式包必须只注册一个用户部门引用端口实现");
            require(context.getBean(DeptRepository.class) == adapter && context.getBean(DeptQueryPort.class) == adapter
                    && context.getBean(UserDeptPort.class) == adapter,
                    "三个部门相关端口必须由同一持久化适配器提供");
            require(context.getBeansOfType(DeptMapper.class).keySet().equals(Set.of("deptMapper"))
                    && Set.copyOf(configuration.getMapperRegistry().getMappers())
                            .equals(Set.of(DeptMapper.class, UserMapper.class, UserTokenMapper.class,
                                    LoginLogMapper.class, RoleMapper.class, MenuMapper.class, UserRoleMapper.class,
                                    RoleMenuMapper.class, RoleDeptMapper.class, BizMemberMapper.class,
                                    CurrencyConfigMapper.class, CurrencyRateMapper.class,
                                    CompanyProfileMapper.class, CompanyBankAccountMapper.class,
                                    CustomerMapper.class, ContactMapper.class, CustomerBlacklistMapper.class,
                                    CustomerPoolConfigMapper.class, CustomerOwnerRecordMapper.class,
                                    CustomerClaimLogMapper.class, FollowUpMapper.class, ActivityTaskMapper.class,
                                    ProductCategoryMapper.class, ProductMapper.class, ProductPriceTierMapper.class,
                                    LeadMapper.class, InquiryMapper.class, InquiryWebhookChannelMapper.class,
                                    FileObjectMapper.class, BizAttachmentMapper.class,
                                    OpportunityMapper.class, OpportunityItemMapper.class,
                                    QuotationMapper.class, QuotationItemMapper.class,
                                    OrderMapper.class, OrderItemMapper.class,
                                    ReceiptPlanMapper.class, ReceiptMapper.class,
                                    MailAccountMapper.class, MailMessageMapper.class)),
                    "正式包只注册各子域持久化 Mapper，不将领域仓储或应用端口当作 Mapper");
            require(!context.containsBean("deptRepository") && !context.containsBean("deptQueryPort"),
                    "正式包不得额外注册纯接口 Bean");
            var userAdapter = context.getBean(UserPersistenceAdapter.class);
            require(context.getBeansOfType(UserRepository.class).keySet().equals(Set.of("userPersistenceAdapter")),
                    "正式包必须只注册一个用户仓储实现");
            require(context.getBeansOfType(UserQueryPort.class).keySet().equals(Set.of("userPersistenceAdapter")),
                    "正式包必须只注册一个用户查询实现");
            require(context.getBean(UserRepository.class) == userAdapter
                    && context.getBean(UserQueryPort.class) == userAdapter,
                    "两个用户端口必须由同一持久化适配器提供");
            require(context.getBeansOfType(UserMapper.class).keySet().equals(Set.of("userMapper")),
                    "正式包必须只注册一个用户 Mapper");
            require(!context.containsBean("userRepository") && !context.containsBean("userQueryPort")
                    && !context.containsBean("userDeptPort"), "用户纯接口同样不得注册为 Bean");
            var tokenAdapter = context.getBean(TokenPersistenceAdapter.class);
            require(context.getBeansOfType(UserTokenPort.class).keySet().equals(Set.of("tokenPersistenceAdapter")),
                    "正式包必须只注册一个用户会话端口实现");
            require(context.getBean(UserTokenPort.class) == tokenAdapter, "UserTokenPort 必须由令牌持久化适配器提供");
            require(context.getBeansOfType(RoleQueryPort.class).keySet().equals(Set.of("rolePersistenceAdapter"))
                    && context.getBeansOfType(RoleAssignmentPort.class).keySet().equals(Set.of("rolePersistenceAdapter")),
                    "正式包必须只注册一个角色查询与授权端口实现");
            require(context.getBeansOfType(RoleApi.class).size() == 1, "RoleApi 必须唯一");
            require(context.getBeansOfType(PermissionChecker.class).size() == 1, "PermissionChecker 必须唯一");
            require(context.getBeansOfType(CurrentUserAccessor.class).size() == 1, "CurrentUserAccessor 必须唯一");
            require(context.getBeansOfType(AuditOperatorResolver.class).size() == 1, "AuditOperatorResolver 必须唯一");
            require(context.getBeansOfType(DataPermissionApi.class).size() == 1, "DataPermissionApi 必须唯一");
            require(context.getBeansOfType(SensitiveFormatter.class).size() == 1, "SensitiveFormatter 必须唯一");
            require(context.getBeansOfType(BizMemberPort.class).keySet().equals(Set.of("bizMemberPersistenceAdapter")),
                    "正式包必须只注册一个协作成员端口实现");
            require(context.getBeansOfType(CustomerRepository.class).keySet().equals(Set.of("customerPersistenceAdapter"))
                    && context.getBeansOfType(CustomerQueryPort.class).keySet().equals(Set.of("customerPersistenceAdapter")),
                    "正式包必须只注册一个客户仓储与查询端口实现");
            require(context.getBeansOfType(ContactRepository.class).keySet().equals(Set.of("contactPersistenceAdapter"))
                    && context.getBeansOfType(ContactQueryPort.class).keySet().equals(Set.of("contactPersistenceAdapter")),
                    "正式包必须只注册一个联系人仓储与查询端口实现");
            require(context.getBeansOfType(CustomerBlacklistRepository.class).keySet().equals(Set.of("customerBlacklistPersistenceAdapter"))
                    && context.getBeansOfType(CustomerBlacklistPort.class).keySet().equals(Set.of("customerBlacklistPersistenceAdapter"))
                    && context.getBeansOfType(CustomerDedupQueryPort.class).keySet().equals(Set.of("customerBlacklistPersistenceAdapter")),
                    "正式包必须只注册一个黑名单与查重持久化端口实现");
            require(context.getBeansOfType(CustomerPoolConfigRepository.class).keySet().equals(Set.of("customerPoolPersistenceAdapter"))
                    && context.getBeansOfType(CustomerPoolConfigPort.class).keySet().equals(Set.of("customerPoolPersistenceAdapter"))
                    && context.getBeansOfType(CustomerOwnerRecordPort.class).keySet().equals(Set.of("customerPoolPersistenceAdapter"))
                    && context.getBeansOfType(CustomerClaimLogPort.class).keySet().equals(Set.of("customerPoolPersistenceAdapter")),
                    "正式包必须只注册一个公海与流转持久化端口实现");
            require(context.getBeansOfType(FollowUpRepository.class).keySet().equals(Set.of("followUpPersistenceAdapter"))
                    && context.getBeansOfType(FollowUpQueryPort.class).keySet().equals(Set.of("followUpPersistenceAdapter")),
                    "正式包必须只注册一个跟进记录仓储与查询端口实现");
            require(context.getBeansOfType(ActivityTaskRepository.class).keySet().equals(Set.of("activityTaskPersistenceAdapter"))
                    && context.getBeansOfType(ActivityTaskQueryPort.class).keySet().equals(Set.of("activityTaskPersistenceAdapter")),
                    "正式包必须只注册一个待办任务仓储与查询端口实现");
            require(context.getBeansOfType(ProductCategoryRepository.class).keySet().equals(Set.of("productCategoryPersistenceAdapter"))
                    && context.getBeansOfType(ProductCategoryQueryPort.class).keySet().equals(Set.of("productCategoryPersistenceAdapter")),
                    "正式包必须只注册一个产品分类仓储与查询端口实现");
            require(context.getBeansOfType(ProductRepository.class).keySet().equals(Set.of("productPersistenceAdapter"))
                    && context.getBeansOfType(ProductQueryPort.class).keySet().equals(Set.of("productPersistenceAdapter"))
                    && context.getBeansOfType(CategoryProductReferencePort.class).keySet().equals(Set.of("productPersistenceAdapter")),
                    "正式包必须只注册一个产品档案仓储与查询端口实现");
            require(context.getBeansOfType(LeadRepository.class).keySet().equals(Set.of("leadPersistenceAdapter"))
                    && context.getBeansOfType(LeadQueryPort.class).keySet().equals(Set.of("leadPersistenceAdapter")),
                    "正式包必须只注册一个线索仓储与查询端口实现");
            require(context.getBeansOfType(InquiryRepository.class).keySet().equals(Set.of("inquiryPersistenceAdapter"))
                    && context.getBeansOfType(InquiryQueryPort.class).keySet().equals(Set.of("inquiryPersistenceAdapter")),
                    "正式包必须只注册一个询盘仓储与查询端口实现");
            require(context.getBeansOfType(InquiryWebhookChannelRepository.class).keySet().equals(Set.of("inquiryWebhookChannelPersistenceAdapter"))
                    && context.getBeansOfType(InquiryWebhookChannelQueryPort.class).keySet().equals(Set.of("inquiryWebhookChannelPersistenceAdapter")),
                    "正式包必须只注册一个询盘 Webhook 渠道仓储与查询端口实现");
            require(context.getBeansOfType(FileObjectRepository.class).keySet().equals(Set.of("filePersistenceAdapter"))
                    && context.getBeansOfType(BizAttachmentRepository.class).keySet().equals(Set.of("filePersistenceAdapter"))
                    && context.getBeansOfType(BizAttachmentQueryPort.class).keySet().equals(Set.of("filePersistenceAdapter")),
                    "正式包必须只注册一个文件元数据与业务附件仓储及查询端口实现");
            require(context.getBeansOfType(FileBinaryStoragePort.class).keySet().equals(Set.of("localFileStorageAdapter")),
                    "正式包必须只注册一个本地文件二进制存储适配器");
            require(context.getBeansOfType(OpportunityRepository.class).keySet().equals(Set.of("opportunityPersistenceAdapter"))
                    && context.getBeansOfType(OpportunityQueryPort.class).keySet().equals(Set.of("opportunityPersistenceAdapter")),
                    "正式包必须只注册一个商机仓储与查询端口实现");
            require(context.getBeansOfType(QuotationRepository.class).keySet().equals(Set.of("quotationPersistenceAdapter"))
                    && context.getBeansOfType(QuotationQueryPort.class).keySet().equals(Set.of("quotationPersistenceAdapter")),
                    "正式包必须只注册一个报价单仓储与查询端口实现");
            require(context.getBeansOfType(OrderRepository.class).keySet().equals(Set.of("orderPersistenceAdapter"))
                    && context.getBeansOfType(OrderQueryPort.class).keySet().equals(Set.of("orderPersistenceAdapter")),
                    "正式包必须只注册一个销售订单仓储与查询端口实现");
            require(context.getBeansOfType(ReceiptPlanRepository.class).keySet().equals(Set.of("receiptPersistenceAdapter"))
                    && context.getBeansOfType(ReceiptRepository.class).keySet().equals(Set.of("receiptPersistenceAdapter"))
                    && context.getBeansOfType(ReceiptQueryPort.class).keySet().equals(Set.of("receiptPersistenceAdapter")),
                    "正式包必须只注册一个回款与回款计划仓储及查询端口实现");
            require(context.getBeansOfType(MailAccountRepository.class).keySet().equals(Set.of("mailPersistenceAdapter"))
                    && context.getBeansOfType(MailMessageRepository.class).keySet().equals(Set.of("mailPersistenceAdapter"))
                    && context.getBeansOfType(MailQueryPort.class).keySet().equals(Set.of("mailPersistenceAdapter")),
                    "正式包必须只注册一个企业邮箱仓储与查询端口实现");
            require(context.getBeansOfType(MailSecretCipherPort.class).keySet().equals(Set.of("aesGcmMailSecretCipher"))
                    && context.getBeansOfType(MailHtmlSanitizerPort.class).keySet().equals(Set.of("jsoupMailHtmlSanitizer"))
                    && context.getBeansOfType(MailTransportPort.class).keySet().equals(Set.of("jakartaMailTransportAdapter")),
                    "正式包必须注册唯一邮箱加密、净化与传输适配器");
            require(context.getBeansOfType(CustomerApi.class).size() == 1, "CustomerApi 必须唯一");
            require(context.getBeansOfType(ContactApi.class).size() == 1, "ContactApi 必须唯一");
            require(context.getBeansOfType(ActivityApi.class).size() == 1, "ActivityApi 必须唯一");
            require(context.getBeansOfType(ProductApi.class).size() == 1, "ProductApi 必须唯一");
            require(context.getBeansOfType(LeadApi.class).size() == 1, "LeadApi 必须唯一");
            require(context.getBeansOfType(InquiryApi.class).size() == 1, "InquiryApi 必须唯一");
            require(context.getBeansOfType(InquiryClassifier.class).size() == 1, "InquiryClassifier 必须唯一");
            require(context.getBeansOfType(OpportunityApi.class).size() == 1, "OpportunityApi 必须唯一");
            require(context.getBeansOfType(QuotationApi.class).size() == 1, "QuotationApi 必须唯一");
            require(context.getBeansOfType(PricingCalculator.class).size() == 1, "PricingCalculator 必须唯一");
            require(context.getBeansOfType(OrderApi.class).size() == 1, "OrderApi 必须唯一");
            require(context.getBeansOfType(ReceiptApi.class).size() == 1, "ReceiptApi 必须唯一");
            require(context.getBeansOfType(FileStorageApi.class).size() == 1, "FileStorageApi 必须唯一");
            require(context.getBeansOfType(BizAttachmentAccessChecker.class).keySet().equals(Set.of(
                            "companyLogoAttachmentAccessChecker", "customerBizAttachmentAccessChecker",
                            "inquiryBizAttachmentAccessChecker", "quotationBizAttachmentAccessChecker",
                            "orderBizAttachmentAccessChecker")),
                    "正式包必须由各业务模块注册业务附件权限校验器");
            require(context.getBeansOfType(DashboardController.class).size() == 1,
                    "正式包必须注册一个基础看板入口");
            require(context.getBeansOfType(CustomerReferenceDeleteGuard.class).keySet().equals(Set.of(
                            "activityCustomerReferenceDeleteGuard", "leadCustomerReferenceDeleteGuard",
                            "inquiryCustomerReferenceDeleteGuard", "opportunityCustomerReferenceDeleteGuard",
                            "quotationCustomerReferenceDeleteGuard", "orderCustomerReferenceDeleteGuard",
                            "receiptCustomerReferenceDeleteGuard")),
                    "正式包必须由各引用方模块注册客户删除保护实现");
            require(context.getBeansOfType(ProductReferenceDeleteGuard.class).keySet().equals(Set.of(
                            "inquiryProductReferenceDeleteGuard",
                            "opportunityProductReferenceDeleteGuard", "quotationProductReferenceDeleteGuard",
                            "orderProductReferenceDeleteGuard")),
                    "正式包必须由各引用方模块注册产品删除保护实现");
            require(context.getBeansOfType(LeadReferenceDeleteGuard.class).keySet()
                            .equals(Set.of("inquiryLeadReferenceDeleteGuard")),
                    "正式包必须由询盘模块注册线索删除保护实现");
            require(context.getBeansOfType(OpportunityReferenceDeleteGuard.class).keySet()
                            .equals(Set.of("quotationOpportunityReferenceDeleteGuard",
                                    "orderOpportunityReferenceDeleteGuard")),
                    "正式包必须由报价单与订单模块注册商机删除保护实现");
            require(context.getBeansOfType(QuotationReferenceDeleteGuard.class).keySet()
                            .equals(Set.of("orderQuotationReferenceDeleteGuard")),
                    "正式包必须由订单模块注册报价单删除保护实现");
            require(context.getBeansOfType(OrderReferenceDeleteGuard.class).keySet()
                            .equals(Set.of("receiptOrderReferenceDeleteGuard")),
                    "正式包必须由回款模块注册销售订单删除保护实现");
            require(context.getBeansOfType(CustomerHandoverParticipant.class).keySet().equals(Set.of(
                            "activityCustomerHandoverAdapter", "opportunityCustomerHandoverParticipant",
                            "quotationCustomerHandoverParticipant", "leadCustomerHandoverParticipant",
                            "inquiryCustomerHandoverParticipant", "orderCustomerHandoverParticipant",
                            "receiptCustomerHandoverParticipant")),
                    "正式包必须由各引用客户的模块注册客户合并级联参与者");
            require(context.getBeansOfType(UserOffboardingHandoverParticipant.class).keySet().equals(Set.of(
                            "customerUserOffboardingParticipant", "leadUserOffboardingParticipant",
                            "inquiryUserOffboardingParticipant", "taskUserOffboardingParticipant")),
                    "正式包必须由客户/线索/询盘/任务模块注册离职一键交接参与者");
            require(context.containsBean("permission"), "必须注册名为 permission 的表达式 Bean");
            require(configuration.isMapUnderscoreToCamelCase(), "必须读取 application.yaml 的映射配置");
            require(configuration.isArgNameBasedConstructorAutoMapping(), "必须读取 record 构造映射配置");
            System.out.println("PACKAGED_RUNTIME_OK dataSources=1 sqlSessionFactories=1 transactionManagers=1"
                    + " departmentRepositories=1 departmentQueries=1 departmentMappers=1"
                    + " userRepositories=1 userQueries=1 userDeptPorts=1 userMappers=1 assemblyDeclarations=verified");
        }
    }

    /** 同一份声明约束分别作用于单测类路径与正式包中实际加载的配置类。 */
    public static void verifyAssemblyDeclarations() {
        ComponentScan server = onlyComponentScan(CoreApplication.class);
        require(server.value().length == 0 && server.basePackages().length == 0
                        && server.basePackageClasses().length == 0 && server.useDefaultFilters()
                        && server.includeFilters().length == 0,
                "Server 组件扫描必须仅使用启动类所在包的默认范围");
        require(hasTestExcludeFilter(server), "Server 必须保留 TypeExcludeFilter");
        requireImports(CoreApplication.class, Set.of(CrmCoreConfiguration.class));

        require(AnnotatedElementUtils.getMergedRepeatableAnnotations(CrmCoreConfiguration.class, ComponentScan.class)
                .isEmpty(), "Composition 必须显式导入，不能通过组件扫描发现配置");
        requireImports(CrmCoreConfiguration.class,
                Set.of(SystemModuleConfiguration.class, InfraModuleConfiguration.class, CustomerModuleConfiguration.class,
                        ActivityModuleConfiguration.class, ProductModuleConfiguration.class,
                        LeadModuleConfiguration.class, InquiryModuleConfiguration.class,
                        OpportunityModuleConfiguration.class, QuotationModuleConfiguration.class,
                        OrderModuleConfiguration.class, ReceiptModuleConfiguration.class,
                        StatisticsModuleConfiguration.class,
                        MailModuleConfiguration.class,
                        MybatisPlusConfiguration.class, SchedulingConfiguration.class, DemoSeedConfiguration.class,
                        WebErrorResponseHandler.class, MaskingResponseAdvice.class, SecurityConfiguration.class));

        ComponentScan infra = onlyComponentScan(InfraModuleConfiguration.class);
        require(infra.value().length == 0 && infra.basePackages().length == 0
                        && Arrays.equals(infra.basePackageClasses(), new Class<?>[]{InfraModuleConfiguration.class})
                        && infra.useDefaultFilters() && infra.includeFilters().length == 0,
                "Infra 组件扫描必须限于 InfraModuleConfiguration 所在包");
        require(hasTestExcludeFilter(infra), "Infra 必须保留 TypeExcludeFilter");
        MapperScan infraMappers = InfraModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(infraMappers != null && infraMappers.value().length == 0 && infraMappers.basePackages().length == 0
                        && Arrays.equals(infraMappers.basePackageClasses(),
                                new Class<?>[]{FileObjectMapper.class, BizAttachmentMapper.class})
                        && infraMappers.annotationClass() == Mapper.class && infraMappers.markerInterface() == Class.class,
                "Infra Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan customer = onlyComponentScan(CustomerModuleConfiguration.class);
        require(customer.value().length == 0 && customer.basePackages().length == 0
                        && Arrays.equals(customer.basePackageClasses(), new Class<?>[]{CustomerModuleConfiguration.class})
                        && customer.useDefaultFilters() && customer.includeFilters().length == 0,
                "Customer 组件扫描必须限于 CustomerModuleConfiguration 所在包");
        require(hasTestExcludeFilter(customer), "Customer 必须保留 TypeExcludeFilter");
        MapperScan customerMappers = CustomerModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(customerMappers != null && customerMappers.value().length == 0 && customerMappers.basePackages().length == 0
                        && Arrays.equals(customerMappers.basePackageClasses(),
                                new Class<?>[]{
                                        CustomerMapper.class,
                                        ContactMapper.class,
                                        CustomerBlacklistMapper.class,
                                        CustomerPoolConfigMapper.class,
                                        CustomerOwnerRecordMapper.class,
                                        CustomerClaimLogMapper.class
                                })
                        && customerMappers.annotationClass() == Mapper.class && customerMappers.markerInterface() == Class.class,
                "Customer Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan activity = onlyComponentScan(ActivityModuleConfiguration.class);
        require(activity.value().length == 0 && activity.basePackages().length == 0
                        && Arrays.equals(activity.basePackageClasses(), new Class<?>[]{ActivityModuleConfiguration.class})
                        && activity.useDefaultFilters() && activity.includeFilters().length == 0,
                "Activity 组件扫描必须限于 ActivityModuleConfiguration 所在包");
        require(hasTestExcludeFilter(activity), "Activity 必须保留 TypeExcludeFilter");
        MapperScan activityMappers = ActivityModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(activityMappers != null && activityMappers.value().length == 0 && activityMappers.basePackages().length == 0
                        && Arrays.equals(activityMappers.basePackageClasses(),
                                new Class<?>[]{FollowUpMapper.class, ActivityTaskMapper.class})
                        && activityMappers.annotationClass() == Mapper.class && activityMappers.markerInterface() == Class.class,
                "Activity Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan product = onlyComponentScan(ProductModuleConfiguration.class);
        require(product.value().length == 0 && product.basePackages().length == 0
                        && Arrays.equals(product.basePackageClasses(), new Class<?>[]{ProductModuleConfiguration.class})
                        && product.useDefaultFilters() && product.includeFilters().length == 0,
                "Product 组件扫描必须限于 ProductModuleConfiguration 所在包");
        require(hasTestExcludeFilter(product), "Product 必须保留 TypeExcludeFilter");
        MapperScan productMappers = ProductModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(productMappers != null && productMappers.value().length == 0 && productMappers.basePackages().length == 0
                        && Arrays.equals(productMappers.basePackageClasses(),
                                new Class<?>[]{
                                        ProductCategoryMapper.class,
                                        ProductMapper.class,
                                        ProductPriceTierMapper.class
                                })
                        && productMappers.annotationClass() == Mapper.class && productMappers.markerInterface() == Class.class,
                "Product Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan lead = onlyComponentScan(LeadModuleConfiguration.class);
        require(lead.value().length == 0 && lead.basePackages().length == 0
                        && Arrays.equals(lead.basePackageClasses(), new Class<?>[]{LeadModuleConfiguration.class})
                        && lead.useDefaultFilters() && lead.includeFilters().length == 0,
                "Lead 组件扫描必须限于 LeadModuleConfiguration 所在包");
        require(hasTestExcludeFilter(lead), "Lead 必须保留 TypeExcludeFilter");
        MapperScan leadMappers = LeadModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(leadMappers != null && leadMappers.value().length == 0 && leadMappers.basePackages().length == 0
                        && Arrays.equals(leadMappers.basePackageClasses(),
                                new Class<?>[]{LeadMapper.class})
                        && leadMappers.annotationClass() == Mapper.class && leadMappers.markerInterface() == Class.class,
                "Lead Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan inquiry = onlyComponentScan(InquiryModuleConfiguration.class);
        require(inquiry.value().length == 0 && inquiry.basePackages().length == 0
                        && Arrays.equals(inquiry.basePackageClasses(), new Class<?>[]{InquiryModuleConfiguration.class})
                        && inquiry.useDefaultFilters() && inquiry.includeFilters().length == 0,
                "Inquiry 组件扫描必须限于 InquiryModuleConfiguration 所在包");
        require(hasTestExcludeFilter(inquiry), "Inquiry 必须保留 TypeExcludeFilter");
        MapperScan inquiryMappers = InquiryModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(inquiryMappers != null && inquiryMappers.value().length == 0 && inquiryMappers.basePackages().length == 0
                        && Arrays.equals(inquiryMappers.basePackageClasses(),
                                new Class<?>[]{InquiryMapper.class, InquiryWebhookChannelMapper.class})
                        && inquiryMappers.annotationClass() == Mapper.class && inquiryMappers.markerInterface() == Class.class,
                "Inquiry Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan opportunity = onlyComponentScan(OpportunityModuleConfiguration.class);
        require(opportunity.value().length == 0 && opportunity.basePackages().length == 0
                        && Arrays.equals(opportunity.basePackageClasses(), new Class<?>[]{OpportunityModuleConfiguration.class})
                        && opportunity.useDefaultFilters() && opportunity.includeFilters().length == 0,
                "Opportunity 组件扫描必须限于 OpportunityModuleConfiguration 所在包");
        require(hasTestExcludeFilter(opportunity), "Opportunity 必须保留 TypeExcludeFilter");
        MapperScan opportunityMappers = OpportunityModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(opportunityMappers != null && opportunityMappers.value().length == 0 && opportunityMappers.basePackages().length == 0
                        && Arrays.equals(opportunityMappers.basePackageClasses(),
                                new Class<?>[]{OpportunityMapper.class, OpportunityItemMapper.class})
                        && opportunityMappers.annotationClass() == Mapper.class && opportunityMappers.markerInterface() == Class.class,
                "Opportunity Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan quotation = onlyComponentScan(QuotationModuleConfiguration.class);
        require(quotation.value().length == 0 && quotation.basePackages().length == 0
                        && Arrays.equals(quotation.basePackageClasses(), new Class<?>[]{QuotationModuleConfiguration.class})
                        && quotation.useDefaultFilters() && quotation.includeFilters().length == 0,
                "Quotation 组件扫描必须限于 QuotationModuleConfiguration 所在包");
        require(hasTestExcludeFilter(quotation), "Quotation 必须保留 TypeExcludeFilter");
        MapperScan quotationMappers = QuotationModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(quotationMappers != null && quotationMappers.value().length == 0 && quotationMappers.basePackages().length == 0
                        && Arrays.equals(quotationMappers.basePackageClasses(),
                                new Class<?>[]{QuotationMapper.class, QuotationItemMapper.class})
                        && quotationMappers.annotationClass() == Mapper.class && quotationMappers.markerInterface() == Class.class,
                "Quotation Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan order = onlyComponentScan(OrderModuleConfiguration.class);
        require(order.value().length == 0 && order.basePackages().length == 0
                        && Arrays.equals(order.basePackageClasses(), new Class<?>[]{OrderModuleConfiguration.class})
                        && order.useDefaultFilters() && order.includeFilters().length == 0,
                "Order 组件扫描必须限于 OrderModuleConfiguration 所在包");
        require(hasTestExcludeFilter(order), "Order 必须保留 TypeExcludeFilter");
        MapperScan orderMappers = OrderModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(orderMappers != null && orderMappers.value().length == 0 && orderMappers.basePackages().length == 0
                        && Arrays.equals(orderMappers.basePackageClasses(),
                                new Class<?>[]{OrderMapper.class, OrderItemMapper.class})
                        && orderMappers.annotationClass() == Mapper.class && orderMappers.markerInterface() == Class.class,
                "Order Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan receipt = onlyComponentScan(ReceiptModuleConfiguration.class);
        require(receipt.value().length == 0 && receipt.basePackages().length == 0
                        && Arrays.equals(receipt.basePackageClasses(), new Class<?>[]{ReceiptModuleConfiguration.class})
                        && receipt.useDefaultFilters() && receipt.includeFilters().length == 0,
                "Receipt 组件扫描必须限于 ReceiptModuleConfiguration 所在包");
        require(hasTestExcludeFilter(receipt), "Receipt 必须保留 TypeExcludeFilter");
        MapperScan receiptMappers = ReceiptModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(receiptMappers != null && receiptMappers.value().length == 0 && receiptMappers.basePackages().length == 0
                        && Arrays.equals(receiptMappers.basePackageClasses(),
                                new Class<?>[]{ReceiptPlanMapper.class, ReceiptMapper.class})
                        && receiptMappers.annotationClass() == Mapper.class && receiptMappers.markerInterface() == Class.class,
                "Receipt Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        // 看板没有自己的业务表与 Mapper：只允许组件扫描，不得再登记任何 Mapper
        ComponentScan statistics = onlyComponentScan(StatisticsModuleConfiguration.class);
        require(statistics.value().length == 0 && statistics.basePackages().length == 0
                        && Arrays.equals(statistics.basePackageClasses(), new Class<?>[]{StatisticsModuleConfiguration.class})
                        && statistics.useDefaultFilters() && statistics.includeFilters().length == 0,
                "Statistics 组件扫描必须限于 StatisticsModuleConfiguration 所在包");
        require(hasTestExcludeFilter(statistics), "Statistics 必须保留 TypeExcludeFilter");
        require(!StatisticsModuleConfiguration.class.isAnnotationPresent(MapperScan.class),
                "Statistics 没有业务表，不得登记 Mapper 扫描");

        // 邮箱模块同样显式指定扫描包与 Mapper 包，禁止代理 Bean 方法
        ComponentScan mail = onlyComponentScan(MailModuleConfiguration.class);
        require(mail.value().length == 0 && mail.basePackages().length == 0
                        && Arrays.equals(mail.basePackageClasses(), new Class<?>[]{MailModuleConfiguration.class})
                        && mail.useDefaultFilters() && mail.includeFilters().length == 0,
                "Mail 组件扫描必须限于 MailModuleConfiguration 所在包");
        require(hasTestExcludeFilter(mail), "Mail 必须保留 TypeExcludeFilter");
        MapperScan mailMappers = MailModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(mailMappers != null && mailMappers.value().length == 0 && mailMappers.basePackages().length == 0
                        && Arrays.equals(mailMappers.basePackageClasses(),
                                new Class<?>[]{MailAccountMapper.class, MailMessageMapper.class})
                        && mailMappers.annotationClass() == Mapper.class && mailMappers.markerInterface() == Class.class,
                "Mail Mapper 扫描必须限于持久化包并按 Mapper 注解过滤");

        ComponentScan system = onlyComponentScan(SystemModuleConfiguration.class);
        require(system.value().length == 0 && system.basePackages().length == 0
                        && Arrays.equals(system.basePackageClasses(), new Class<?>[]{SystemModuleConfiguration.class})
                        && system.useDefaultFilters() && system.includeFilters().length == 0,
                "System 组件扫描必须限于 SystemModuleConfiguration 所在包");
        require(hasTestExcludeFilter(system), "System 必须保留 TypeExcludeFilter");
        MapperScan mappers = SystemModuleConfiguration.class.getAnnotation(MapperScan.class);
        require(mappers != null && mappers.value().length == 0 && mappers.basePackages().length == 0
                        && Arrays.equals(mappers.basePackageClasses(),
                                new Class<?>[]{DeptMapper.class, UserMapper.class, UserTokenMapper.class,
                                        LoginLogMapper.class, RoleMapper.class, MenuMapper.class, UserRoleMapper.class,
                                        RoleMenuMapper.class, RoleDeptMapper.class, BizMemberMapper.class,
                                        CurrencyConfigMapper.class, CurrencyRateMapper.class,
                                        CompanyProfileMapper.class, CompanyBankAccountMapper.class})
                        && mappers.annotationClass() == Mapper.class && mappers.markerInterface() == Class.class,
                "System Mapper 扫描必须限于各子域持久化包并按 Mapper 注解过滤");
        for (Class<?> type : Set.of(CrmCoreConfiguration.class, SystemModuleConfiguration.class,
                InfraModuleConfiguration.class,
                CustomerModuleConfiguration.class, ActivityModuleConfiguration.class,
                ProductModuleConfiguration.class, LeadModuleConfiguration.class,
                InquiryModuleConfiguration.class, OpportunityModuleConfiguration.class,
                QuotationModuleConfiguration.class, OrderModuleConfiguration.class,
                ReceiptModuleConfiguration.class, StatisticsModuleConfiguration.class,
                MailModuleConfiguration.class)) {
            Configuration configuration = type.getAnnotation(Configuration.class);
            require(configuration != null && !configuration.proxyBeanMethods(), "模块配置不应代理 Bean 方法：" + type);
        }
    }

    private static ComponentScan onlyComponentScan(Class<?> type) {
        Set<ComponentScan> scans = AnnotatedElementUtils.getMergedRepeatableAnnotations(type, ComponentScan.class);
        require(scans.size() == 1, "配置必须只有一份明确的组件扫描声明：" + type);
        return scans.iterator().next();
    }

    private static boolean hasTestExcludeFilter(ComponentScan scan) {
        return Arrays.stream(scan.excludeFilters()).anyMatch(filter -> filter.type() == FilterType.CUSTOM
                && Arrays.asList(filter.classes()).contains(TypeExcludeFilter.class));
    }

    private static void requireImports(Class<?> type, Set<Class<?>> expected) {
        Import imports = type.getAnnotation(Import.class);
        require(imports != null && imports.value().length == expected.size()
                        && Set.copyOf(Arrays.asList(imports.value())).equals(expected),
                "配置必须显式导入约定的模块/支撑入口：" + type);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
