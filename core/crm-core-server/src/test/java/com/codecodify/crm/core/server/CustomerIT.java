package com.codecodify.crm.core.server;

import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.api.ActivityApi;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.api.InquiryApi;
import com.codecodify.crm.core.modules.lead.LeadErrorCodes;
import com.codecodify.crm.core.modules.lead.api.LeadApi;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;
import com.codecodify.crm.core.modules.order.api.OrderApi;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;
import com.codecodify.crm.core.modules.quotation.api.QuotationApi;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;
import com.codecodify.crm.core.modules.receipt.api.ReceiptApi;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberAddCommand;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 01 客户与联系人真实 MySQL 集成测试：
 * 验证 V9–V10 Flyway 迁移、客户与联系人 CRUD、主联系人规则、脱敏与导出，
 * 以及真实业务表 crm_customer 在 5 种角色数据范围（ALL / CUSTOM_DEPT / DEPT_ONLY / DEPT_AND_CHILD / SELF）、
 * sys_biz_member 协作成员、4 种视图场景与多角色读写权限隔离下的 MyBatis-Plus 数据权限拦截器 SQL 改写与分页 count 一致性。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = "crm.system.security.admin-initial-password=Admin@Init1")
@ActiveProfiles("local")
@ContextConfiguration(initializers = CustomerItDatabaseBoundary.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CustomerIT {

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private CustomerApi customerApi;
    @Autowired
    private ContactApi contactApi;
    @Autowired
    private ActivityApi activityApi;
    @Autowired
    private ProductApi productApi;
    @Autowired
    private LeadApi leadApi;
    @Autowired
    private InquiryApi inquiryApi;
    @Autowired
    private OpportunityApi opportunityApi;
    @Autowired
    private QuotationApi quotationApi;
    @Autowired
    private OrderApi orderApi;
    @Autowired
    private ReceiptApi receiptApi;
    @Autowired
    private DataPermissionApi dataPermissionApi;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private MockMvc mvc;
    private String adminToken;

    @BeforeAll
    void setUpAdmin() throws Exception {
        Filter securityChain = context.getBean("springSecurityFilterChain", Filter.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityChain).build();
        String firstToken = login("admin", "Admin@Init1");
        mvc.perform(put("/admin-api/system/user/update-password")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"oldPassword\":\"Admin@Init1\",\"newPassword\":\"Admin@Init2\"}"))
                .andExpect(status().isOk());
        adminToken = login("admin", "Admin@Init2");
    }

    @Test
    void v9AndV10MigrationsCreateTablesAndGrantPresetCustomerMenus() {
        String db = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        assertThat(db).startsWith("crm_customer_it_");

        Integer menuCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 24 AND 34 AND deleted_millis = 0",
                Integer.class);
        assertThat(menuCount).isEqualTo(11);

        List<String> bossPerms = jdbcTemplate.queryForList("""
                SELECT m.perms FROM sys_role_menu rm
                JOIN sys_menu m ON m.id = rm.menu_id
                WHERE rm.role_id = 1 AND rm.deleted_millis = 0 AND m.id BETWEEN 25 AND 34
                ORDER BY m.id
                """, String.class);
        assertThat(bossPerms).containsExactly(
                "customer:customer:query", "customer:customer:create", "customer:customer:update",
                "customer:customer:delete", "customer:customer:export",
                "customer:contact:query", "customer:contact:create", "customer:contact:update",
                "customer:contact:delete", "customer:contact:plain");
    }

    @Test
    void customerAndContactLifecyclePrimarySwitchDeleteProtectionAndApisWorkEndToEnd() throws Exception {
        // 1. 新建客户并随附首位主联系人
        String createBody = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bayern Precision Co., Ltd.",
                                  "website": "https://www.bayern-precision.de/en",
                                  "countryCode": "DE",
                                  "level": "C",
                                  "stage": "INQUIRY",
                                  "source": "EXHIBITION",
                                  "tags": "德国, 机械, 德国",
                                  "remark": "慕尼黑展会客户",
                                  "primaryContact": {
                                    "name": "Klaus Weber",
                                    "title": "Procurement Lead",
                                    "email": "Klaus@Bayern-Precision.DE",
                                    "mobile": "+49 89 12345678",
                                    "whatsapp": "+49 170 12345678"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long customerId = Long.parseLong(JsonPath.read(createBody, "$.id"));

        // 核对规范化字段落库正确
        String normName = jdbcTemplate.queryForObject(
                "SELECT normalized_name FROM crm_customer WHERE id = ?", String.class, customerId);
        String domain = jdbcTemplate.queryForObject(
                "SELECT domain FROM crm_customer WHERE id = ?", String.class, customerId);
        assertThat(normName).isEqualTo("bayern precision");
        assertThat(domain).isEqualTo("bayern-precision.de");

        // 2. 查看客户详情（admin 具备 customer:contact:plain 权限，展示明文）
        String detailJson = mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(customerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Bayern Precision Co., Ltd."))
                .andExpect(jsonPath("$.domain").value("bayern-precision.de"))
                .andExpect(jsonPath("$.tags").value("德国,机械"))
                .andExpect(jsonPath("$.primaryContact.name").value("Klaus Weber"))
                .andExpect(jsonPath("$.primaryContact.email").value("Klaus@Bayern-Precision.DE"))
                .andExpect(jsonPath("$.primaryContact.primaryContact").value(true))
                .andReturn().getResponse().getContentAsString();
        long contact1Id = Long.parseLong(JsonPath.read(detailJson, "$.primaryContact.id"));

        // 3. 新增第二、第三个联系人（默认非主联系人），并校验公共邮箱不写 email_domain
        String c2Body = mvc.perform(post("/admin-api/customer/contact/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "name": "Anna Schmidt",
                                  "title": "Engineer",
                                  "email": "anna.schmidt@gmail.com",
                                  "mobile": "13911112222"
                                }
                                """.formatted(customerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long contact2Id = Long.parseLong(JsonPath.read(c2Body, "$.id"));

        String c2EmailDomain = jdbcTemplate.queryForObject(
                "SELECT email_domain FROM crm_contact WHERE id = ?", String.class, contact2Id);
        assertThat(c2EmailDomain).isNull();

        String c3Body = mvc.perform(post("/admin-api/customer/contact/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "name": "Lukas Meyer",
                                  "email": "lukas@bayern-precision.de",
                                  "mobile": "13933334444"
                                }
                                """.formatted(customerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long contact3Id = Long.parseLong(JsonPath.read(c3Body, "$.id"));

        // 4. 列表接口强制打码（即使 admin 拥有明文权限）
        mvc.perform(get("/admin-api/customer/contact/list-by-customer")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("customerId", Long.toString(customerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].id").value(Long.toString(contact1Id)))
                .andExpect(jsonPath("$[0].email").value("K***@Bayern-Precision.DE"))
                .andExpect(jsonPath("$[1].email").value("a***@gmail.com"));

        // 5. 将第三个联系人切换为主联系人，验证原主联系人自动降为普通联系人
        mvc.perform(put("/admin-api/customer/contact/set-primary")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"contactId": "%d", "customerId": "%d"}
                                """.formatted(contact3Id, customerId)))
                .andExpect(status().isOk());

        List<ContactDto> apiContacts = contactApi.getContactsByCustomerId(customerId);
        assertThat(apiContacts).hasSize(3);
        assertThat(apiContacts.stream().filter(ContactDto::primaryContact).map(ContactDto::id).toList())
                .containsExactly(contact3Id);
        contactApi.validateContactBelongsToCustomer(contact2Id, customerId);

        // 6. 删除当前主联系人 contact3，验证最早创建的剩余联系人 contact1 自动递补为主联系人
        mvc.perform(delete("/admin-api/customer/contact/delete")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(contact3Id)))
                .andExpect(status().isOk());

        assertThat(contactApi.getContact(contact1Id).orElseThrow().primaryContact()).isTrue();

        // 7. 客户下存在未删除联系人时禁止删除客户
        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(customerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_HAS_CONTACTS.code()));

        // 8. 拒绝包含 '*' 遮罩值的更新回写
        mvc.perform(put("/admin-api/customer/contact/update")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "email": "K***@Bayern-Precision.DE"}
                                """.formatted(contact1Id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CONTACT_MASKED_VALUE_REJECTED.code()));

        // 9. 验证 CustomerApi：跟进时间回写与成交标记（C 级自动升 B 级），且成交客户禁止删除
        Instant followUp = Instant.parse("2026-11-21T12:00:00Z");
        Instant nextContact = Instant.parse("2026-11-28T12:00:00Z");
        customerApi.recordCustomerFollowUp(customerId, followUp, nextContact);
        customerApi.markCustomerDealt(customerId);

        CustomerDto dealtDto = customerApi.getCustomer(customerId).orElseThrow();
        assertThat(dealtDto.dealStatus()).isTrue();
        assertThat(dealtDto.level()).isEqualTo("B");
        assertThat(dealtDto.contactLastTime()).isEqualTo(followUp);
        assertThat(dealtDto.contactNextTime()).isEqualTo(nextContact);

        // 清理剩余联系人后，已成交客户仍被禁止删除
        mvc.perform(delete("/admin-api/customer/contact/delete")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(contact1Id)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/customer/contact/delete")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(contact2Id)))
                .andExpect(status().isOk());

        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(customerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_DEAL_DELETE_FORBIDDEN.code()));
    }

    @Test
    void realDatabaseSqlRewritingEnforcesFiveDataScopesBizMembersSceneTypesAndRoleIsolation() throws Exception {
        // 清理前序用例创建的客户数据，确保分页 count 精确断言
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");
        jdbcTemplate.update("DELETE FROM sys_biz_member");

        // 1. 建立部门树：总公司(100) -> deptParent (销售大区) -> deptChild (外贸一部)，以及独立平级部门 deptOther (外贸二部)
        long deptParent = createDept("销售大区", 100L);
        long deptChild = createDept("外贸一部", deptParent);
        long deptOther = createDept("外贸二部", 100L);

        // 2. 创建不同角色与部门范围的员工：
        // - managerUser (挂靠 deptParent，授予 SALES_MANAGER 角色 id=2 [DEPT_AND_CHILD = 4])
        // - deptOnlyUser (挂靠 deptParent，授予自定义 DEPT_ONLY = 3 角色)
        // - customDeptUser (挂靠 deptParent，授予自定义 CUSTOM_DEPT = 2 [仅勾选 deptOther] 角色)
        // - salesChildUser (挂靠 deptChild，授予 SALES 角色 id=3 [SELF = 5])
        // - salesOtherUser (挂靠 deptOther，授予 SALES 角色 id=3 [SELF = 5])
        // - financeSalesUser (挂靠 deptChild，同时拥有 FINANCE 角色 id=5 [ALL 只读] 与 SALES 角色 id=3 [SELF 读写])
        StaffAccount manager = createStaff("it_mgr", "大区主管", deptParent, List.of(2L));
        long deptOnlyRoleId = createCustomRoleWithScope("IT_DEPT_ONLY", "仅本部门角色", 3, List.of(),
                List.of("25", "27", "29", "30"));
        StaffAccount deptOnlyStaff = createStaff("it_dept_only", "本部专员", deptParent, List.of(deptOnlyRoleId));

        long customDeptRoleId = createCustomRoleWithScope("IT_CUSTOM_DEPT", "自定义二部角色", 2, List.of(deptOther),
                List.of("25", "27", "29", "30"));
        StaffAccount customDeptStaff = createStaff("it_custom_dept", "跨部督导", deptParent, List.of(customDeptRoleId));

        StaffAccount salesChild = createStaff("it_sales_child", "一部业务员", deptChild, List.of(3L));
        StaffAccount salesOther = createStaff("it_sales_other", "二部业务员", deptOther, List.of(3L));
        StaffAccount financeAndSales = createStaff("it_fin_sales", "兼职财务业务", deptChild, List.of(3L, 5L));

        // 3. 在各部门员工名下分别创建客户：
        // - custParent: 归属 manager (deptParent)
        // - custChild:  归属 salesChild (deptChild)
        // - custOther:  归属 salesOther (deptOther)，并附带主联系人供导出脱敏验证
        long custParent = createCustomerByAdmin("Parent Dept Corp", manager.id());
        long custChild = createCustomerByAdmin("Child Dept Corp", salesChild.id());
        long custOther = createCustomerWithContactByAdmin(
                "Other Dept Corp", salesOther.id(), "other@corp.com", "13899998888");

        // 4. 验证 5 种角色 data_scope 的分页查询 SQL 改写与 total count 一致性：
        // (a) ALL (data_scope = 1, admin): 看到全部 3 条私海客户
        assertPageCustomerIds(adminToken, null, List.of(custParent, custChild, custOther));

        // (b) DEPT_AND_CHILD (data_scope = 4, manager in deptParent): 看到 deptParent + deptChild 的 2 条
        assertPageCustomerIds(manager.token(), null, List.of(custParent, custChild));

        // (c) DEPT_ONLY (data_scope = 3, deptOnlyStaff in deptParent): 仅看到 deptParent 的 1 条
        assertPageCustomerIds(deptOnlyStaff.token(), null, List.of(custParent));

        // (d) CUSTOM_DEPT (data_scope = 2, customDeptStaff 勾选 deptOther): 看到本人(无) + deptOther 的 1 条
        assertPageCustomerIds(customDeptStaff.token(), null, List.of(custOther));

        // (e) SELF (data_scope = 5, salesChild): 仅看到本人负责的 custChild 1 条
        assertPageCustomerIds(salesChild.token(), null, List.of(custChild));

        // 5. 验证 sys_biz_member 协作成员叠加与读写级别控制：
        // 将 salesChild 添加为 custOther 的只读协作成员（permission_level = 20）
        dataPermissionApi.addMember(new BizMemberAddCommand("customer", custOther, salesChild.id(), 20));

        // salesChild 现在在 ALL 视图下能查到本人负责的 custChild + 协作参与的 custOther（共 2 条）
        assertPageCustomerIds(salesChild.token(), "ALL", List.of(custChild, custOther));
        // OWNED_BY_ME 视图仅返回 custChild
        assertPageCustomerIds(salesChild.token(), "OWNED_BY_ME", List.of(custChild));
        // PARTICIPATED_BY_ME 视图仅返回 custOther
        assertPageCustomerIds(salesChild.token(), "PARTICIPATED_BY_ME", List.of(custOther));
        // manager 的 SUBORDINATE（下属负责的）视图仅返回下属的 custChild，排除 manager 本人的 custParent
        assertPageCustomerIds(manager.token(), "SUBORDINATE", List.of(custChild));

        // salesChild 作为只读成员（20）可以查看 custOther 详情（myPermissionLevel = 20），但编辑时被拒绝（403）
        mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer " + salesChild.token())
                        .param("id", Long.toString(custOther)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myPermissionLevel").value(20));

        mvc.perform(put("/admin-api/customer/update")
                        .header("Authorization", "Bearer " + salesChild.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"remark\":\"只读成员企图篡改\"}".formatted(custOther)))
                .andExpect(status().isForbidden());

        // 升级 salesChild 为读写协作成员（permission_level = 10），此时编辑 custOther 成功（同时通过应用层与 UPDATE 拦截器）
        dataPermissionApi.addMember(new BizMemberAddCommand("customer", custOther, salesChild.id(), 10));
        mvc.perform(put("/admin-api/customer/update")
                        .header("Authorization", "Bearer " + salesChild.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"remark\":\"读写协作成员合法更新\"}".formatted(custOther)))
                .andExpect(status().isOk());

        // 6. 验证多角色读写权限隔离：
        // financeAndSales 拥有 FINANCE（ALL 范围，但仅有 customer:customer:query）和 SALES（SELF 范围，有 customer:customer:update）
        // 查看列表时合并持有 query 的角色为 ALL（3 条），但编辑他人客户 custOther 时仅合并持有 update 的角色（SELF），必须被 403 拒绝！
        assertPageCustomerIds(financeAndSales.token(), null, List.of(custParent, custChild, custOther));
        mvc.perform(put("/admin-api/customer/update")
                        .header("Authorization", "Bearer " + financeAndSales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"remark\":\"借财务只读越权编辑\"}".formatted(custOther)))
                .andExpect(status().isForbidden());

        // 7. 验证 customDeptStaff 导出 CSV：只导出其 CUSTOM_DEPT 范围内的 custOther，且主联系人邮箱与电话强制打码
        byte[] csvBytes = mvc.perform(get("/admin-api/customer/export")
                        .header("Authorization", "Bearer " + customDeptStaff.token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csv).contains("Other Dept Corp");
        assertThat(csv).doesNotContain("Parent Dept Corp", "Child Dept Corp");
        assertThat(csv).contains("o***@corp.com", "138****8888");
        assertThat(csv).doesNotContain("other@corp.com", "13899998888");
    }

    @Test
    void dedupBlacklistPublicEmailExclusionAndConcurrentCreateProtectionWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");
        jdbcTemplate.update("DELETE FROM crm_customer_blacklist");

        // 1. 建档黑名单：拒绝公共邮箱域名作为 DOMAIN 黑名单；新增企业域名黑名单并验证启用/停用与建档拦截
        mvc.perform(post("/admin-api/customer/blacklist/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"matchType": 2, "matchValue": "gmail.com", "reason": "误封公共邮箱"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.BLACKLIST_PUBLIC_DOMAIN_FORBIDDEN.code()));

        String blJson = mvc.perform(post("/admin-api/customer/blacklist/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"matchType": 2, "matchValue": "https://www.Banned-Rival.de/shop", "reason": "恶意同行"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long blacklistId = Long.parseLong(JsonPath.read(blJson, "$.id"));

        // 命中启用黑名单时，建档直接被阻止
        mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Normal Name Co",
                                  "primaryContact": {
                                    "name": "Spy",
                                    "email": "spy@banned-rival.de"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_BLACKLISTED.code()));

        Long adminUserId = jdbcTemplate.queryForObject(
                "SELECT id FROM sys_user WHERE username = 'admin' AND deleted_millis = 0", Long.class);

        // 2. 公共邮箱后缀排除：两个不同客户分别使用 buyer1@gmail.com 与 buyer2@gmail.com，不应误判为企业域名撞单
        long gmailCust1 = createCustomerWithContactByAdmin(
                "Nordic Outdoor AS", adminUserId, "buyer1@gmail.com", "+47 90011111");
        long gmailCust2 = createCustomerWithContactByAdmin(
                "Baltic Marine OÜ", adminUserId, "buyer2@gmail.com", "+372 50022222");
        assertThat(gmailCust1).isNotEqualTo(gmailCust2);

        // 但若使用完全相同的公共邮箱地址 buyer1@gmail.com，则按完整邮箱精确拦截
        mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Third Company",
                                  "primaryContact": {
                                    "name": "Dup Email",
                                    "email": "BUYER1@GMAIL.COM"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_DUPLICATE_IN_PRIVATE.code()));

        // 3. 企业专属邮箱后缀判重：客户 A 拥有 john@rhein-solar.de，新建档客户 B 使用 mary@rhein-solar.de 立即被判撞单
        long enterpriseCust = createCustomerWithContactByAdmin(
                "Rhein Solar GmbH", adminUserId, "john@rhein-solar.de", "+49 221 88889999");

        mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Another Solar Name",
                                  "primaryContact": {
                                    "name": "Mary",
                                    "email": "mary@rhein-solar.de"
                                  }
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_DUPLICATE_IN_PRIVATE.code()));

        // 但在同一家客户（Rhein Solar GmbH）名下新增第二个同企业域名的联系人 mary@rhein-solar.de 则允许通过
        mvc.perform(post("/admin-api/customer/contact/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "name": "Mary",
                                  "email": "mary@rhein-solar.de"
                                }
                                """.formatted(enterpriseCust)))
                .andExpect(status().isOk());

        // 4. 主动查重接口 /admin-api/customer/dedup/check 验证：同时返回黑名单命中、精确匹配（含脱敏）与模糊匹配
        mvc.perform(post("/admin-api/customer/dedup/check")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "Rhein",
                                  "website": "https://www.banned-rival.de",
                                  "email": "john@rhein-solar.de"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.blocked").value(true))
                .andExpect(jsonPath("$.blacklistHits.length()").value(1))
                .andExpect(jsonPath("$.exactMatches[0].customerId").value(Long.toString(enterpriseCust)))
                .andExpect(jsonPath("$.exactMatches[0].ownershipState").value("PRIVATE"))
                .andExpect(jsonPath("$.exactMatches[0].maskedMatchedValue").value("j***@rhein-solar.de"));

        // 停用并删除黑名单条目
        mvc.perform(put("/admin-api/customer/blacklist/update-status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"status\":1}".formatted(blacklistId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/customer/blacklist/delete")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(blacklistId)))
                .andExpect(status().isOk());

        // 5. 多线程并发建档同名客户（不同后缀变体 Co., Ltd. vs LIMITED）：严格只有 1 人成功，另 1 人被拦截
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger duplicateBlockedCount = new AtomicInteger();

        try (var pool = Executors.newFixedThreadPool(2)) {
            String[] variants = {"Concurrent Precision Co., Ltd.", "CONCURRENT PRECISION LIMITED"};
            for (String variant : variants) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await(5, TimeUnit.SECONDS);
                        var res = mvc.perform(post("/admin-api/customer/create")
                                        .header("Authorization", "Bearer " + adminToken)
                                        .contentType(APPLICATION_JSON)
                                        .content("{\"name\":\"%s\"}".formatted(variant)))
                                .andReturn().getResponse();
                        if (res.getStatus() == 200) {
                            successCount.incrementAndGet();
                        } else if (res.getStatus() == 400
                                && res.getContentAsString().contains(
                                        Integer.toString(CustomerErrorCodes.CUSTOMER_DUPLICATE_IN_PRIVATE.code()))) {
                            duplicateBlockedCount.incrementAndGet();
                        }
                    } catch (Exception _) {
                        // 交由下方计数断言统一核对
                    }
                });
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            pool.shutdown();
            assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(duplicateBlockedCount.get()).isEqualTo(1);
    }

    @Test
    void poolFlowQuotasCooldownConcurrentClaimAndAutoRecycleWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_customer_claim_log");
        jdbcTemplate.update("DELETE FROM crm_customer_owner_record");
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");
        jdbcTemplate.update("DELETE FROM sys_biz_member WHERE biz_type = 'customer'");

        // 1. 验证 V12 菜单种子与默认公海规则配置，以及非 BOSS 角色禁止修改公海规则
        Integer v12Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 39 AND 45 AND deleted_millis = 0",
                Integer.class);
        assertThat(v12Menus).isEqualTo(7);

        mvc.perform(get("/admin-api/customer/pool-config/get")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("1"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.defaultFollowExpireDays").value(30))
                .andExpect(jsonPath("$.defaultDealExpireDays").value(90))
                .andExpect(jsonPath("$.cooldownDays").value(15));

        long poolDeptId = createDept("公海测试一部", 100L);
        // 预置角色：2 = SALES_MANAGER，3 = SALES
        StaffAccount manager = createStaff("pool_mgr", "张主管", poolDeptId, List.of(2L));
        StaffAccount sales1 = createStaff("pool_sales1", "李业务", poolDeptId, List.of(3L));
        StaffAccount sales2 = createStaff("pool_sales2", "王业务", poolDeptId, List.of(3L));
        StaffAccount sales3 = createStaff("pool_sales3", "赵业务", poolDeptId, List.of(3L));

        // 业务主管（非 BOSS）尝试修改公海配置应返回 403
        String updateConfigPayload = """
                {
                  "enabled": true,
                  "defaultFollowExpireDays": 30,
                  "defaultDealExpireDays": 90,
                  "levelFollowDaysJson": "{\\"A\\":60,\\"B\\":30,\\"C\\":15,\\"D\\":15,\\"E\\":30}",
                  "notifyDays": 3,
                  "cooldownDays": 15,
                  "maxOwnerCount": 2,
                  "dealCountInLimit": false,
                  "maxLockCount": 1,
                  "maxClaimPerMonth": 1
                }
                """;
        mvc.perform(put("/admin-api/customer/pool-config/update")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content(updateConfigPayload))
                .andExpect(status().isForbidden());

        // BOSS 更新公海配置：maxOwnerCount=2, maxLockCount=1, maxClaimPerMonth=1
        mvc.perform(put("/admin-api/customer/pool-config/update")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content(updateConfigPayload))
                .andExpect(status().isOk());

        // 2. 建档自动写入 actionType = 1 (CREATE) 归属流水，并验证私海锁定上限与锁定保护
        long cust1 = createCustomerWithContactByAdmin(
                "Alpine Optics AG", sales1.id(), "info@alpine-optics.ch", "+41 44 1112233");
        long cust2 = createCustomerWithContactByAdmin(
                "Danube Logistics GmbH", sales1.id(), "contact@danube-log.at", "+43 1 9998877");

        mvc.perform(get("/admin-api/customer/owner-record/list")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("customerId", Long.toString(cust1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].actionType").value(1))
                .andExpect(jsonPath("$[0].toUserId").value(Long.toString(sales1.id())))
                .andExpect(jsonPath("$[0].toUserName").value("李业务"));

        // sales1 锁定 cust1 成功；再锁定 cust2 触发 maxLockCount = 1 上限（1003003007）
        mvc.perform(put("/admin-api/customer/lock")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(cust1)))
                .andExpect(status().isOk());

        mvc.perform(put("/admin-api/customer/lock")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(cust2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_LOCK_LIMIT_EXCEEDED.code()));

        // 已锁定客户禁止退回公海（1003003006）
        mvc.perform(post("/admin-api/customer/pool/put-back")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\",\"reason\":\"尝试退回锁定客户\"}".formatted(cust1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_LOCKED_CANNOT_PUT_POOL.code()));

        // 解锁 cust1 后手动退回公海，并验证退回公海自动清空 sys_biz_member 协作成员
        mvc.perform(put("/admin-api/customer/unlock")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(cust1)))
                .andExpect(status().isOk());

        dataPermissionApi.addMember(new BizMemberAddCommand("customer", cust1, sales2.id(), 20));
        assertThat(dataPermissionApi.getMembers("customer", cust1)).hasSize(1);

        mvc.perform(post("/admin-api/customer/pool/put-back")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\",\"reason\":\"客户暂缓采购\"}".formatted(cust1)))
                .andExpect(status().isOk());

        assertThat(dataPermissionApi.getMembers("customer", cust1)).isEmpty();

        // 3. 公海分页与详情接口强制打码（ALWAYS_MASKED），即使 admin 拥有明文权限也返回脱敏联系方式
        mvc.perform(get("/admin-api/customer/pool/page")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("keyword", "Alpine"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].id").value(Long.toString(cust1)))
                .andExpect(jsonPath("$.list[0].primaryContact.email").value("i***@alpine-optics.ch"));

        mvc.perform(get("/admin-api/customer/pool/get")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(cust1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer.id").value(Long.toString(cust1)))
                .andExpect(jsonPath("$.customer.preOwnerUserId").value(Long.toString(sales1.id())))
                .andExpect(jsonPath("$.customer.poolReason").value("客户暂缓采购"))
                .andExpect(jsonPath("$.contacts[0].email").value("i***@alpine-optics.ch"))
                .andExpect(jsonPath("$.ownerRecords.length()").value(2));

        // 4. 原负责人冷却期拦截：sales1 刚退回公海，15 天冷却期内自行领取报 1003003003
        mvc.perform(post("/admin-api/customer/pool/claim")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(cust1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_CLAIM_IN_COOLDOWN.code()));

        // 5. 多线程并发抢单：sales2 与 sales3 同时抢领公海客户 cust1，严格 1 人成功、1 人报 1003003001
        CountDownLatch claimReady = new CountDownLatch(2);
        CountDownLatch claimStart = new CountDownLatch(1);
        AtomicInteger claimSuccess = new AtomicInteger();
        AtomicInteger alreadyClaimed = new AtomicInteger();

        try (var executor = Executors.newFixedThreadPool(2)) {
            for (String token : List.of(sales2.token(), sales3.token())) {
                executor.submit(() -> {
                    claimReady.countDown();
                    try {
                        claimStart.await(5, TimeUnit.SECONDS);
                        var response = mvc.perform(post("/admin-api/customer/pool/claim")
                                        .header("Authorization", "Bearer " + token)
                                        .contentType(APPLICATION_JSON)
                                        .content("{\"customerId\":\"%d\"}".formatted(cust1)))
                                .andReturn().getResponse();
                        if (response.getStatus() == 200) {
                            claimSuccess.incrementAndGet();
                        } else if (response.getStatus() == 400
                                && response.getContentAsString().contains(
                                        Integer.toString(CustomerErrorCodes.CUSTOMER_ALREADY_CLAIMED.code()))) {
                            alreadyClaimed.incrementAndGet();
                        }
                    } catch (Exception _) {
                        // 交由下方计数断言统一核对
                    }
                });
            }
            assertThat(claimReady.await(5, TimeUnit.SECONDS)).isTrue();
            claimStart.countDown();
            executor.shutdown();
            assertThat(executor.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
        assertThat(claimSuccess.get()).isEqualTo(1);
        assertThat(alreadyClaimed.get()).isEqualTo(1);

        Long winnerUserId = jdbcTemplate.queryForObject(
                "SELECT owner_user_id FROM crm_customer WHERE id = ?", Long.class, cust1);
        assertThat(winnerUserId).isIn(sales2.id(), sales3.id());
        String winnerToken = winnerUserId.equals(sales2.id()) ? sales2.token() : sales3.token();

        // 6. 月度领取上限（maxClaimPerMonth = 1）与主管分配免冷却期/免月度上限、但受私海持有上限（maxOwnerCount = 2）约束
        // 将 cust2 也退回公海，让本轮已领过 1 单的 winner 再次领取 cust2，触发月领取上限 1003003005
        mvc.perform(post("/admin-api/customer/pool/put-back")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\",\"reason\":\"腾出名额\"}".formatted(cust2)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/customer/pool/claim")
                        .header("Authorization", "Bearer " + winnerToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(cust2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_MONTHLY_CLAIM_LIMIT_EXCEEDED.code()));

        // 主管将 cust2 直接分回给尚在冷却期内的原负责人 sales1（主管分配不受冷却期限制）
        mvc.perform(post("/admin-api/customer/pool/assign")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "targetOwnerUserId": "%d",
                                  "reason": "主管特批重新跟进"
                                }
                                """.formatted(cust2, sales1.id())))
                .andExpect(status().isOk());

        // 给 sales1 再建第 2 个客户后达到 maxOwnerCount = 2，尝试建第 3 个私海客户报 1003003004
        long sales1Second = createCustomerByAdmin("Helvetia Solar AG", sales1.id());
        mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Over Limit Third Corp",
                                  "ownerUserId": "%d"
                                }
                                """.formatted(sales1.id())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_OWNER_LIMIT_EXCEEDED.code()));

        // 但若将 cust2 标记为已成交（dealCountInLimit = false），已成交客户不占私海名额，且尝试锁定已成交客户报 1003003008
        customerApi.markCustomerDealt(cust2);
        mvc.perform(put("/admin-api/customer/lock")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(cust2)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_DEAL_LOCK_NOT_NEEDED.code()));

        long sales1ThirdAfterDeal = createCustomerByAdmin("Vltava Engineering s.r.o.", sales1.id());
        assertThat(sales1ThirdAfterDeal).isPositive();

        // 7. 即将进公海预警列表（/admin-api/customer/pool/expiring-page）与超时自动回收（CustomerApi.recycleExpiredCustomers）
        // 默认新建客户等级为 C（15 天未跟进回收，提前 3 天即满 12 天进入预警窗口）
        jdbcTemplate.update(
                "UPDATE crm_customer SET owner_time = DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 13 DAY) WHERE id = ?",
                sales1Second);

        mvc.perform(get("/admin-api/customer/pool/expiring-page")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].id").value(Long.toString(sales1Second)));

        // 此时仅 13 天尚未满 15 天，自动回收返回 0
        assertThat(customerApi.recycleExpiredCustomers(10)).isZero();

        // 将 sales1Second 的 owner_time 推进至 16 天前，同时将 cust2（已成交）与 sales1ThirdAfterDeal（锁定）也推进至 16 天前，验证豁免规则
        mvc.perform(put("/admin-api/customer/lock")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(sales1ThirdAfterDeal)))
                .andExpect(status().isOk());
        jdbcTemplate.update(
                "UPDATE crm_customer SET owner_time = DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 16 DAY) WHERE id IN (?, ?, ?)",
                sales1Second, cust2, sales1ThirdAfterDeal);

        int recycled = customerApi.recycleExpiredCustomers(10);
        assertThat(recycled).isEqualTo(1);

        // sales1Second 已进公海，而 cust2（已成交）与 sales1ThirdAfterDeal（已锁定）仍在私海
        assertThat(customerApi.getCustomer(sales1Second).orElseThrow().ownerUserId()).isNull();
        assertThat(customerApi.getCustomer(cust2).orElseThrow().ownerUserId()).isEqualTo(sales1.id());
        assertThat(customerApi.getCustomer(sales1ThirdAfterDeal).orElseThrow().ownerUserId()).isEqualTo(sales1.id());

        // 核对自动回收归属流水 actionType = 4 (AUTO_RECYCLE)，operatorUserId = 0 ("SYSTEM")
        mvc.perform(get("/admin-api/customer/owner-record/list")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("customerId", Long.toString(sales1Second)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].actionType").value(4))
                .andExpect(jsonPath("$[0].fromUserId").value(Long.toString(sales1.id())))
                .andExpect(jsonPath("$[0].operatorUserId").value("0"))
                .andExpect(jsonPath("$[0].operatorUserName").value("SYSTEM"))
                .andExpect(jsonPath("$[0].reason").value("超时自动回收"));

        // 恢复默认公海额度配置，避免影响同测试类内其余用例
        mvc.perform(put("/admin-api/customer/pool-config/update")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "enabled": true,
                                  "defaultFollowExpireDays": 30,
                                  "defaultDealExpireDays": 90,
                                  "levelFollowDaysJson": "{\\"A\\":60,\\"B\\":30,\\"C\\":15,\\"D\\":15,\\"E\\":30}",
                                  "notifyDays": 3,
                                  "cooldownDays": 15,
                                  "maxOwnerCount": 300,
                                  "dealCountInLimit": false,
                                  "maxLockCount": 20,
                                  "maxClaimPerMonth": 50
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void teamCollaborationCustomerTransferAndSupervisorMergeWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_customer_claim_log");
        jdbcTemplate.update("DELETE FROM crm_customer_owner_record");
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");
        jdbcTemplate.update("DELETE FROM sys_biz_member WHERE biz_type = 'customer'");

        // 1. 验证 V13 迁移种子（id = 46..47：customer:customer:transfer 与 customer:customer:merge）
        Integer v13Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 46 AND 47 AND deleted_millis = 0",
                Integer.class);
        assertThat(v13Menus).isEqualTo(2);

        long deptA = createDept("转移协作一部", 100L);
        long deptB = createDept("转移协作二部", deptA);
        StaffAccount managerA = createStaff("tm_mgr", "一部主管", deptA, List.of(2L));
        StaffAccount salesA = createStaff("tm_sales_a", "业务甲", deptA, List.of(3L));
        StaffAccount salesB = createStaff("tm_sales_b", "业务乙", deptB, List.of(3L));
        StaffAccount salesC = createStaff("tm_sales_c", "业务丙", deptB, List.of(3L));

        long custOlder = createCustomerWithContactByAdmin(
                "Hanseatic Robotics GmbH", salesA.id(), "purchase@hanseatic-robo.de", "+49 40 5556661");

        // 2. 团队协作成员管理：禁止把当前负责人自己添加为协作成员（1003004002）
        mvc.perform(post("/admin-api/customer/team/add")
                        .header("Authorization", "Bearer " + salesA.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerId": "%d", "userId": "%d", "permissionLevel": 10}
                                """.formatted(custOlder, salesA.id())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_OWNER_CANNOT_BE_MEMBER.code()));

        // 负责人 salesA 添加 salesB 为 10（读写成员）、salesC 为 20（只读成员）
        mvc.perform(post("/admin-api/customer/team/add")
                        .header("Authorization", "Bearer " + salesA.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerId": "%d", "userId": "%d", "permissionLevel": 10}
                                """.formatted(custOlder, salesB.id())))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/customer/team/add")
                        .header("Authorization", "Bearer " + salesA.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerId": "%d", "userId": "%d", "permissionLevel": 20}
                                """.formatted(custOlder, salesC.id())))
                .andExpect(status().isOk());

        mvc.perform(get("/admin-api/customer/team/list")
                        .header("Authorization", "Bearer " + salesB.token())
                        .param("customerId", Long.toString(custOlder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].userId").value(Long.toString(salesA.id())))
                .andExpect(jsonPath("$[0].owner").value(true))
                .andExpect(jsonPath("$[0].permissionLevel").value(0))
                .andExpect(jsonPath("$[1].userId").value(Long.toString(salesB.id())))
                .andExpect(jsonPath("$[1].permissionLevel").value(10))
                .andExpect(jsonPath("$[2].userId").value(Long.toString(salesC.id())))
                .andExpect(jsonPath("$[2].permissionLevel").value(20));

        // 读写协作成员 salesB 可以编辑客户资料，但无权添加/移除团队成员、无权退回公海、无权转移客户（1003004001）
        mvc.perform(put("/admin-api/customer/update")
                        .header("Authorization", "Bearer " + salesB.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"tags\":\"机器人,德国\"}".formatted(custOlder)))
                .andExpect(status().isOk());

        mvc.perform(delete("/admin-api/customer/team/remove")
                        .header("Authorization", "Bearer " + salesB.token())
                        .param("customerId", Long.toString(custOlder))
                        .param("userId", Long.toString(salesC.id())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_OWNER_ONLY_OPERATION.code()));

        mvc.perform(post("/admin-api/customer/pool/put-back")
                        .header("Authorization", "Bearer " + salesB.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\",\"reason\":\"协作成员企图退公海\"}".formatted(custOlder)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_OWNER_ONLY_OPERATION.code()));

        mvc.perform(post("/admin-api/customer/transfer")
                        .header("Authorization", "Bearer " + salesB.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerIds": ["%d"], "targetOwnerUserId": "%d"}
                                """.formatted(custOlder, salesC.id())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_OWNER_ONLY_OPERATION.code()));

        // 负责人 salesA 移除只读成员 salesC 成功
        mvc.perform(delete("/admin-api/customer/team/remove")
                        .header("Authorization", "Bearer " + salesA.token())
                        .param("customerId", Long.toString(custOlder))
                        .param("userId", Long.toString(salesC.id())))
                .andExpect(status().isOk());

        // 3. 客户转移：salesA 将 custOlder 转移给 salesB，原负责人策略选 READ_ONLY
        // 自动移除 salesB 原有的 sys_biz_member 记录，将 salesA 转为 20 只读协作成员，并解除锁定状态
        mvc.perform(put("/admin-api/customer/lock")
                        .header("Authorization", "Bearer " + salesA.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(custOlder)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/customer/transfer")
                        .header("Authorization", "Bearer " + salesA.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerIds": ["%d"],
                                  "targetOwnerUserId": "%d",
                                  "oldOwnerPermissionStrategy": "READ_ONLY",
                                  "reason": "区域客户调整交接"
                                }
                                """.formatted(custOlder, salesB.id())))
                .andExpect(status().isOk());

        // 转移后数据权限立即生效：salesB 成为负责人（lockStatus 自动解除为 false），salesA 降为只读成员（编辑返回 403）
        mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer " + salesB.token())
                        .param("id", Long.toString(custOlder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerUserId").value(Long.toString(salesB.id())))
                .andExpect(jsonPath("$.deptId").value(Long.toString(deptB)))
                .andExpect(jsonPath("$.lockStatus").value(false))
                .andExpect(jsonPath("$.myPermissionLevel").value(0));

        mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer " + salesA.token())
                        .param("id", Long.toString(custOlder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myPermissionLevel").value(20));

        mvc.perform(put("/admin-api/customer/update")
                        .header("Authorization", "Bearer " + salesA.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"remark\":\"原负责人只读后企图编辑\"}".formatted(custOlder)))
                .andExpect(status().isForbidden());

        // 4. 主管客户合并：创建一条稍晚建档的重复源客户 custNewer（拥有网址、国家、A 级等级与第 2 位联系人）
        String newerBody = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Hanseatic Automation Branch",
                                  "website": "https://www.hanseatic-automation.de",
                                  "countryCode": "DE",
                                  "level": "A",
                                  "source": "LINKEDIN",
                                  "tags": "德国,自动化",
                                  "remark": "领英开发的分部档案",
                                  "ownerUserId": "%d",
                                  "primaryContact": {
                                    "name": "Lukas Meyer",
                                    "email": "lukas@hanseatic-automation.de",
                                    "mobile": "+49 40 5556662"
                                  }
                                }
                                """.formatted(salesC.id())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long custNewer = Long.parseLong(JsonPath.read(newerBody, "$.id"));

        // 在源客户 custNewer 上把 salesA 加为 10（读写成员），验证合并后 salesA 在主客户上的权限从 20 提升到 10
        mvc.perform(post("/admin-api/customer/team/add")
                        .header("Authorization", "Bearer " + salesC.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerId": "%d", "userId": "%d", "permissionLevel": 10}
                                """.formatted(custNewer, salesA.id())))
                .andExpect(status().isOk());

        // 普通业务员 salesB 无 customer:customer:merge 权限，调用 /merge 返回 403
        mvc.perform(post("/admin-api/customer/merge")
                        .header("Authorization", "Bearer " + salesB.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"sourceCustomerId": "%d", "targetCustomerId": "%d"}
                                """.formatted(custNewer, custOlder)))
                .andExpect(status().isForbidden());

        // 主管 managerA 若反向把较早的 custOlder 合并入较晚的 custNewer，报 1003004005
        mvc.perform(post("/admin-api/customer/merge")
                        .header("Authorization", "Bearer " + managerA.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"sourceCustomerId": "%d", "targetCustomerId": "%d"}
                                """.formatted(custOlder, custNewer)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_MERGE_TARGET_MUST_BE_OLDER.code()));

        // 主管 managerA 正向将较晚的 custNewer 合并入较早的 custOlder
        mvc.perform(post("/admin-api/customer/merge")
                        .header("Authorization", "Bearer " + managerA.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "sourceCustomerId": "%d",
                                  "targetCustomerId": "%d",
                                  "reason": "主管合并同集团重复档案"
                                }
                                """.formatted(custNewer, custOlder)))
                .andExpect(status().isOk());

        // 校验合并结果：源客户已逻辑删除（查询报 1003001001），主客户字段已补齐、标签去重并集、等级升为 A
        mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("id", Long.toString(custNewer)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_NOT_FOUND.code()));

        mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer " + salesA.token())
                        .param("id", Long.toString(custOlder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.website").value("https://www.hanseatic-automation.de"))
                .andExpect(jsonPath("$.domain").value("hanseatic-automation.de"))
                .andExpect(jsonPath("$.countryCode").value("DE"))
                .andExpect(jsonPath("$.level").value("A"))
                .andExpect(jsonPath("$.source").value("LINKEDIN"))
                .andExpect(jsonPath("$.tags").value("机器人,德国,自动化"))
                .andExpect(jsonPath("$.remark").value("领英开发的分部档案"))
                .andExpect(jsonPath("$.myPermissionLevel").value(10));

        // 校验源客户的联系人已迁移到主客户名下（共 2 位联系人，且仅保留主客户原主联系人为 primaryContact = true）
        List<ContactDto> mergedContacts = contactApi.getContactsByCustomerId(custOlder);
        assertThat(mergedContacts).hasSize(2);
        assertThat(mergedContacts.stream().filter(ContactDto::primaryContact).count()).isEqualTo(1);

        // 校验归属变更流水包含 actionType = 7 (MERGE) 与 actionType = 6 (TRANSFER)
        mvc.perform(get("/admin-api/customer/owner-record/list")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("customerId", Long.toString(custOlder)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].actionType").value(7))
                .andExpect(jsonPath("$[0].reason").value("主管合并同集团重复档案"))
                .andExpect(jsonPath("$[1].actionType").value(6))
                .andExpect(jsonPath("$[1].reason").value("区域客户调整交接"));
    }

    @Test
    void activityFollowUpTaskDataPermissionHandoverAndReminderCenterWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_activity_task");
        jdbcTemplate.update("DELETE FROM crm_follow_up");
        jdbcTemplate.update("DELETE FROM crm_customer_claim_log");
        jdbcTemplate.update("DELETE FROM crm_customer_owner_record");
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");
        jdbcTemplate.update("DELETE FROM sys_biz_member");

        // 1. 验证 V15 迁移菜单与按钮权限种子（id = 48..57）
        Integer v15Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 48 AND 57 AND deleted_millis = 0",
                Integer.class);
        assertThat(v15Menus).isEqualTo(10);

        long actDeptParent = createDept("活动测试大区", 100L);
        long actDeptChild = createDept("活动测试一部", actDeptParent);
        StaffAccount manager = createStaff("act_mgr", "活动主管", actDeptParent, List.of(2L));
        StaffAccount sales1 = createStaff("act_sales1", "活动业务一", actDeptChild, List.of(3L));
        StaffAccount sales2 = createStaff("act_sales2", "活动业务二", actDeptChild, List.of(3L));

        long cust1 = createCustomerWithContactByAdmin(
                "Bavaria Photonics GmbH", sales1.id(), "sales@bavaria-photonics.de", "+49 89 7778881");

        // 将 cust1 的 owner_time 回拨至 13 天前（C 级 15 天回收，提前 3 天进入预警），此时尚未写过跟进记录
        jdbcTemplate.update(
                "UPDATE crm_customer SET owner_time = DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 13 DAY) WHERE id = ?",
                cust1);

        // 2. 写跟进前查询提醒中心：sales1 看到 NEVER_FOLLOWED_CUSTOMER = 1 且 POOL_EXPIRING_CUSTOMER = 1
        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.NEVER_FOLLOWED_CUSTOMER").value(1))
                .andExpect(jsonPath("$.countsByType.POOL_EXPIRING_CUSTOMER").value(1))
                .andExpect(jsonPath("$.countsByType.TODAY_TASK").value(0));

        // 3. sales1 新增跟进记录，同时设置下次联系时间为 10 分钟后（落在今日内）且 createNextTask = true
        Instant nowDb = customerApi.getCustomer(cust1).orElseThrow().createTime();
        Instant nextContactToday = nowDb.plusSeconds(600);

        String createFollowUpBody = mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "customer",
                                  "bizId": "%d",
                                  "followUpWay": "WHATSAPP",
                                  "content": "与德方工程师确认光模块波长参数，约定今日稍后发送正式报价",
                                  "followUpTime": "%s",
                                  "nextContactTime": "%s",
                                  "createNextTask": true
                                }
                                """.formatted(cust1, nowDb.toString(), nextContactToday.toString())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long followUpId = Long.parseLong(JsonPath.read(createFollowUpBody, "$.id"));

        // 写跟进后：
        // - cust1.contact_last_time 与 contact_next_time 已自动推进
        // - cust1 立即脱离 NEVER_FOLLOWED_CUSTOMER (0) 与 POOL_EXPIRING_CUSTOMER (0)，进入 TODAY_CONTACT_CUSTOMER (1)
        // - 自动派生的待办任务进入 TODAY_TASK (1)
        CustomerDto updatedCust1 = customerApi.getCustomer(cust1).orElseThrow();
        assertThat(updatedCust1.contactLastTime()).isNotNull();
        assertThat(updatedCust1.contactNextTime()).isNotNull();

        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.NEVER_FOLLOWED_CUSTOMER").value(0))
                .andExpect(jsonPath("$.countsByType.POOL_EXPIRING_CUSTOMER").value(0))
                .andExpect(jsonPath("$.countsByType.TODAY_CONTACT_CUSTOMER").value(1))
                .andExpect(jsonPath("$.countsByType.TODAY_TASK").value(1));

        mvc.perform(get("/admin-api/activity/reminder/page")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("type", "TODAY_TASK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].customerId").value(Long.toString(cust1)))
                .andExpect(jsonPath("$.list[0].title").value("跟进客户：Bavaria Photonics GmbH"));

        // 4. 协作成员写跟进与防篡改校验：把 sales2 设为 cust1 的 10（读写协作成员）
        // sales2 可以新增自己的跟进记录，但企图修改或删除 sales1 撰写的跟进记录时被 1004001004 拦截
        mvc.perform(post("/admin-api/customer/team/add")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerId": "%d", "userId": "%d", "permissionLevel": 10}
                                """.formatted(cust1, sales2.id())))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "customer",
                                  "bizId": "%d",
                                  "followUpWay": "EMAIL",
                                  "content": "协作成员补充产品 CE 认证证书邮件"
                                }
                                """.formatted(cust1)))
                .andExpect(status().isOk());

        mvc.perform(put("/admin-api/activity/follow-up/update")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "content": "企图篡改他人跟进纪要"}
                                """.formatted(followUpId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ActivityErrorCodes.FOLLOW_UP_MODIFY_FORBIDDEN.code()));

        // 作者本人 sales1 修改自己的跟进记录成功
        mvc.perform(put("/admin-api/activity/follow-up/update")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "content": "与德方工程师确认光模块波长参数（已补充规格书）"}
                                """.formatted(followUpId)))
                .andExpect(status().isOk());

        // 5. 待办任务生命周期、逾期提醒与数据权限隔离验证
        Instant overdueDueTime = nowDb.minusSeconds(7_200);
        String overdueTaskJson = mvc.perform(post("/admin-api/activity/task/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "寄送光模块测试样机",
                                  "content": "DHL 寄往慕尼黑实验室",
                                  "taskType": "SAMPLE",
                                  "priority": 4,
                                  "dueTime": "%s",
                                  "customerId": "%d"
                                }
                                """.formatted(overdueDueTime.toString(), cust1)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long overdueTaskId = Long.parseLong(JsonPath.read(overdueTaskJson, "$.id"));

        // sales1 查询 OVERDUE_TASK 提醒为 1；sales2（SELF 数据范围）在任务分页中看不到 sales1 的任务，而主管 manager 可看到全部 2 条任务
        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.OVERDUE_TASK").value(1));

        mvc.perform(get("/admin-api/activity/task/page")
                        .header("Authorization", "Bearer " + sales2.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));

        mvc.perform(get("/admin-api/activity/task/page")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("sceneType", "SUBORDINATE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2));

        // sales1 完成逾期任务 overdueTaskId，重复完成报 1004002002
        mvc.perform(put("/admin-api/activity/task/complete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(overdueTaskId)))
                .andExpect(status().isOk());

        mvc.perform(put("/admin-api/activity/task/complete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(overdueTaskId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ActivityErrorCodes.TASK_ALREADY_COMPLETED.code()));

        // 6. 客户转移勾选 cascadeBizTypes = ["activity"]：
        // cust1 名下未完成的待办任务自动转交给新负责人 sales2，而已完成的 overdueTaskId 保留原执行人 sales1 不变
        mvc.perform(post("/admin-api/customer/transfer")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerIds": ["%d"],
                                  "targetOwnerUserId": "%d",
                                  "oldOwnerPermissionStrategy": "READ_ONLY",
                                  "cascadeBizTypes": ["activity"],
                                  "reason": "客户与未完成待办一并交接"
                                }
                                """.formatted(cust1, sales2.id())))
                .andExpect(status().isOk());

        mvc.perform(get("/admin-api/activity/task/page")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("sceneType", "OWNED_BY_ME"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].status").value(0))
                .andExpect(jsonPath("$.list[0].assigneeUserId").value(Long.toString(sales2.id())));

        mvc.perform(get("/admin-api/activity/task/get")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(overdueTaskId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(1))
                .andExpect(jsonPath("$.assigneeUserId").value(Long.toString(sales1.id())));

        // 7. 主管合并客户与 ActivityApi 线索转化跟进迁移：
        // 新建较晚的重复客户 custDup 并附带 1 条跟进记录与 1 条待办任务，合并入 cust1 后全部归并到 cust1 名下
        long custDup = createCustomerByAdmin("Bavaria Photonics Branch", sales2.id());
        mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "customer",
                                  "bizId": "%d",
                                  "followUpWay": "PHONE",
                                  "content": "分部电话确认合并意向"
                                }
                                """.formatted(custDup)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/customer/merge")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"sourceCustomerId": "%d", "targetCustomerId": "%d"}
                                """.formatted(custDup, cust1)))
                .andExpect(status().isOk());

        // 再创建一条真实线索（bizType = "lead"），在转化为客户 cust1 时迁移线索阶段跟进记录
        String leadBody = mvc.perform(post("/admin-api/lead/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Bavaria Photonics Lead",
                                  "source": "EXHIBITION"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long leadForMigrate = Long.parseLong(JsonPath.read(leadBody, "$.id"));

        mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "lead",
                                  "bizId": "%d",
                                  "followUpWay": "EXHIBITION",
                                  "content": "慕尼黑光电展现场首次接洽名片"
                                }
                                """.formatted(leadForMigrate)))
                .andExpect(status().isOk());

        int migrated = activityApi.migrateFollowUps("lead", leadForMigrate, "customer", cust1, cust1);
        assertThat(migrated).isEqualTo(1);

        // 此时 cust1 名下共汇聚了 4 条完整跟进时间轴（sales1 首条 + sales2 协作补充 + custDup 合并归并 + lead 转化迁移）
        mvc.perform(get("/admin-api/activity/follow-up/page")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("customerId", Long.toString(cust1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(4));

        assertThat(activityApi.listFollowUpsByBiz("customer", cust1)).hasSize(4);
        assertThat(activityApi.countFollowUpsByOwner(sales2.id(), null, null)).isEqualTo(3L);
    }

    @Test
    void productCategoryTreePriceTiersCostIsolationAndPriceEvaluationWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_product_price_tier");
        jdbcTemplate.update("DELETE FROM crm_product");
        jdbcTemplate.update("DELETE FROM crm_product_category");

        // 1. 验证 V17 迁移菜单与按钮权限种子（id = 58..67）
        Integer v17Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 58 AND 67 AND deleted_millis = 0",
                Integer.class);
        assertThat(v17Menus).isEqualTo(10);

        long prodDept = createDept("产品中心事业部", 100L);
        StaffAccount manager = createStaff("prod_mgr", "产品主管", prodDept, List.of(2L));
        StaffAccount sales = createStaff("prod_sales", "产品业务员", prodDept, List.of(3L));
        StaffAccount finance = createStaff("prod_fin", "产品财务", prodDept, List.of(5L));

        // 2. 创建两级产品分类树：新能源大类（绑定产品线默认负责人 sales） -> 单晶光伏板子类（未单独绑定负责人，自动继承父分类负责人）
        String rootCatJson = mvc.perform(post("/admin-api/product/category/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "0",
                                  "name": "新能源产品线",
                                  "code": "new-energy",
                                  "ownerUserId": "%d",
                                  "sort": 1
                                }
                                """.formatted(sales.id())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long rootCatId = Long.parseLong(JsonPath.read(rootCatJson, "$.id"));

        String childCatJson = mvc.perform(post("/admin-api/product/category/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "%d",
                                  "name": "单晶光伏组件",
                                  "code": "mono-solar",
                                  "sort": 1
                                }
                                """.formatted(rootCatId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long childCatId = Long.parseLong(JsonPath.read(childCatJson, "$.id"));

        mvc.perform(get("/admin-api/product/category/tree")
                        .header("Authorization", "Bearer " + sales.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("NEW-ENERGY"))
                .andExpect(jsonPath("$[0].ownerUserName").value("产品业务员"))
                .andExpect(jsonPath("$[0].children[0].code").value("MONO-SOLAR"));

        // 验证 ProductApi.resolveCategoryOwnerUserId 沿父分类链向上回溯产品线默认负责人
        assertThat(productApi.resolveCategoryOwnerUserId(childCatId)).contains(sales.id());

        // 存在子分类时禁止直接删除父分类（1005001006）
        mvc.perform(delete("/admin-api/product/category/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(rootCatId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ProductErrorCodes.CATEGORY_HAS_CHILDREN.code()));

        // 3. 主管创建带三级价格与两档数量阶梯的外贸产品
        String prodJson = mvc.perform(post("/admin-api/product/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "sku": "sp-550w-pro",
                                  "name": "550W 双玻单晶光伏板",
                                  "nameEn": "550W Bifacial Mono Solar Panel",
                                  "categoryId": "%d",
                                  "unit": "pcs",
                                  "moq": 50,
                                  "spec": "2278x1134x30mm",
                                  "hsCode": "8541430000",
                                  "currency": "usd",
                                  "basePrice": 70.00,
                                  "floorPrice": 60.00,
                                  "costPrice": 52.50,
                                  "priceTiers": [
                                    {"minQuantity": 50, "maxQuantity": 199, "unitPrice": 66.00},
                                    {"minQuantity": 200, "maxQuantity": null, "unitPrice": 62.00}
                                  ]
                                }
                                """.formatted(childCatId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long productId = Long.parseLong(JsonPath.read(prodJson, "$.id"));

        // 分类下存在关联产品时禁止删除该子分类（1005001007）
        mvc.perform(delete("/admin-api/product/category/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(childCatId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ProductErrorCodes.CATEGORY_HAS_PRODUCTS.code()));

        // 4. 底价与成本价角色权限隔离验证（对齐业务规则手册 §4）：
        // - 财务（FINANCE）与主管（SALES_MANAGER）拥有 product:price:view-cost，查看详情与分页列表均返回 floorPrice 与 costPrice
        // - 业务员（SALES）无 product:price:view-cost，查看详情与分页列表时 floorPrice 与 costPrice 固定隐藏为 null，但仍可看 basePrice 与阶梯价
        mvc.perform(get("/admin-api/product/get")
                        .header("Authorization", "Bearer " + finance.token())
                        .param("id", Long.toString(productId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SP-550W-PRO"))
                .andExpect(jsonPath("$.basePrice").value(70.0))
                .andExpect(jsonPath("$.floorPrice").value(60.0))
                .andExpect(jsonPath("$.costPrice").value(52.5))
                .andExpect(jsonPath("$.priceTiers.length()").value(2));

        mvc.perform(get("/admin-api/product/get")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(productId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SP-550W-PRO"))
                .andExpect(jsonPath("$.basePrice").value(70.0))
                .andExpect(jsonPath("$.floorPrice").doesNotExist())
                .andExpect(jsonPath("$.costPrice").doesNotExist())
                .andExpect(jsonPath("$.priceTiers.length()").value(2));

        // 按父分类 rootCatId 分页查询产品时，自动包含其子分类 childCatId 下的产品
        mvc.perform(get("/admin-api/product/page")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("categoryId", Long.toString(rootCatId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].id").value(Long.toString(productId)))
                .andExpect(jsonPath("$.list[0].floorPrice").doesNotExist());

        // 5. 业务员调用报价单价试算接口 /admin-api/product/evaluate-price：
        // 在不暴露底价具体金额的前提下，判断阶梯建议单价、是否低于 MOQ、是否低于底价
        mvc.perform(post("/admin-api/product/evaluate-price")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "productId": "%d",
                                  "quantity": 100,
                                  "quotedUnitPrice": 59.50
                                }
                                """.formatted(productId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.belowMoq").value(false))
                .andExpect(jsonPath("$.recommendedUnitPrice").value(66.0))
                .andExpect(jsonPath("$.belowFloorPrice").value(true));

        assertThat(productApi.getProductBySku("sp-550w-pro")).isPresent();
    }

    @Test
    void leadLifecycleFollowUpAutoTransitionDisqualifyReopenAndTransformWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_lead");
        jdbcTemplate.update("DELETE FROM crm_follow_up");
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");

        // 1. 验证 V19 迁移菜单与按钮权限种子（id = 68..75）
        Integer v19Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 68 AND 75 AND deleted_millis = 0",
                Integer.class);
        assertThat(v19Menus).isEqualTo(8);

        long salesDept = createDept("北欧获客事业部", 100L);
        StaffAccount manager = createStaff("lead_mgr", "北欧主管", salesDept, List.of(2L));
        StaffAccount sales = createStaff("lead_sales", "北欧业务员", salesDept, List.of(3L));

        // 2. 业务员新建一条外贸线索（初始状态 status = 0 未跟进）
        String createLeadJson = mvc.perform(post("/admin-api/lead/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Nordic Green Energy ApS",
                                  "contactName": "Lars Jensen",
                                  "contactTitle": "Purchasing Manager",
                                  "email": "Lars.Jensen@NordicGreen.dk",
                                  "mobile": "+45 33112233",
                                  "website": "https://nordicgreen.dk",
                                  "countryCode": "dk",
                                  "source": "EXHIBITION",
                                  "productIntent": "550W 单晶光伏组件首单 1000 件"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long leadId = Long.parseLong(JsonPath.read(createLeadJson, "$.id"));

        mvc.perform(get("/admin-api/lead/get")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(0))
                .andExpect(jsonPath("$.email").value("lars.jensen@nordicgreen.dk"))
                .andExpect(jsonPath("$.countryCode").value("DK"))
                .andExpect(jsonPath("$.ownerUserName").value("北欧业务员"));

        // 3. 业务员对该线索新增第一条跟进记录（bizType = "lead"） -> 同事务自动推进线索状态由 0（未跟进）变为 1（跟进中）
        // 下次联系时间必须晚于跟进时刻：取数据库当前 UTC 时间的次日同一时刻，不写死日期，避免用例随时间推移失效
        String leadNextContactTime = jdbcTemplate.queryForObject(
                "SELECT DATE_FORMAT(DATE_ADD(UTC_TIMESTAMP(), INTERVAL 1 DAY), '%Y-%m-%dT%H:%i:%sZ')", String.class);
        mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "lead",
                                  "bizId": "%d",
                                  "followUpWay": "EMAIL",
                                  "content": "发送产品目录与阶梯报价表，客户反馈下周确认样品订单",
                                  "nextContactTime": "%s"
                                }
                                """.formatted(leadId, leadNextContactTime)))
                .andExpect(status().isOk());

        mvc.perform(get("/admin-api/lead/get")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(1))
                .andExpect(jsonPath("$.contactLastTime").isNotEmpty())
                .andExpect(jsonPath("$.contactNextTime").value(leadNextContactTime));

        // 4. 标记无效（必填无效原因）与主管恢复权限验证：
        // 普通业务员可标记无效，但无 lead:lead:reopen 权限（返回 403），由主管恢复后回到“跟进中（1）”
        mvc.perform(post("/admin-api/lead/disqualify")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "disqualifyReason": "暂时搁置采购计划"}
                                """.formatted(leadId)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/lead/reopen")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(leadId)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/admin-api/lead/reopen")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(leadId)))
                .andExpect(status().isOk());

        // 5. 一键转化为私海客户与主联系人，并自动将线索阶段跟进记录迁移至新客户名下
        String transformJson = mvc.perform(post("/admin-api/lead/transform")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "leadId": "%d",
                                  "level": "B",
                                  "stage": "INQUIRY",
                                  "tags": "北欧,光伏"
                                }
                                """.formatted(leadId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.migratedFollowUpCount").value(1))
                .andReturn().getResponse().getContentAsString();
        long newCustomerId = Long.parseLong(JsonPath.read(transformJson, "$.customerId"));

        // 验证转化后的客户、主联系人与迁移过来的跟进记录
        assertThat(customerApi.getCustomer(newCustomerId)).isPresent();
        assertThat(contactApi.getContactsByCustomerId(newCustomerId))
                .singleElement()
                .satisfies(c -> {
                    assertThat(c.name()).isEqualTo("Lars Jensen");
                    assertThat(c.email()).isEqualTo("lars.jensen@nordicgreen.dk");
                    assertThat(c.primaryContact()).isTrue();
                });
        assertThat(activityApi.listFollowUpsByBiz("customer", newCustomerId)).hasSize(1);

        // 已转化的线索不可再次转化（1006001002），也不可删除
        mvc.perform(post("/admin-api/lead/transform")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"leadId": "%d"}
                                """.formatted(leadId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(LeadErrorCodes.LEAD_ALREADY_TRANSFORMED.code()));

        assertThat(leadApi.getLead(leadId))
                .isPresent()
                .get()
                .satisfies(dto -> {
                    assertThat(dto.status()).isEqualTo(2);
                    assertThat(dto.customerId()).isEqualTo(newCustomerId);
                });
    }

    @Test
    void inquiryClassificationAutoAssignPendingPoolClaimFirstReplySlaReminderAndLeadConversionWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_inquiry");
        jdbcTemplate.update("DELETE FROM crm_lead");
        jdbcTemplate.update("DELETE FROM crm_product_price_tier");
        jdbcTemplate.update("DELETE FROM crm_product");
        jdbcTemplate.update("DELETE FROM crm_product_category");
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");

        // 1. 验证 V21 迁移菜单与按钮权限种子（id = 76..86）
        Integer v21Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 76 AND 86 AND deleted_millis = 0",
                Integer.class);
        assertThat(v21Menus).isEqualTo(11);

        long inqDept = createDept("欧洲询盘事业部", 100L);
        StaffAccount manager = createStaff("inq_mgr", "询盘主管", inqDept, List.of(2L));
        StaffAccount sales1 = createStaff("inq_sales1", "老客负责人", inqDept, List.of(3L));
        StaffAccount sales2 = createStaff("inq_sales2", "产品线负责人", inqDept, List.of(3L));

        // 准备老客户（归属 sales1，网址 https://iberiasolar.es）与产品分类（默认负责人 sales2）
        String custBody = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Iberia Solar S.L.",
                                  "website": "https://iberiasolar.es",
                                  "countryCode": "ES"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long oldCustId = Long.parseLong(JsonPath.read(custBody, "$.id"));
        assertThat(oldCustId).isPositive();

        String catBody = mvc.perform(post("/admin-api/product/category/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "parentId": "0",
                                  "name": "户用储能电池",
                                  "code": "HOME-BESS",
                                  "ownerUserId": "%d",
                                  "sort": 1
                                }
                                """.formatted(sales2.id())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long categoryId = Long.parseLong(JsonPath.read(catBody, "$.id"));

        // 2. 自动分配规则 1（老客优先）：独立站表单询盘同时命中老客户网址 iberiasolar.es 与产品分类 categoryId -> 优先分给老客负责人 sales1
        String inq1Json = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "WEBSITE_FORM",
                                  "subject": "Repeat inquiry for 10kWh Battery",
                                  "content": "We want to order 200 units of 10kWh home battery",
                                  "companyName": "Iberia Solar S.L.",
                                  "contactName": "Mateo",
                                  "email": "mateo@iberiasolar.es",
                                  "website": "https://iberiasolar.es",
                                  "countryCode": "ES",
                                  "productCategoryId": "%d",
                                  "expectedQuantity": 200
                                }
                                """.formatted(categoryId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long inq1Id = Long.parseLong(JsonPath.read(inq1Json, "$.id"));

        mvc.perform(get("/admin-api/inquiry/get")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(inq1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grade").value("A"))
                .andExpect(jsonPath("$.status").value(3))
                .andExpect(jsonPath("$.ownerUserId").value(Long.toString(sales1.id())))
                .andExpect(jsonPath("$.assignRule").value("OLD_CUSTOMER"));

        // 3. 自动分配规则 2（按产品线）：新买家邮件询盘携带产品分类 categoryId -> 自动分给产品线负责人 sales2
        String inq2Json = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "EMAIL",
                                  "subject": "Inquiry for Home BESS",
                                  "content": "Please quote 50 sets of home energy storage system",
                                  "companyName": "Alpine Power GmbH",
                                  "email": "info@alpinepower.at",
                                  "countryCode": "AT",
                                  "productCategoryId": "%d",
                                  "expectedQuantity": 50
                                }
                                """.formatted(categoryId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long inq2Id = Long.parseLong(JsonPath.read(inq2Json, "$.id"));

        mvc.perform(get("/admin-api/inquiry/get")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("id", Long.toString(inq2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(3))
                .andExpect(jsonPath("$.ownerUserId").value(Long.toString(sales2.id())))
                .andExpect(jsonPath("$.assignRule").value("PRODUCT_LINE"));

        // 4. 待领询盘抢单池与原子防重：未命中老客且未带产品线的平台询盘进入待分配池（status = 2）
        String inq3Json = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "PLATFORM",
                                  "subject": "Looking for reliable solar partner",
                                  "content": "Please send your catalog",
                                  "contactName": "David",
                                  "email": "david@newbuyer.co.uk"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long inq3Id = Long.parseLong(JsonPath.read(inq3Json, "$.id"));

        mvc.perform(get("/admin-api/inquiry/page")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("pendingPool", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].id").value(Long.toString(inq3Id)));

        // sales1 抢单成功，sales2 再次抢同一条询盘被拒绝（1007001004）
        mvc.perform(post("/admin-api/inquiry/claim")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(inq3Id)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/inquiry/claim")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(inq3Id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(InquiryErrorCodes.INQUIRY_NOT_PENDING_CANNOT_CLAIM.code()));

        // 5. 首次回复 SLA 预警接入统一提醒中心（INQUIRY_SLA_WARNING）与登记首次回复消除预警
        jdbcTemplate.update(
                "UPDATE crm_inquiry SET sla_deadline_time = DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 1 HOUR) WHERE id = ?",
                inq3Id);

        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.INQUIRY_SLA_WARNING").value(1));

        mvc.perform(post("/admin-api/inquiry/reply")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(inq3Id)))
                .andExpect(status().isOk());

        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.INQUIRY_SLA_WARNING").value(0));

        // 6. 一键将询盘转化为线索（调用 LeadApi#createLead）及主管解除误转关联
        String convJson = mvc.perform(post("/admin-api/inquiry/convert-to-lead")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(inq3Id)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long convertedLeadId = Long.parseLong(JsonPath.read(convJson, "$.leadId"));
        assertThat(leadApi.getLead(convertedLeadId)).isPresent();
        assertThat(inquiryApi.getInquiry(inq3Id)).get().extracting(dto -> dto.status()).isEqualTo(5);

        // 普通业务员无 inquiry:inquiry:unlink 权限（403），主管可执行解除关联回退到已回复（status = 4）
        mvc.perform(post("/admin-api/inquiry/unlink")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(inq3Id)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/admin-api/inquiry/unlink")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(inq3Id)))
                .andExpect(status().isOk());

        assertThat(inquiryApi.getInquiry(inq3Id)).get().extracting(dto -> dto.status()).isEqualTo(4);
    }

    @Test
    void opportunityPipelineItemsStageWinRateStagnantReminderAndCustomerHandoverWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_opportunity_item");
        jdbcTemplate.update("DELETE FROM crm_opportunity");
        jdbcTemplate.update("DELETE FROM crm_follow_up");
        jdbcTemplate.update("DELETE FROM crm_product_price_tier");
        jdbcTemplate.update("DELETE FROM crm_product");
        jdbcTemplate.update("DELETE FROM crm_product_category");
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");

        // 1. 验证 V23 迁移菜单与按钮权限种子（id = 87..93）
        Integer v23Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 87 AND 93 AND deleted_millis = 0",
                Integer.class);
        assertThat(v23Menus).isEqualTo(7);

        long oppDept = createDept("西欧大客户事业部", 100L);
        StaffAccount manager = createStaff("opp_mgr", "大客户主管", oppDept, List.of(2L));
        StaffAccount sales1 = createStaff("opp_sales1", "大客户业务一", oppDept, List.of(3L));
        StaffAccount sales2 = createStaff("opp_sales2", "大客户业务二", oppDept, List.of(3L));

        // 2. 准备产品分类、带阶梯价的外贸产品（200+ 件阶梯单价 62.00）以及私海客户与联系人
        String catJson = mvc.perform(post("/admin-api/product/category/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"parentId": "0", "name": "工商业光伏组件", "code": "COMM-SOLAR", "sort": 1}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long catId = Long.parseLong(JsonPath.read(catJson, "$.id"));

        String prodJson = mvc.perform(post("/admin-api/product/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "sku": "CS-600W",
                                  "name": "600W 工商业光伏板",
                                  "categoryId": "%d",
                                  "unit": "PCS",
                                  "moq": 50,
                                  "currency": "USD",
                                  "basePrice": 70.00,
                                  "floorPrice": 60.00,
                                  "costPrice": 50.00,
                                  "priceTiers": [
                                    {"minQuantity": 50, "maxQuantity": 199, "unitPrice": 66.00},
                                    {"minQuantity": 200, "maxQuantity": null, "unitPrice": 62.00}
                                  ]
                                }
                                """.formatted(catId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long productId = Long.parseLong(JsonPath.read(prodJson, "$.id"));

        String custJson = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "SunPower Benelux B.V.",
                                  "website": "https://sunpower-benelux.nl",
                                  "countryCode": "NL",
                                  "initialContact": {
                                    "name": "Pieter Jansen",
                                    "email": "pieter@sunpower-benelux.nl"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long customerId = Long.parseLong(JsonPath.read(custJson, "$.id"));
        long contactId = contactApi.getContactsByCustomerId(customerId).getFirst().id();

        // 3. sales1 新建商机并附带 200 件产品明细 -> 自动取 200 件阶梯价 62.00，汇总预计金额 12400.00，默认阶段 REQUIREMENT_CONFIRM（赢率 10%，加权金额 1240.00）
        String oppJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "荷兰阿姆斯特丹 120kW 屋顶光伏项目",
                                  "customerId": "%d",
                                  "contactId": "%d",
                                  "currency": "USD",
                                  "expectedCloseDate": "2026-12-30",
                                  "items": [
                                    {"productId": "%d", "quantity": 200}
                                  ]
                                }
                                """.formatted(customerId, contactId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long oppId = Long.parseLong(JsonPath.read(oppJson, "$.id"));

        mvc.perform(get("/admin-api/opportunity/get")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(oppId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stage").value("REQUIREMENT_CONFIRM"))
                .andExpect(jsonPath("$.winRate").value(10))
                .andExpect(jsonPath("$.expectedAmount").value(12400.0))
                .andExpect(jsonPath("$.weightedAmount").value(1240.0))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].unitPrice").value(62.0));

        // 4. 阶段推进、输单必填原因与主管重开校验
        mvc.perform(post("/admin-api/opportunity/advance-stage")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "targetStage": "QUOTED"}
                                """.formatted(oppId)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/opportunity/advance-stage")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "targetStage": "LOST"}
                                """.formatted(oppId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OpportunityErrorCodes.OPPORTUNITY_LOSE_REASON_REQUIRED.code()));

        mvc.perform(post("/admin-api/opportunity/advance-stage")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "targetStage": "LOST", "loseReason": "客户临时调整年度预算"}
                                """.formatted(oppId)))
                .andExpect(status().isOk());

        // 结束后不可继续推进阶段（1008001003）；普通业务员无重开权限（403），由主管重开恢复至 REQUIREMENT_CONFIRM
        mvc.perform(post("/admin-api/opportunity/advance-stage")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "targetStage": "NEGOTIATION"}
                                """.formatted(oppId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OpportunityErrorCodes.OPPORTUNITY_END_STAGE_IMMUTABLE.code()));

        mvc.perform(post("/admin-api/opportunity/reopen")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(oppId)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/admin-api/opportunity/reopen")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(oppId)))
                .andExpect(status().isOk());

        // 5. 商机超过 14 天无活动触发提醒中心 OPPORTUNITY_STAGNANT，对商机写跟进后自动刷新 last_activity_time 并消除停滞提醒
        jdbcTemplate.update(
                "UPDATE crm_opportunity SET last_activity_time = DATE_SUB(UTC_TIMESTAMP(3), INTERVAL 15 DAY) WHERE id = ?",
                oppId);

        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.OPPORTUNITY_STAGNANT").value(1));

        mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "opportunity",
                                  "bizId": "%d",
                                  "customerId": "%d",
                                  "followUpWay": "MEETING",
                                  "content": "与客户视频会议重新确认 Q1 供货计划"
                                }
                                """.formatted(oppId, customerId)))
                .andExpect(status().isOk());

        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales1.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.OPPORTUNITY_STAGNANT").value(0));

        // 6. 客户转移勾选 "opportunity" 时，同事务级联移交该客户下的进行中商机给新负责人 sales2
        mvc.perform(post("/admin-api/customer/transfer")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerIds": ["%d"],
                                  "targetOwnerUserId": "%d",
                                  "oldOwnerPermissionStrategy": "REMOVE",
                                  "cascadeBizTypes": ["opportunity"]
                                }
                                """.formatted(customerId, sales2.id())))
                .andExpect(status().isOk());

        assertThat(opportunityApi.getOpportunity(oppId))
                .isPresent()
                .get()
                .satisfies(dto -> assertThat(dto.ownerUserId()).isEqualTo(sales2.id()));
    }

    @Test
    void quotationTierPricingFloorPriceApprovalRejectReopenExpiringReminderAndPiConversionWorkInRealDatabase() throws Exception {
        jdbcTemplate.update("DELETE FROM crm_quotation_item");
        jdbcTemplate.update("DELETE FROM crm_quotation");
        jdbcTemplate.update("DELETE FROM crm_opportunity_item");
        jdbcTemplate.update("DELETE FROM crm_opportunity");
        jdbcTemplate.update("DELETE FROM crm_product_price_tier");
        jdbcTemplate.update("DELETE FROM crm_product");
        jdbcTemplate.update("DELETE FROM crm_product_category");
        jdbcTemplate.update("DELETE FROM crm_contact");
        jdbcTemplate.update("DELETE FROM crm_customer");

        // 1. 验证 V25 迁移菜单与按钮权限种子（id = 94..102）
        Integer v25Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 94 AND 102 AND deleted_millis = 0",
                Integer.class);
        assertThat(v25Menus).isEqualTo(9);

        long quoteDept = createDept("地中海报价事业部", 100L);
        StaffAccount manager = createStaff("qt_mgr", "报价主管", quoteDept, List.of(2L));
        StaffAccount sales = createStaff("qt_sales", "报价业务员", quoteDept, List.of(3L));

        // 2. 准备产品（基准价 70.00，底价 60.00，成本价 50.00；200+ 件阶梯价 62.00）、私海客户与商机
        String catJson = mvc.perform(post("/admin-api/product/category/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"parentId": "0", "name": "储能逆变器", "code": "HYBRID-INV", "sort": 1}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long catId = Long.parseLong(JsonPath.read(catJson, "$.id"));

        String prodJson = mvc.perform(post("/admin-api/product/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "sku": "INV-5KW-EU",
                                  "name": "5kW 欧洲标准混合逆变器",
                                  "categoryId": "%d",
                                  "unit": "SET",
                                  "moq": 20,
                                  "currency": "USD",
                                  "basePrice": 70.00,
                                  "floorPrice": 60.00,
                                  "costPrice": 50.00,
                                  "priceTiers": [
                                    {"minQuantity": 20, "maxQuantity": 199, "unitPrice": 66.00},
                                    {"minQuantity": 200, "maxQuantity": null, "unitPrice": 62.00}
                                  ]
                                }
                                """.formatted(catId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long productId = Long.parseLong(JsonPath.read(prodJson, "$.id"));

        String custJson = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Mediterranean Solar S.p.A.",
                                  "website": "https://medsolar.it",
                                  "countryCode": "IT",
                                  "initialContact": {
                                    "name": "Marco Rossi",
                                    "email": "marco@medsolar.it"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long customerId = Long.parseLong(JsonPath.read(custJson, "$.id"));
        long contactId = contactApi.getContactsByCustomerId(customerId).getFirst().id();

        String oppJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "意大利米兰 200 台逆变器采购商机",
                                  "customerId": "%d",
                                  "contactId": "%d"
                                }
                                """.formatted(customerId, contactId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long oppId = Long.parseLong(JsonPath.read(oppJson, "$.id"));

        // 3. 场景一：正常按 200 台阶梯价（62.00 >= 底价 60.00）新建报价单 -> approvalRequired = false，提交后直接免审进入已批准（status = 2）
        String q1Json = mvc.perform(post("/admin-api/quotation/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quoteNo": "qt-it-2026-01",
                                  "customerId": "%d",
                                  "opportunityId": "%d",
                                  "contactId": "%d",
                                  "currency": "USD",
                                  "exchangeRate": 7.190000,
                                  "incoterm": "CIF",
                                  "freightAmount": 300.00,
                                  "insuranceAmount": 50.00,
                                  "items": [
                                    {"productId": "%d", "quantity": 200}
                                  ]
                                }
                                """.formatted(customerId, oppId, contactId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long q1Id = Long.parseLong(JsonPath.read(q1Json, "$.id"));

        mvc.perform(post("/admin-api/quotation/submit")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q1Id)))
                .andExpect(status().isOk());

        mvc.perform(get("/admin-api/quotation/get")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(q1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quoteNo").value("QT-IT-2026-01"))
                .andExpect(jsonPath("$.approvalRequired").value(false))
                .andExpect(jsonPath("$.status").value(2))
                .andExpect(jsonPath("$.itemsTotalAmount").value(12400.0))
                .andExpect(jsonPath("$.totalAmount").value(12750.0));

        // 4. 场景二：业务员拟报单价 58.00（低于底价 60.00） -> approvalRequired = true，提交后进入待审批（status = 1）
        String q2Json = mvc.perform(post("/admin-api/quotation/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quoteNo": "qt-it-2026-02",
                                  "customerId": "%d",
                                  "opportunityId": "%d",
                                  "contactId": "%d",
                                  "currency": "USD",
                                  "exchangeRate": 7.190000,
                                  "incoterm": "FOB",
                                  "items": [
                                    {"productId": "%d", "quantity": 100, "unitPrice": 58.00}
                                  ]
                                }
                                """.formatted(customerId, oppId, contactId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long q2Id = Long.parseLong(JsonPath.read(q2Json, "$.id"));

        mvc.perform(post("/admin-api/quotation/submit")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isOk());

        mvc.perform(get("/admin-api/quotation/get")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(q2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.approvalRequired").value(true))
                .andExpect(jsonPath("$.status").value(1))
                .andExpect(jsonPath("$.items[0].belowFloorPrice").value(true));

        // 待审批状态禁止直接发送或转 PI；普通业务员无审批权限（403）
        mvc.perform(post("/admin-api/quotation/send")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(
                        QuotationErrorCodes.QUOTATION_NOT_APPROVED_CANNOT_SEND_OR_CONFIRM.code()));

        mvc.perform(post("/admin-api/quotation/approve")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isForbidden());

        // 主管先驳回（status = 3），业务员修改价格并重新提交，主管审批通过（status = 2）
        mvc.perform(post("/admin-api/quotation/reject")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "rejectReason": "请补充年度框架协议说明"}
                                """.formatted(q2Id)))
                .andExpect(status().isOk());

        mvc.perform(put("/admin-api/quotation/update")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "%d",
                                  "opportunityId": "%d",
                                  "contactId": "%d",
                                  "incoterm": "FOB",
                                  "remark": "已附客户年度 1000 台框架承诺函",
                                  "items": [
                                    {"productId": "%d", "quantity": 100, "unitPrice": 58.50}
                                  ]
                                }
                                """.formatted(q2Id, oppId, contactId, productId)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/quotation/submit")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/quotation/approve")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isOk());

        // 5. 有效期不足 7 天时触发提醒中心 QUOTATION_EXPIRING；转形式发票（PI）后锁定为 status = 6
        jdbcTemplate.update(
                "UPDATE crm_quotation SET valid_until = DATE_ADD(UTC_DATE(), INTERVAL 2 DAY) WHERE id = ?",
                q2Id);

        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.QUOTATION_EXPIRING").value(1));

        mvc.perform(post("/admin-api/quotation/send")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/quotation/confirm")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/quotation/convert-to-pi")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d"}
                                """.formatted(q2Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.piNo").value("PI-QT-IT-2026-02"));

        assertThat(quotationApi.getQuotation(q2Id))
                .isPresent()
                .get()
                .satisfies(dto -> {
                    assertThat(dto.status()).isEqualTo(6);
                    assertThat(dto.piNo()).isEqualTo("PI-QT-IT-2026-02");
                    assertThat(dto.exchangeRate()).isEqualByComparingTo("7.190000");
                });
    }

    @Test
    void customerDeleteIsBlockedWhileOtherOwnersStillReferenceTheCustomer() throws Exception {
        clearReferencingDocuments();
        long guardDept = createDept("客户删除保护事业部", 100L);
        StaffAccount manager = createStaff("guard_cust_mgr", "客户删除保护主管", guardDept, List.of(2L));
        StaffAccount sales1 = createStaff("guard_cust_s1", "客户删除保护业务一", guardDept, List.of(3L));
        StaffAccount sales2 = createStaff("guard_cust_s2", "客户删除保护业务二", guardDept, List.of(3L));
        long productId = createPlainProduct(manager.token());
        int referenced = CustomerErrorCodes.CUSTOMER_REFERENCED_BY_BIZ.code();

        // 1. 商机：客户归 sales1，商机归 sales2。业务员的数据范围是“仅本人”，
        //    保护查询必须越过行级范围才看得到 sales2 名下的这条商机
        long opportunityCustomerId = createCustomerByAdmin("Guard Customer With Opportunity", sales1.id());
        String opportunityJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name": "他人名下的商机", "customerId": "%d"}
                                """.formatted(opportunityCustomerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long otherOwnersOpportunityId = Long.parseLong(JsonPath.read(opportunityJson, "$.id"));

        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(opportunityCustomerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        // 引用解除后恢复可删，确认保护不会误拦
        mvc.perform(delete("/admin-api/opportunity/delete")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("id", Long.toString(otherOwnersOpportunityId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(opportunityCustomerId)))
                .andExpect(status().isOk());

        // 2. 报价单：客户归 sales1，报价单归 sales2
        long quotationCustomerId = createCustomerByAdmin("Guard Customer With Quotation", sales1.id());
        String quotationJson = mvc.perform(post("/admin-api/quotation/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quoteNo": "guard-qt-customer",
                                  "customerId": "%d",
                                  "items": [{"productId": "%d", "quantity": 5}]
                                }
                                """.formatted(quotationCustomerId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long otherOwnersQuotationId = Long.parseLong(JsonPath.read(quotationJson, "$.id"));

        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(quotationCustomerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        mvc.perform(delete("/admin-api/quotation/delete")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("id", Long.toString(otherOwnersQuotationId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(quotationCustomerId)))
                .andExpect(status().isOk());

        // 3. 询盘：sales2 的询盘关联到 sales1 的客户
        long inquiryCustomerId = createCustomerByAdmin("Guard Customer With Inquiry", sales1.id());
        String inquiryJson = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "MANUAL",
                                  "subject": "他人名下的询盘",
                                  "content": "Please send your latest catalog",
                                  "email": "guard-inquiry@buyer.example"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long otherOwnersInquiryId = Long.parseLong(JsonPath.read(inquiryJson, "$.id"));
        mvc.perform(post("/admin-api/inquiry/link-customer")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "customerId": "%d"}
                                """.formatted(otherOwnersInquiryId, inquiryCustomerId)))
                .andExpect(status().isOk());

        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(inquiryCustomerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        // 4. 线索：sales2 的线索转化为客户后，把客户转给 sales1，线索仍留在 sales2 名下
        String leadJson = mvc.perform(post("/admin-api/lead/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name": "Guard Lead To Transform", "source": "EXHIBITION"}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long leadId = Long.parseLong(JsonPath.read(leadJson, "$.id"));
        String transformJson = mvc.perform(post("/admin-api/lead/transform")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"leadId": "%d"}
                                """.formatted(leadId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long leadCustomerId = Long.parseLong(JsonPath.read(transformJson, "$.customerId"));
        mvc.perform(post("/admin-api/customer/transfer")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"customerIds": ["%d"], "targetOwnerUserId": "%d", "cascadeBizTypes": []}
                                """.formatted(leadCustomerId, sales1.id())))
                .andExpect(status().isOk());

        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(leadCustomerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        // 5. 跟进记录与待办任务：先被跟进记录拦住，删掉跟进后仍被它派生的待办拦住，待办也清掉后才可删
        long activityCustomerId = createCustomerByAdmin("Guard Customer With Activity", sales1.id());
        String followUpJson = mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "customer",
                                  "bizId": "%d",
                                  "customerId": "%d",
                                  "followUpWay": "PHONE",
                                  "content": "电话确认采购计划",
                                  "nextContactTime": "2026-12-20T09:00:00Z",
                                  "createNextTask": true
                                }
                                """.formatted(activityCustomerId, activityCustomerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long followUpId = Long.parseLong(JsonPath.read(followUpJson, "$.id"));
        long derivedTaskId = jdbcTemplate.queryForObject(
                "SELECT id FROM crm_activity_task WHERE customer_id = ? AND deleted_millis = 0",
                Long.class, activityCustomerId);

        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(activityCustomerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        mvc.perform(delete("/admin-api/activity/follow-up/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(followUpId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(activityCustomerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        mvc.perform(delete("/admin-api/activity/task/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(derivedTaskId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(activityCustomerId)))
                .andExpect(status().isOk());
    }

    @Test
    void productDeleteIsBlockedWhileOpportunityOrQuotationItemsStillReferenceTheProduct() throws Exception {
        clearReferencingDocuments();
        long guardDept = createDept("产品删除保护事业部", 100L);
        StaffAccount manager = createStaff("guard_prod_mgr", "产品删除保护主管", guardDept, List.of(2L));
        StaffAccount sales = createStaff("guard_prod_s1", "产品删除保护业务", guardDept, List.of(3L));
        long productId = createPlainProduct(manager.token());
        int referenced = ProductErrorCodes.PRODUCT_REFERENCED_BY_BIZ.code();

        long customerId = createCustomerByAdmin("Guard Customer For Product", sales.id());
        String opportunityJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "引用产品商机",
                                  "customerId": "%d",
                                  "items": [{"productId": "%d", "quantity": 5}]
                                }
                                """.formatted(customerId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long opportunityId = Long.parseLong(JsonPath.read(opportunityJson, "$.id"));
        String quotationJson = mvc.perform(post("/admin-api/quotation/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quoteNo": "guard-qt-product",
                                  "customerId": "%d",
                                  "opportunityId": "%d",
                                  "items": [{"productId": "%d", "quantity": 5}]
                                }
                                """.formatted(customerId, opportunityId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long quotationId = Long.parseLong(JsonPath.read(quotationJson, "$.id"));

        mvc.perform(delete("/admin-api/product/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(productId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        // 报价单删掉后，产品仍被商机明细引用，继续拦截
        mvc.perform(delete("/admin-api/quotation/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(quotationId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/product/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(productId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        // 商机也删掉后，若产品仍被询盘引用（crm_inquiry.product_id），继续拦截；询盘删掉后才恢复可删
        mvc.perform(delete("/admin-api/opportunity/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(opportunityId)))
                .andExpect(status().isOk());

        String inquiryJson = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "MANUAL",
                                  "subject": "引用产品的询盘",
                                  "content": "Please quote this product",
                                  "email": "product-guard-inquiry@buyer.example",
                                  "productId": "%d",
                                  "expectedQuantity": 100
                                }
                                """.formatted(productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long inquiryId = Long.parseLong(JsonPath.read(inquiryJson, "$.id"));

        mvc.perform(delete("/admin-api/product/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(productId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        mvc.perform(delete("/admin-api/inquiry/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(inquiryId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/product/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(productId)))
                .andExpect(status().isOk());
    }

    @Test
    void opportunityDeleteIsBlockedWhileAQuotationStillReferencesTheOpportunity() throws Exception {
        clearReferencingDocuments();
        long guardDept = createDept("商机删除保护事业部", 100L);
        StaffAccount manager = createStaff("guard_opp_mgr", "商机删除保护主管", guardDept, List.of(2L));
        StaffAccount sales1 = createStaff("guard_opp_s1", "商机删除保护业务一", guardDept, List.of(3L));
        StaffAccount sales2 = createStaff("guard_opp_s2", "商机删除保护业务二", guardDept, List.of(3L));
        long productId = createPlainProduct(manager.token());

        // 商机归 sales2，引用它的报价单归 sales1：sales2 删商机时，保护查询必须越过行级范围才看得到 sales1 的报价单
        long customerId = createCustomerByAdmin("Guard Customer For Opportunity", sales1.id());
        String opportunityJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name": "被他人报价单引用的商机", "customerId": "%d"}
                                """.formatted(customerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long opportunityId = Long.parseLong(JsonPath.read(opportunityJson, "$.id"));
        String quotationJson = mvc.perform(post("/admin-api/quotation/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quoteNo": "guard-qt-opportunity",
                                  "customerId": "%d",
                                  "opportunityId": "%d",
                                  "items": [{"productId": "%d", "quantity": 5}]
                                }
                                """.formatted(customerId, opportunityId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long quotationId = Long.parseLong(JsonPath.read(quotationJson, "$.id"));

        mvc.perform(delete("/admin-api/opportunity/delete")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("id", Long.toString(opportunityId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OpportunityErrorCodes.OPPORTUNITY_REFERENCED_BY_BIZ.code()));

        // 报价单删掉后，若商机下仍挂有跟进记录或待办任务，继续拦截；清理跟进与待办后恢复可删
        mvc.perform(delete("/admin-api/quotation/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(quotationId)))
                .andExpect(status().isOk());

        String followUpJson = mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "opportunity",
                                  "bizId": "%d",
                                  "customerId": "%d",
                                  "followUpWay": "PHONE",
                                  "content": "商机报价跟进",
                                  "nextContactTime": "2026-12-22T09:00:00Z",
                                  "createNextTask": true
                                }
                                """.formatted(opportunityId, customerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long oppFollowUpId = Long.parseLong(JsonPath.read(followUpJson, "$.id"));
        long oppTaskId = jdbcTemplate.queryForObject(
                "SELECT id FROM crm_activity_task WHERE biz_type = 'opportunity' AND biz_id = ? AND deleted_millis = 0",
                Long.class, opportunityId);

        mvc.perform(delete("/admin-api/opportunity/delete")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("id", Long.toString(opportunityId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OpportunityErrorCodes.OPPORTUNITY_REFERENCED_BY_BIZ.code()));

        mvc.perform(delete("/admin-api/activity/follow-up/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(oppFollowUpId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/opportunity/delete")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("id", Long.toString(opportunityId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OpportunityErrorCodes.OPPORTUNITY_REFERENCED_BY_BIZ.code()));

        mvc.perform(delete("/admin-api/activity/task/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(oppTaskId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/opportunity/delete")
                        .header("Authorization", "Bearer " + sales2.token())
                        .param("id", Long.toString(opportunityId)))
                .andExpect(status().isOk());
    }

    @Test
    void leadDeleteIsBlockedWhileInquiryFollowUpOrTaskStillReferencesTheLead() throws Exception {
        clearReferencingDocuments();
        long guardDept = createDept("线索删除保护事业部", 100L);
        StaffAccount manager = createStaff("guard_lead_mgr", "线索删除保护主管", guardDept, List.of(2L));
        StaffAccount sales = createStaff("guard_lead_s1", "线索删除保护业务", guardDept, List.of(3L));
        int referenced = LeadErrorCodes.LEAD_REFERENCED_BY_BIZ.code();

        // 1. 询盘一键转线索后，crm_inquiry.lead_id 指向该线索 -> 禁止删除该线索；主管解除询盘关联后才允许继续
        String inquiryJson = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "MANUAL",
                                  "subject": "转线索后的询盘",
                                  "content": "Need catalog and quotation",
                                  "companyName": "Guard Lead From Inquiry Co",
                                  "email": "guard-lead@buyer.example"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long inquiryId = Long.parseLong(JsonPath.read(inquiryJson, "$.id"));
        String convertJson = mvc.perform(post("/admin-api/inquiry/convert-to-lead")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(inquiryId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long leadId = Long.parseLong(JsonPath.read(convertJson, "$.leadId"));

        mvc.perform(delete("/admin-api/lead/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        mvc.perform(post("/admin-api/inquiry/unlink")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(inquiryId)))
                .andExpect(status().isOk());

        // 2. 询盘解除关联后，再给该线索写一条跟进并派生待办 -> 依次验证跟进与待办的删除保护
        String followUpJson = mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "lead",
                                  "bizId": "%d",
                                  "followUpWay": "EMAIL",
                                  "content": "发送产品手册并约下周电话",
                                  "nextContactTime": "2026-12-23T09:00:00Z",
                                  "createNextTask": true
                                }
                                """.formatted(leadId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long leadFollowUpId = Long.parseLong(JsonPath.read(followUpJson, "$.id"));
        long leadTaskId = jdbcTemplate.queryForObject(
                "SELECT id FROM crm_activity_task WHERE biz_type = 'lead' AND biz_id = ? AND deleted_millis = 0",
                Long.class, leadId);

        mvc.perform(delete("/admin-api/lead/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        mvc.perform(delete("/admin-api/activity/follow-up/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadFollowUpId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/lead/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(referenced));

        mvc.perform(delete("/admin-api/activity/task/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadTaskId)))
                .andExpect(status().isOk());
        mvc.perform(delete("/admin-api/lead/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(leadId)))
                .andExpect(status().isOk());
    }

    @Test
    void customerMergeMovesLeadsAndInquiriesOfTheSourceCustomerToTheTargetCustomer() throws Exception {
        clearReferencingDocuments();
        long cascadeDept = createDept("合并级联事业部", 100L);
        StaffAccount manager = createStaff("cascade_merge_mgr", "合并级联主管", cascadeDept, List.of(2L));
        StaffAccount targetOwner = createStaff("cascade_target_s", "合并级联目标业务", cascadeDept, List.of(3L));
        StaffAccount sourceOwner = createStaff("cascade_source_s", "合并级联来源业务", cascadeDept, List.of(3L));

        // 保留主客户必须比来源客户建档早，所以先建主客户
        long targetCustomerId = createCustomerByAdmin("Cascade Merge Target GmbH", targetOwner.id());

        // 来源客户由 sourceOwner 的线索转化而来，这条线索因此指向来源客户；sourceOwner 的询盘也关联到它
        TransformedLead source = transformNewLead(sourceOwner.token(), "Cascade Lead Of Source Customer");
        String inquiryJson = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + sourceOwner.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "MANUAL",
                                  "subject": "来源客户的询盘",
                                  "content": "Please send your latest catalog",
                                  "email": "cascade-inquiry@buyer.example"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long inquiryId = Long.parseLong(JsonPath.read(inquiryJson, "$.id"));
        mvc.perform(post("/admin-api/inquiry/link-customer")
                        .header("Authorization", "Bearer " + sourceOwner.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"customerId\":\"%d\"}".formatted(inquiryId, source.customerId())))
                .andExpect(status().isOk());

        // 合并前：来源客户正被线索与询盘引用，删不掉
        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sourceOwner.token())
                        .param("id", Long.toString(source.customerId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_REFERENCED_BY_BIZ.code()));

        // 主管把来源客户合并入保留主客户
        mvc.perform(post("/admin-api/customer/merge")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"sourceCustomerId": "%d", "targetCustomerId": "%d", "reason": "重复客户合并"}
                                """.formatted(source.customerId(), targetCustomerId)))
                .andExpect(status().isOk());

        // 合并后：线索与询盘都改挂到主客户，负责人与部门一并换成主客户负责人的；源客户已删除
        assertThat(jdbcTemplate.queryForMap(
                "SELECT customer_id, owner_user_id, dept_id FROM crm_lead WHERE id = ?", source.leadId()))
                .containsEntry("customer_id", targetCustomerId)
                .containsEntry("owner_user_id", targetOwner.id())
                .containsEntry("dept_id", cascadeDept);
        assertThat(jdbcTemplate.queryForMap(
                "SELECT customer_id, owner_user_id, dept_id FROM crm_inquiry WHERE id = ?", inquiryId))
                .containsEntry("customer_id", targetCustomerId)
                .containsEntry("owner_user_id", targetOwner.id())
                .containsEntry("dept_id", cascadeDept);
        assertThat(customerApi.getCustomer(source.customerId())).isEmpty();

        // 主客户现在被这条线索和询盘引用，同样删不掉
        mvc.perform(delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + targetOwner.token())
                        .param("id", Long.toString(targetCustomerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CUSTOMER_REFERENCED_BY_BIZ.code()));
    }

    @Test
    void writingFollowUpOrTaskWaitsForConcurrentCustomerDeleteAndThenRejects() throws Exception {
        clearReferencingDocuments();
        long lockDept = createDept("先锁客户行事业部", 100L);
        StaffAccount sales = createStaff("lock_activity_s", "先锁客户行业务", lockDept, List.of(3L));

        long followUpCustomerId = createCustomerByAdmin("Lock First Follow Up Customer", sales.id());
        ApiResult followUp = raceChildWriteAgainstParentDelete(
                delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(followUpCustomerId)),
                post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "bizType": "customer",
                                  "bizId": "%d",
                                  "customerId": "%d",
                                  "followUpWay": "PHONE",
                                  "content": "客户删除提交前写入的跟进"
                                }
                                """.formatted(followUpCustomerId, followUpCustomerId)));
        assertThat(followUp.code()).isEqualTo(ActivityErrorCodes.FOLLOW_UP_BIZ_TARGET_NOT_FOUND.code());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM crm_follow_up WHERE customer_id = ?", Long.class, followUpCustomerId)).isZero();

        long taskCustomerId = createCustomerByAdmin("Lock First Task Customer", sales.id());
        ApiResult task = raceChildWriteAgainstParentDelete(
                delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(taskCustomerId)),
                post("/admin-api/activity/task/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "客户删除提交前新建的待办",
                                  "content": "不应落库",
                                  "taskType": "SAMPLE",
                                  "priority": 4,
                                  "dueTime": "2026-12-20T09:00:00Z",
                                  "customerId": "%d"
                                }
                                """.formatted(taskCustomerId)));
        assertThat(task.code()).isEqualTo(ActivityErrorCodes.FOLLOW_UP_BIZ_TARGET_NOT_FOUND.code());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM crm_activity_task WHERE customer_id = ?", Long.class, taskCustomerId)).isZero();
    }

    @Test
    void creatingOpportunityWaitsForConcurrentCustomerDeleteAndThenRejects() throws Exception {
        clearReferencingDocuments();
        long lockDept = createDept("先锁客户行商机部", 100L);
        StaffAccount sales = createStaff("lock_opp_s", "先锁客户行商机业务", lockDept, List.of(3L));
        long customerId = createCustomerByAdmin("Lock First Opportunity Customer", sales.id());

        ApiResult opportunity = raceChildWriteAgainstParentDelete(
                delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(customerId)),
                post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\": \"客户删除提交前新建的商机\", \"customerId\": \"%d\"}".formatted(customerId)));

        assertThat(opportunity.code()).isEqualTo(OpportunityErrorCodes.OPPORTUNITY_CUSTOMER_IN_POOL_CANNOT_CREATE.code());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM crm_opportunity WHERE customer_id = ?", Long.class, customerId)).isZero();
    }

    @Test
    void creatingQuotationWaitsForConcurrentOpportunityDeleteAndThenRejects() throws Exception {
        clearReferencingDocuments();
        long lockDept = createDept("先锁商机行事业部", 100L);
        StaffAccount manager = createStaff("lock_qt_opp_mgr", "先锁商机行主管", lockDept, List.of(2L));
        StaffAccount sales = createStaff("lock_qt_opp_s", "先锁商机行业务", lockDept, List.of(3L));
        long productId = createPlainProduct(manager.token());
        long customerId = createCustomerByAdmin("Lock First Quotation Customer", sales.id());
        String opportunityJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\": \"删除提交前被报价单引用的商机\", \"customerId\": \"%d\"}".formatted(customerId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long opportunityId = Long.parseLong(JsonPath.read(opportunityJson, "$.id"));

        ApiResult quotation = raceChildWriteAgainstParentDelete(
                delete("/admin-api/opportunity/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(opportunityId)),
                post("/admin-api/quotation/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quoteNo": "lock-first-qt-opportunity",
                                  "customerId": "%d",
                                  "opportunityId": "%d",
                                  "items": [{"productId": "%d", "quantity": 5}]
                                }
                                """.formatted(customerId, opportunityId, productId)));

        assertThat(quotation.code()).isEqualTo(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND.code());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM crm_quotation WHERE opportunity_id = ?", Long.class, opportunityId)).isZero();
    }

    @Test
    void creatingOpportunityItemsWaitsForConcurrentProductDeleteAndThenRejects() throws Exception {
        clearReferencingDocuments();
        long lockDept = createDept("先锁产品行事业部", 100L);
        StaffAccount manager = createStaff("lock_prod_mgr", "先锁产品行主管", lockDept, List.of(2L));
        StaffAccount sales = createStaff("lock_prod_s", "先锁产品行业务", lockDept, List.of(3L));
        long productId = createPlainProduct(manager.token());
        long customerId = createCustomerByAdmin("Lock First Product Customer", sales.id());

        ApiResult opportunity = raceChildWriteAgainstParentDelete(
                delete("/admin-api/product/delete")
                        .header("Authorization", "Bearer " + manager.token())
                        .param("id", Long.toString(productId)),
                post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "产品删除提交前引用该产品的商机",
                                  "customerId": "%d",
                                  "items": [{"productId": "%d", "quantity": 5}]
                                }
                                """.formatted(customerId, productId)));

        assertThat(opportunity.status()).isEqualTo(400);
        assertThat(opportunity.body()).contains("产品不存在");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM crm_opportunity_item WHERE product_id = ?", Long.class, productId)).isZero();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM crm_opportunity WHERE customer_id = ? AND name = ?",
                Long.class, customerId, "产品删除提交前引用该产品的商机")).isZero();
    }

    @Test
    void linkingInquiryToCustomerWaitsForConcurrentCustomerDeleteAndThenRejects() throws Exception {
        clearReferencingDocuments();
        long lockDept = createDept("先锁客户行询盘部", 100L);
        StaffAccount sales = createStaff("lock_inq_s", "先锁客户行询盘业务", lockDept, List.of(3L));
        long customerId = createCustomerByAdmin("Lock First Inquiry Customer", sales.id());
        String inquiryJson = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "source": "MANUAL",
                                  "subject": "客户删除提交前关联的询盘",
                                  "content": "Please send your latest catalog",
                                  "email": "lock-first-inquiry@buyer.example"
                                }
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long inquiryId = Long.parseLong(JsonPath.read(inquiryJson, "$.id"));

        ApiResult link = raceChildWriteAgainstParentDelete(
                delete("/admin-api/customer/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(customerId)),
                post("/admin-api/inquiry/link-customer")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"customerId\":\"%d\"}".formatted(inquiryId, customerId)));

        assertThat(link.code()).isEqualTo(InquiryErrorCodes.INQUIRY_CUSTOMER_IN_POOL_CANNOT_LINK.code());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT customer_id FROM crm_inquiry WHERE id = ?", Long.class, inquiryId)).isNull();
    }

    @Test
    void orderCreationFromQuotationApprovalCustomerDealAndOpportunityWonConfirmLockFulfillmentAndHandoverWorkInRealDatabase() throws Exception {
        clearReferencingDocuments();

        // 1. 验证 V27 迁移菜单与按钮权限种子（id = 104..113）
        Integer v27Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 104 AND 113 AND deleted_millis = 0",
                Integer.class);
        assertThat(v27Menus).isEqualTo(10);

        long orderDept = createDept("订单履约事业部", 100L);
        StaffAccount manager = createStaff("order_mgr", "订单主管", orderDept, List.of(2L));
        StaffAccount sales1 = createStaff("order_s1", "订单业务一", orderDept, List.of(3L));
        StaffAccount sales2 = createStaff("order_s2", "订单业务二", orderDept, List.of(3L));
        long productId = createPlainProduct(manager.token());

        // 2. 新建 C 级私海客户、商机（SAMPLING 阶段）与报价单（提交免审 -> 转 PI）
        String customerBody = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Rotterdam Renewable B.V.",
                                  "countryCode": "NL",
                                  "level": "C",
                                  "stage": "INQUIRY",
                                  "ownerUserId": "%d",
                                  "primaryContact": {
                                    "name": "Pieter De Vries",
                                    "email": "pieter@rotterdam-renew.nl"
                                  }
                                }
                                """.formatted(sales1.id())))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long customerId = Long.parseLong(JsonPath.read(customerBody, "$.id"));

        String oppBody = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "鹿特丹 200 件组件首单商机",
                                  "customerId": "%d",
                                  "stage": "SAMPLING",
                                  "items": [{"productId": "%d", "quantity": 200, "unitPrice": 10.00}]
                                }
                                """.formatted(customerId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long opportunityId = Long.parseLong(JsonPath.read(oppBody, "$.id"));

        String quoteBody = mvc.perform(post("/admin-api/quotation/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quoteNo": "QT-RTD-2026-01",
                                  "customerId": "%d",
                                  "opportunityId": "%d",
                                  "currency": "USD",
                                  "exchangeRate": 7.190000,
                                  "incoterm": "CIF",
                                  "freightAmount": 150.00,
                                  "insuranceAmount": 30.00,
                                  "items": [{"productId": "%d", "quantity": 200, "unitPrice": 10.00}]
                                }
                                """.formatted(customerId, opportunityId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long quotationId = Long.parseLong(JsonPath.read(quoteBody, "$.id"));

        // 草稿状态的报价单禁止转销售订单（1010001013）
        mvc.perform(post("/admin-api/order/create-from-quotation")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"quotationId\":\"%d\"}".formatted(quotationId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OrderErrorCodes.ORDER_QUOTATION_NOT_CONVERTIBLE.code()));

        // 提交报价单（未低于底价，自动免审批准）并转形式发票 PI
        mvc.perform(post("/admin-api/quotation/submit")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(quotationId)))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/quotation/convert-to-pi")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"piNo\":\"PI-RTD-2026-01\"}".formatted(quotationId)))
                .andExpect(status().isOk());

        // 3. 从已转 PI 的报价单一键生成销售订单草稿
        String orderBody = mvc.perform(post("/admin-api/order/create-from-quotation")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "quotationId": "%d",
                                  "orderNo": "so-rtd-2026-01",
                                  "paymentTerms": "30%% T/T in advance, 70%% against B/L copy",
                                  "orderDate": "2026-11-29",
                                  "deliveryDate": "2026-12-28"
                                }
                                """.formatted(quotationId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long orderId = Long.parseLong(JsonPath.read(orderBody, "$.id"));

        mvc.perform(get("/admin-api/order/get")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(orderId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNo").value("SO-RTD-2026-01"))
                .andExpect(jsonPath("$.customerId").value(Long.toString(customerId)))
                .andExpect(jsonPath("$.opportunityId").value(Long.toString(opportunityId)))
                .andExpect(jsonPath("$.quotationId").value(Long.toString(quotationId)))
                .andExpect(jsonPath("$.incoterm").value("CIF"))
                .andExpect(jsonPath("$.itemsTotalAmount").value(2000.0))
                .andExpect(jsonPath("$.totalAmount").value(2180.0))
                .andExpect(jsonPath("$.approvalStatus").value(0))
                .andExpect(jsonPath("$.fulfillmentStatus").value(0))
                .andExpect(jsonPath("$.locked").value(false))
                .andExpect(jsonPath("$.ownerUserId").value(Long.toString(sales1.id())))
                .andExpect(jsonPath("$.performanceOwnerUserId").value(Long.toString(sales1.id())))
                .andExpect(jsonPath("$.items.length()").value(1));

        // 4. 提交审批 -> 业务员无权审批（403）-> 主管驳回（无原因报 1010001009）-> 修改保存回草稿 -> 再次提交 -> 主管审批通过
        mvc.perform(post("/admin-api/order/submit")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/order/approve")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/admin-api/order/reject")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"rejectReason\":\"   \"}".formatted(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OrderErrorCodes.ORDER_REJECT_REASON_REQUIRED.code()));

        mvc.perform(post("/admin-api/order/reject")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"rejectReason\":\"请补充交货期违约条款\"}".formatted(orderId)))
                .andExpect(status().isOk());

        mvc.perform(put("/admin-api/order/update")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "id": "%d",
                                  "title": "Rotterdam 200 件组件正式销售合同",
                                  "opportunityId": "%d",
                                  "quotationId": "%d",
                                  "currency": "USD",
                                  "exchangeRate": 7.190000,
                                  "incoterm": "CIF",
                                  "paymentTerms": "30%% T/T in advance, 70%% before shipment",
                                  "orderDate": "2026-11-29",
                                  "deliveryDate": "2026-12-28",
                                  "freightAmount": 150.00,
                                  "insuranceAmount": 30.00,
                                  "remark": "已补充交货期条款",
                                  "items": [{"productId": "%d", "quantity": 200, "unitPrice": 10.00}]
                                }
                                """.formatted(orderId, opportunityId, quotationId, productId)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/order/submit")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/order/approve")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());

        // 5. 校验审批通过后的跨模块联动：客户已标记为成交且等级从 C 自动升为 B；关联商机自动推进为 WON（赢率 100%）
        CustomerDto dealtCustomer = customerApi.getCustomer(customerId).orElseThrow();
        assertThat(dealtCustomer.dealStatus()).isTrue();
        assertThat(dealtCustomer.level()).isEqualTo("B");
        assertThat(opportunityApi.getOpportunity(opportunityId)).isPresent().get().satisfies(opp -> {
            assertThat(opp.stage()).isEqualTo("WON");
            assertThat(opp.winRate()).isEqualTo(100);
        });

        // 6. 确认并锁定订单（/admin-api/order/confirm）：进入 CONFIRMED 状态且 locked = true，之后严禁修改、撤回或删除
        mvc.perform(post("/admin-api/order/confirm")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/order/withdraw")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OrderErrorCodes.ORDER_LOCKED_IMMUTABLE.code()));

        mvc.perform(delete("/admin-api/order/delete")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("id", Long.toString(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OrderErrorCodes.ORDER_LOCKED_IMMUTABLE.code()));

        // 7. 外贸履约状态矩阵推进：从 CONFIRMED 直接跳 SHIPPED 报 1010001011；按 CONFIRMED -> IN_PRODUCTION -> READY_TO_SHIP -> SHIPPED 推进
        mvc.perform(post("/admin-api/order/advance-status")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"targetFulfillmentStatus\":\"SHIPPED\"}".formatted(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OrderErrorCodes.ORDER_INVALID_FULFILLMENT_TRANSITION.code()));

        for (String nextStage : List.of("IN_PRODUCTION", "READY_TO_SHIP", "SHIPPED")) {
            mvc.perform(post("/admin-api/order/advance-status")
                            .header("Authorization", "Bearer " + sales1.token())
                            .contentType(APPLICATION_JSON)
                            .content("{\"id\":\"%d\",\"targetFulfillmentStatus\":\"%s\"}".formatted(orderId, nextStage)))
                    .andExpect(status().isOk());
        }

        // 8. 客户转移勾选 "order" 时：已审批通过的进行中订单，日常处理人移交给 sales2，但业绩归属人保持原负责人 sales1 不变
        mvc.perform(post("/admin-api/customer/transfer")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerIds": ["%d"],
                                  "targetOwnerUserId": "%d",
                                  "oldOwnerPermissionStrategy": "REMOVE",
                                  "cascadeBizTypes": ["order"]
                                }
                                """.formatted(customerId, sales2.id())))
                .andExpect(status().isOk());

        assertThat(orderApi.getOrder(orderId)).isPresent().get().satisfies(dto -> {
            assertThat(dto.ownerUserId()).isEqualTo(sales2.id());
            assertThat(dto.performanceOwnerUserId()).isEqualTo(sales1.id());
            assertThat(dto.fulfillmentStatus()).isEqualTo(4);
        });

        // 新负责人 sales2 将已出运的订单推进至 COMPLETED（5）
        mvc.perform(post("/admin-api/order/advance-status")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"targetFulfillmentStatus\":\"COMPLETED\"}".formatted(orderId)))
                .andExpect(status().isOk());
        assertThat(orderApi.getOrder(orderId).orElseThrow().fulfillmentStatus()).isEqualTo(5);
    }

    @Test
    void receiptPlanDueReminderOverpaymentProtectionApprovalAndOrderDeleteGuardWorkInRealDatabase() throws Exception {
        clearReferencingDocuments();

        // 1. 验证 V29 迁移菜单与按钮权限种子（id = 114..123）
        Integer v29Menus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id BETWEEN 114 AND 123 AND deleted_millis = 0",
                Integer.class);
        assertThat(v29Menus).isEqualTo(10);

        long receiptDept = createDept("资金回款事业部", 100L);
        StaffAccount manager = createStaff("rc_mgr", "回款主管", receiptDept, List.of(2L));
        StaffAccount sales = createStaff("rc_sales", "回款业务员", receiptDept, List.of(3L));
        StaffAccount finance = createStaff("rc_fin", "回款财务", receiptDept, List.of(5L));
        long productId = createPlainProduct(manager.token());
        long customerId = createCustomerByAdmin("Antwerp Solar Trading N.V.", sales.id());

        // 2. 新建草稿销售订单（200 件 * 10.00 = 2000.00 USD）
        String orderBody = mvc.perform(post("/admin-api/order/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "orderNo": "SO-ANT-2026-01",
                                  "title": "安特卫普 200 件光伏板合同",
                                  "customerId": "%d",
                                  "currency": "USD",
                                  "exchangeRate": 7.180000,
                                  "incoterm": "FOB",
                                  "orderDate": "2026-11-29",
                                  "items": [{"productId": "%d", "quantity": 200, "unitPrice": 10.00}]
                                }
                                """.formatted(customerId, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long orderId = Long.parseLong(JsonPath.read(orderBody, "$.id"));

        // 订单未审批通过前，禁止新建回款计划或登记回款单（1011001005）
        mvc.perform(post("/admin-api/receipt/plan/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "periodNo": 1,
                                  "paymentType": "DEPOSIT",
                                  "plannedAmount": 600.00,
                                  "plannedDate": "2026-11-30"
                                }
                                """.formatted(customerId, orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ReceiptErrorCodes.RECEIPT_ORDER_NOT_APPROVED.code()));

        mvc.perform(post("/admin-api/receipt/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "paymentType": "DEPOSIT",
                                  "paymentMethod": "TT",
                                  "amount": 600.00
                                }
                                """.formatted(customerId, orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ReceiptErrorCodes.RECEIPT_ORDER_NOT_APPROVED.code()));

        // 提交并由主管审批通过该销售订单
        mvc.perform(post("/admin-api/order/submit")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/order/approve")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());

        // 3. 创建第 1 期（600 USD 定金，今日到期）与第 2 期（1400 USD 尾款，30 天后到期）回款计划；
        //    再尝试新增第 3 期 100 USD 触发计划总额超过订单总额（1011001008）
        String todayStr = jdbcTemplate.queryForObject("SELECT DATE_FORMAT(UTC_DATE(), '%Y-%m-%d')", String.class);
        String nextMonthStr = jdbcTemplate.queryForObject(
                "SELECT DATE_FORMAT(DATE_ADD(UTC_DATE(), INTERVAL 30 DAY), '%Y-%m-%d')", String.class);

        String plan1Body = mvc.perform(post("/admin-api/receipt/plan/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "periodNo": 1,
                                  "paymentType": "DEPOSIT",
                                  "plannedAmount": 600.00,
                                  "plannedDate": "%s",
                                  "remark": "30%% 预付定金"
                                }
                                """.formatted(customerId, orderId, todayStr)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long plan1Id = Long.parseLong(JsonPath.read(plan1Body, "$.id"));

        String plan2Body = mvc.perform(post("/admin-api/receipt/plan/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "periodNo": 2,
                                  "paymentType": "BALANCE",
                                  "plannedAmount": 1400.00,
                                  "plannedDate": "%s",
                                  "remark": "70%% 出运前尾款"
                                }
                                """.formatted(customerId, orderId, nextMonthStr)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long plan2Id = Long.parseLong(JsonPath.read(plan2Body, "$.id"));

        mvc.perform(post("/admin-api/receipt/plan/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "periodNo": 3,
                                  "paymentType": "BALANCE",
                                  "plannedAmount": 100.00,
                                  "plannedDate": "%s"
                                }
                                """.formatted(customerId, orderId, nextMonthStr)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ReceiptErrorCodes.RECEIPT_PLAN_AMOUNT_EXCEEDS_ORDER.code()));

        // 4. 验证第 1 期回款计划触发统一提醒中心 RECEIPT_PLAN_DUE
        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.RECEIPT_PLAN_DUE").value(1));

        // 5. 绑定第 1 期回款计划登记定金回款单（600 USD，手续费 15 USD，实收净额 585 USD）；
        //    同一回款计划尝试绑定第 2 笔回款单报 1011001009
        String receipt1Body = mvc.perform(post("/admin-api/receipt/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "receiptNo": "rc-ant-2026-01",
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "planId": "%d",
                                  "paymentType": "DEPOSIT",
                                  "paymentMethod": "TT",
                                  "exchangeRate": 7.215000,
                                  "amount": 600.00,
                                  "bankFeeAmount": 15.00,
                                  "bankReference": "SWIFTTX-ANT-001"
                                }
                                """.formatted(customerId, orderId, plan1Id)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long receipt1Id = Long.parseLong(JsonPath.read(receipt1Body, "$.id"));

        mvc.perform(get("/admin-api/receipt/get")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(receipt1Id)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receiptNo").value("RC-ANT-2026-01"))
                .andExpect(jsonPath("$.amount").value(600.0))
                .andExpect(jsonPath("$.bankFeeAmount").value(15.0))
                .andExpect(jsonPath("$.netReceivedAmount").value(585.0))
                .andExpect(jsonPath("$.status").value(0));

        mvc.perform(post("/admin-api/receipt/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "planId": "%d",
                                  "paymentType": "DEPOSIT",
                                  "paymentMethod": "TT",
                                  "amount": 100.00
                                }
                                """.formatted(customerId, orderId, plan1Id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ReceiptErrorCodes.RECEIPT_PLAN_ALREADY_BOUND.code()));

        // 6. 提交第 1 笔回款单 -> 业务员无权审批（403）-> 财务审批通过 -> 关联回款计划自动完成且提醒清零，已审批回款不可删改
        mvc.perform(post("/admin-api/receipt/submit")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(receipt1Id)))
                .andExpect(status().isOk());

        mvc.perform(post("/admin-api/receipt/approve")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(receipt1Id)))
                .andExpect(status().isForbidden());

        mvc.perform(post("/admin-api/receipt/approve")
                        .header("Authorization", "Bearer " + finance.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(receipt1Id)))
                .andExpect(status().isOk());

        assertThat(receiptApi.getReceiptPlan(plan1Id)).isPresent().get().satisfies(plan -> {
            assertThat(plan.status()).isEqualTo(1);
            assertThat(plan.receiptId()).isEqualTo(receipt1Id);
        });
        mvc.perform(get("/admin-api/activity/reminder/summary")
                        .header("Authorization", "Bearer " + sales.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.countsByType.RECEIPT_PLAN_DUE").value(0));

        mvc.perform(delete("/admin-api/receipt/delete")
                        .header("Authorization", "Bearer " + sales.token())
                        .param("id", Long.toString(receipt1Id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ReceiptErrorCodes.RECEIPT_APPROVED_IMMUTABLE.code()));

        // 7. 防超收硬校验：订单总额 2000，已收 600，剩余可收 1400；尝试登记 1500 报 1011001011；登记 1400 尾款并由财务审批通过
        mvc.perform(post("/admin-api/receipt/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "planId": "%d",
                                  "paymentType": "BALANCE",
                                  "paymentMethod": "TT",
                                  "amount": 1500.00
                                }
                                """.formatted(customerId, orderId, plan2Id)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ReceiptErrorCodes.RECEIPT_AMOUNT_EXCEEDS_ORDER_REMAINING.code()));

        String receipt2Body = mvc.perform(post("/admin-api/receipt/create")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "receiptNo": "rc-ant-2026-02",
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "planId": "%d",
                                  "paymentType": "BALANCE",
                                  "paymentMethod": "TT",
                                  "amount": 1400.00,
                                  "bankFeeAmount": 20.00
                                }
                                """.formatted(customerId, orderId, plan2Id)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long receipt2Id = Long.parseLong(JsonPath.read(receipt2Body, "$.id"));

        mvc.perform(post("/admin-api/receipt/submit")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(receipt2Id)))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/receipt/approve")
                        .header("Authorization", "Bearer " + finance.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(receipt2Id)))
                .andExpect(status().isOk());

        assertThat(receiptApi.sumApprovedReceiptAmountByOrderId(orderId)).isEqualByComparingTo("2000.0000");

        // 8. 存在回款记录与回款计划时，禁止撤回或取消该销售订单（1010001015 ORDER_REFERENCED_BY_BIZ）
        mvc.perform(post("/admin-api/order/withdraw")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OrderErrorCodes.ORDER_REFERENCED_BY_BIZ.code()));

        mvc.perform(post("/admin-api/order/cancel")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"cancelReason\":\"尝试取消已有回款的订单\"}".formatted(orderId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(OrderErrorCodes.ORDER_REFERENCED_BY_BIZ.code()));
    }

    @Test
    void dashboardAggregatesEachDomainWithinCallersDataScopeAndMarksCardsWithoutPermission() throws Exception {
        clearReferencingDocuments();

        // 1. 验证 V30 迁移菜单与权限种子：看板入口授予全部 5 个预置角色
        Integer dashboardMenus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id = 124 AND perms = 'statistics:dashboard:query' AND deleted_millis = 0",
                Integer.class);
        assertThat(dashboardMenus).isEqualTo(1);
        Integer dashboardGrants = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_menu WHERE menu_id = 124 AND role_id IN (1, 2, 3, 4, 5) AND deleted_millis = 0",
                Integer.class);
        assertThat(dashboardGrants).isEqualTo(5);

        // 看板折算用到企业币种设置：主币种 CNY，固定汇率 USD 7.1、EUR 7.8。主币种只能设置一次，这里兼容已被其他用例设置的情况
        ensureMainCurrencyCnyWithRates(
                "{\"currency\":\"USD\",\"rate\":7.100000},{\"currency\":\"EUR\",\"rate\":7.800000}");

        long boardDept = createDept("看板事业部", 100L);
        StaffAccount manager = createStaff("board_mgr", "看板主管", boardDept, List.of(2L));
        StaffAccount sales1 = createStaff("board_s1", "看板业务一", boardDept, List.of(3L));
        StaffAccount sales2 = createStaff("board_s2", "看板业务二", boardDept, List.of(3L));
        StaffAccount finance = createStaff("board_fin", "看板财务", boardDept, List.of(5L));
        StaffAccount merchandiser = createStaff("board_merch", "看板跟单", boardDept, List.of(4L));
        // 只有看板入口权限、没有任何业务域查询权限的账号（数据范围取仅本部门）
        long viewOnlyRole = createCustomRoleWithScope(
                "BOARD_VIEW_ONLY", "仅看板角色", 3, List.of(), List.of("124"));
        StaffAccount viewer = createStaff("board_viewer", "仅看板账号", boardDept, List.of(viewOnlyRole));
        long productId = createPlainProduct(manager.token());
        String today = jdbcTemplate.queryForObject("SELECT DATE_FORMAT(UTC_DATE(), '%Y-%m-%d')", String.class);
        String rangeStart = jdbcTemplate.queryForObject(
                "SELECT CONCAT(DATE_FORMAT(DATE_SUB(UTC_DATE(), INTERVAL 7 DAY), '%Y-%m-%d'), 'T00:00:00Z')", String.class);
        String rangeEnd = jdbcTemplate.queryForObject(
                "SELECT CONCAT(DATE_FORMAT(DATE_ADD(UTC_DATE(), INTERVAL 1 DAY), '%Y-%m-%d'), 'T00:00:00Z')", String.class);
        List<String> cards = List.of("inquiry", "opportunity", "orderPerformance", "receipt", "receivable",
                "customer", "poolTurnover", "followUpCompletion");

        // 2. 询盘：sales1 名下 1 条已回复的有效询盘与 1 条已忽略询盘；sales2 名下 1 条分级为垃圾的询盘
        long repliedInquiry = createManualInquiry(sales1.token(), "Quotation for 500 panels",
                "Please quote 500 panels delivered to Hamburg", "board-a@buyer.example");
        mvc.perform(post("/admin-api/inquiry/classify")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"grade\":\"A\",\"gradeReason\":\"产品与数量明确\"}".formatted(repliedInquiry)))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/inquiry/reply")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(repliedInquiry)))
                .andExpect(status().isOk());
        // 把这条已回复询盘的收件与回复时刻改到确定的班次边界：周五 20:00（上海时间）收到、下周一 10:00 回复。
        // 自然时间共 62 小时，工作时间只计周一 9:00–10:00 的 1 小时
        Instant inquiryCreated = firstFridayEveningFrom(rangeStart);
        Instant inquiryReplied = inquiryCreated.plus(62, ChronoUnit.HOURS);
        jdbcTemplate.update("UPDATE crm_inquiry SET create_time = ?, first_reply_at = ? WHERE id = ?",
                utcDateTime(inquiryCreated), utcDateTime(inquiryReplied), repliedInquiry);
        long ignoredInquiry = createManualInquiry(sales1.token(), "Cheap replica promotion",
                "We sell cheap replicas, contact us for prices", "board-promo@buyer.example");
        mvc.perform(post("/admin-api/inquiry/ignore")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"ignoreReason\":\"推销广告\"}".formatted(ignoredInquiry)))
                .andExpect(status().isOk());
        long spamInquiry = createManualInquiry(sales2.token(), "Need more details",
                "Please send more details about your panels", "board-c@buyer.example");
        mvc.perform(post("/admin-api/inquiry/classify")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"grade\":\"SPAM\",\"gradeReason\":\"疑似群发推销\"}".formatted(spamInquiry)))
                .andExpect(status().isOk());

        // 3. 客户：sales1 与 sales2 各 1 个私海客户
        long customer1 = createCustomerByAdmin("Dashboard Alpha GmbH", sales1.id());
        long customer2 = createCustomerByAdmin("Dashboard Beta B.V.", sales2.id());
        // 客户画像按国家与来源分布，直接补齐这两个档案字段
        jdbcTemplate.update("UPDATE crm_customer SET country_code = 'DE', source = 'EXHIBITION' WHERE id = ?", customer1);
        jdbcTemplate.update("UPDATE crm_customer SET country_code = 'NL', source = 'INQUIRY' WHERE id = ?", customer2);

        // 4. 商机：sales1 名下 1 条进行中（需求确认，1000 USD）与 1 条输单；sales2 名下 1 条赢单
        mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name": "看板进行中商机", "customerId": "%d", "stage": "REQUIREMENT_CONFIRM",
                                 "items": [{"productId": "%d", "quantity": 100, "unitPrice": 10.00}]}
                                """.formatted(customer1, productId)))
                .andExpect(status().isOk());
        String wonOpportunityJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name": "看板赢单商机", "customerId": "%d", "stage": "SAMPLING", "expectedAmount": 800.00}
                                """.formatted(customer2)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long wonOpportunityId = Long.parseLong(JsonPath.read(wonOpportunityJson, "$.id"));
        mvc.perform(post("/admin-api/opportunity/advance-stage")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\",\"targetStage\":\"WON\"}".formatted(wonOpportunityId)))
                .andExpect(status().isOk());
        String lostOpportunityJson = mvc.perform(post("/admin-api/opportunity/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"name": "看板输单商机", "customerId": "%d", "stage": "NEGOTIATION", "expectedAmount": 300.00}
                                """.formatted(customer1)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long lostOpportunityId = Long.parseLong(JsonPath.read(lostOpportunityJson, "$.id"));
        mvc.perform(post("/admin-api/opportunity/advance-stage")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"id": "%d", "targetStage": "LOST", "loseReason": "客户选择了其他供应商"}
                                """.formatted(lostOpportunityId)))
                .andExpect(status().isOk());

        // 5. 订单 2000 USD（建单汇率 7.2，由 sales1 建单、主管审批通过）；回款 600 USD（到账汇率 7.21，财务审批通过）
        String orderJson = mvc.perform(post("/admin-api/order/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "orderNo": "SO-BOARD-2026-01",
                                  "title": "看板销售合同",
                                  "customerId": "%d",
                                  "currency": "USD",
                                  "exchangeRate": 7.200000,
                                  "incoterm": "FOB",
                                  "orderDate": "%s",
                                  "items": [{"productId": "%d", "quantity": 200, "unitPrice": 10.00}]
                                }
                                """.formatted(customer1, today, productId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long orderId = Long.parseLong(JsonPath.read(orderJson, "$.id"));
        mvc.perform(post("/admin-api/order/submit")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/order/approve")
                        .header("Authorization", "Bearer " + manager.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(orderId)))
                .andExpect(status().isOk());
        String receiptJson = mvc.perform(post("/admin-api/receipt/create")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "receiptNo": "RC-BOARD-2026-01",
                                  "customerId": "%d",
                                  "orderId": "%d",
                                  "paymentType": "DEPOSIT",
                                  "paymentMethod": "TT",
                                  "exchangeRate": 7.210000,
                                  "amount": 600.00,
                                  "bankFeeAmount": 15.00
                                }
                                """.formatted(customer1, orderId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long receiptId = Long.parseLong(JsonPath.read(receiptJson, "$.id"));
        mvc.perform(post("/admin-api/receipt/submit")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(receiptId)))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/receipt/approve")
                        .header("Authorization", "Bearer " + finance.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"id\":\"%d\"}".formatted(receiptId)))
                .andExpect(status().isOk());

        // 跟进计划：sales1 在客户 1 上登记一条到期计划，之后又跟进了（已完成）；
        // sales2 在客户 2 上登记一条到期计划，但没有后续跟进
        String planFollowUpTime = Instant.parse(rangeStart).plus(1, ChronoUnit.HOURS).toString();
        String planDueTime = Instant.parse(rangeStart).plus(2, ChronoUnit.HOURS).toString();
        createDashboardFollowUp(sales1.token(), customer1, "看板：登记下周回访计划", planFollowUpTime, planDueTime);
        createDashboardFollowUp(sales1.token(), customer1, "看板：按计划完成回访", null, null);
        createDashboardFollowUp(sales2.token(), customer2, "看板：尚未回访的计划", planFollowUpTime, planDueTime);

        // 6. 老板（全公司范围）：每张卡片都可查看，数字与准备的数据一致
        String bossBoard = getDashboard(adminToken, rangeStart, rangeEnd);
        for (String card : cards) {
            assertThat(JsonPath.<Boolean>read(bossBoard, "$." + card + ".permitted"))
                    .as("老板应能查看卡片 %s", card).isTrue();
        }
        // 3 条新建询盘：排除 1 条已忽略后剩 2 条，再排除 1 条垃圾分级后有效询盘为 1 条，有效率 33.33%
        assertThat(number(bossBoard, "$.inquiry.data.createdCount")).isEqualTo(3.0);
        assertThat(number(bossBoard, "$.inquiry.data.ignoredCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.inquiry.data.effectiveInquiryCount")).isEqualTo(2.0);
        assertThat(number(bossBoard, "$.inquiry.data.validCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.inquiry.data.validRate")).isCloseTo(33.33, within(0.001));
        assertThat(number(bossBoard, "$.inquiry.data.convertedCount")).isEqualTo(0.0);
        assertThat(number(bossBoard, "$.inquiry.data.conversionRate")).isEqualTo(0.0);
        assertThat(number(bossBoard, "$.inquiry.data.repliedCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.inquiry.data.repliedCount")).isEqualTo(1.0);
        // 漏斗只剩 1 条进行中商机：预计 1000，加权 1000 × 10% = 100；赢单 1、输单 1，赢单率 50%
        assertThat(JsonPath.<List<?>>read(bossBoard, "$.opportunity.data.stages")).hasSize(1);
        assertThat(number(bossBoard, "$.opportunity.data.stages[0].opportunityCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.opportunity.data.stages[0].expectedAmount")).isCloseTo(1000.0, within(0.001));
        assertThat(number(bossBoard, "$.opportunity.data.stages[0].weightedAmount")).isCloseTo(100.0, within(0.0001));
        assertThat(number(bossBoard, "$.opportunity.data.wonCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.opportunity.data.lostCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.opportunity.data.winRate")).isCloseTo(50.0, within(0.001));
        // 订单金额排行按建单汇率折算：2000 × 7.2 = 14400；回款排行按到账汇率折算：600 × 7.21 = 4326；应收 2000 − 600 = 1400 USD
        assertThat(JsonPath.<List<?>>read(bossBoard, "$.orderPerformance.data.periodApprovedOrders")).hasSize(1);
        assertThat((String) JsonPath.read(bossBoard, "$.orderPerformance.data.periodApprovedOrders[0].currency"))
                .isEqualTo("USD");
        assertThat(number(bossBoard, "$.orderPerformance.data.periodApprovedOrders[0].amount"))
                .isCloseTo(2000.0, within(0.001));
        assertThat(JsonPath.<List<?>>read(bossBoard, "$.orderPerformance.data.orderAmountRanking")).hasSize(1);
        assertThat((String) JsonPath.read(bossBoard, "$.orderPerformance.data.orderAmountRanking[0].ownerUserId"))
                .isEqualTo(Long.toString(sales1.id()));
        assertThat((String) JsonPath.read(bossBoard, "$.orderPerformance.data.orderAmountRanking[0].ownerUserName"))
                .isEqualTo("看板业务一");
        assertThat(number(bossBoard, "$.orderPerformance.data.orderAmountRanking[0].amount"))
                .isCloseTo(14400.0, within(0.001));
        assertThat(number(bossBoard, "$.receipt.data.periodApprovedReceipts[0].amount")).isCloseTo(600.0, within(0.001));
        assertThat(number(bossBoard, "$.receipt.data.receiptAmountRanking[0].amount")).isCloseTo(4326.0, within(0.001));
        assertThat(JsonPath.<List<?>>read(bossBoard, "$.receivable.data.items")).hasSize(1);
        assertThat((String) JsonPath.read(bossBoard, "$.receivable.data.items[0].currency")).isEqualTo("USD");
        assertThat(number(bossBoard, "$.receivable.data.items[0].outstandingOrderAmount")).isCloseTo(2000.0, within(0.001));
        assertThat(number(bossBoard, "$.receivable.data.items[0].receivedAmount")).isCloseTo(600.0, within(0.001));
        assertThat(number(bossBoard, "$.receivable.data.items[0].receivableAmount")).isCloseTo(1400.0, within(0.001));
        assertThat(number(bossBoard, "$.customer.data.newCustomerCount")).isEqualTo(2.0);
        assertThat(JsonPath.<List<?>>read(bossBoard, "$.customer.data.newCustomerRanking")).hasSize(2);
        // 平均首响只统计有效询盘：周五 20:00 收到、周一 10:00 回复，工作时间 3600 秒（1 小时），自然时间 62 小时
        assertThat(number(bossBoard, "$.inquiry.data.avgFirstReplySampleCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.inquiry.data.avgFirstReplyWorkingSeconds")).isEqualTo(3600.0);
        assertThat(number(bossBoard, "$.inquiry.data.avgFirstReplyWorkingHours")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.inquiry.data.avgFirstReplySeconds")).isEqualTo(223200.0);
        assertThat(number(bossBoard, "$.inquiry.data.avgFirstReplyHours")).isEqualTo(62.0);
        // 商机没有单据汇率，按固定汇率折算：1000 USD × 7.1 = 7100 CNY，加权 100 × 7.1 = 710
        assertThat((String) JsonPath.read(bossBoard, "$.mainCurrency")).isEqualTo("CNY");
        assertThat(number(bossBoard, "$.opportunity.data.stages[0].exchangeRate")).isCloseTo(7.1, within(0.0001));
        assertThat(number(bossBoard, "$.opportunity.data.stages[0].mainCurrencyExpectedAmount")).isCloseTo(7100.0, within(0.001));
        assertThat(number(bossBoard, "$.opportunity.data.stages[0].mainCurrencyWeightedAmount")).isCloseTo(710.0, within(0.001));
        assertThat(number(bossBoard, "$.opportunity.data.mainCurrencyExpectedAmount")).isCloseTo(7100.0, within(0.001));
        assertThat(number(bossBoard, "$.opportunity.data.mainCurrencyWeightedAmount")).isCloseTo(710.0, within(0.001));
        assertThat(JsonPath.<List<?>>read(bossBoard, "$.opportunity.data.unconvertedCurrencies")).isEmpty();
        // 订单、回款按单据锁定的汇率折算：2000 × 7.2 = 14400；600 × 7.21 = 4326；应收 14400 − 4326 = 10074
        assertThat(number(bossBoard, "$.orderPerformance.data.periodApprovedOrders[0].mainCurrencyAmount"))
                .isCloseTo(14400.0, within(0.001));
        assertThat(number(bossBoard, "$.orderPerformance.data.mainCurrencyTotalAmount")).isCloseTo(14400.0, within(0.001));
        assertThat(number(bossBoard, "$.receipt.data.periodApprovedReceipts[0].mainCurrencyAmount"))
                .isCloseTo(4326.0, within(0.001));
        assertThat(number(bossBoard, "$.receipt.data.mainCurrencyTotalAmount")).isCloseTo(4326.0, within(0.001));
        assertThat(number(bossBoard, "$.receivable.data.items[0].mainCurrencyReceivableAmount"))
                .isCloseTo(10074.0, within(0.001));
        assertThat(number(bossBoard, "$.receivable.data.mainCurrencyTotalAmount")).isCloseTo(10074.0, within(0.001));
        // 按业绩归属部门统计：订单没有单独指定业绩归属，按建单人所在部门归集，部门名称由部门接口补齐
        assertThat(JsonPath.<List<?>>read(bossBoard, "$.orderPerformance.data.deptAmountRanking")).hasSize(1);
        assertThat((String) JsonPath.read(bossBoard, "$.orderPerformance.data.deptAmountRanking[0].deptId"))
                .isEqualTo(Long.toString(boardDept));
        assertThat((String) JsonPath.read(bossBoard, "$.orderPerformance.data.deptAmountRanking[0].deptName"))
                .isEqualTo("看板事业部");
        assertThat(number(bossBoard, "$.orderPerformance.data.deptAmountRanking[0].amount"))
                .isCloseTo(14400.0, within(0.001));
        // 客户画像：按国家、来源各分布 1 个
        assertThat((String) JsonPath.read(bossBoard, "$.customer.data.countryDistribution[0].label")).isEqualTo("DE");
        assertThat((String) JsonPath.read(bossBoard, "$.customer.data.countryDistribution[1].label")).isEqualTo("NL");
        assertThat((String) JsonPath.read(bossBoard, "$.customer.data.sourceDistribution[0].label")).isEqualTo("EXHIBITION");
        assertThat((String) JsonPath.read(bossBoard, "$.customer.data.sourceDistribution[1].label")).isEqualTo("INQUIRY");
        // 跟进完成率：2 个到期计划、完成 1 个 -> 50%
        assertThat(number(bossBoard, "$.followUpCompletion.data.dueCount")).isEqualTo(2.0);
        assertThat(number(bossBoard, "$.followUpCompletion.data.doneCount")).isEqualTo(1.0);
        assertThat(number(bossBoard, "$.followUpCompletion.data.completionRate")).isCloseTo(50.0, within(0.001));
        // 公海周转：此时还没有退回与领取
        assertThat(number(bossBoard, "$.poolTurnover.data.recycledCount")).isEqualTo(0.0);
        assertThat(number(bossBoard, "$.poolTurnover.data.claimedCount")).isEqualTo(0.0);

        // 7. 业务员（仅本人范围）：每张卡片都只剩自己负责的记录
        String sales1Board = getDashboard(sales1.token(), rangeStart, rangeEnd);
        assertThat(number(sales1Board, "$.inquiry.data.createdCount")).isEqualTo(2.0);
        assertThat(number(sales1Board, "$.inquiry.data.ignoredCount")).isEqualTo(1.0);
        assertThat(number(sales1Board, "$.inquiry.data.validCount")).isEqualTo(1.0);
        assertThat(JsonPath.<List<?>>read(sales1Board, "$.opportunity.data.stages")).hasSize(1);
        assertThat(number(sales1Board, "$.opportunity.data.wonCount")).isEqualTo(0.0);
        assertThat(number(sales1Board, "$.opportunity.data.lostCount")).isEqualTo(1.0);
        assertThat(number(sales1Board, "$.opportunity.data.winRate")).isEqualTo(0.0);
        assertThat(JsonPath.<List<?>>read(sales1Board, "$.orderPerformance.data.orderAmountRanking")).hasSize(1);
        assertThat((String) JsonPath.read(sales1Board, "$.orderPerformance.data.orderAmountRanking[0].ownerUserId"))
                .isEqualTo(Long.toString(sales1.id()));
        assertThat(JsonPath.<List<?>>read(sales1Board, "$.receivable.data.items")).hasSize(1);
        assertThat(number(sales1Board, "$.receivable.data.items[0].receivableAmount")).isCloseTo(1400.0, within(0.001));
        assertThat(number(sales1Board, "$.receivable.data.items[0].mainCurrencyReceivableAmount"))
                .isCloseTo(10074.0, within(0.001));
        // 跟进完成率只看自己的计划：1 个到期、已完成 -> 100%；客户画像只剩自己的客户
        assertThat(number(sales1Board, "$.inquiry.data.avgFirstReplyWorkingSeconds")).isEqualTo(3600.0);
        assertThat(number(sales1Board, "$.followUpCompletion.data.dueCount")).isEqualTo(1.0);
        assertThat(number(sales1Board, "$.followUpCompletion.data.doneCount")).isEqualTo(1.0);
        assertThat(number(sales1Board, "$.followUpCompletion.data.completionRate")).isEqualTo(100.0);
        assertThat(JsonPath.<List<?>>read(sales1Board, "$.customer.data.countryDistribution")).hasSize(1);
        assertThat((String) JsonPath.read(sales1Board, "$.customer.data.countryDistribution[0].label")).isEqualTo("DE");
        assertThat(number(sales1Board, "$.customer.data.newCustomerCount")).isEqualTo(1.0);

        String sales2Board = getDashboard(sales2.token(), rangeStart, rangeEnd);
        assertThat(number(sales2Board, "$.inquiry.data.createdCount")).isEqualTo(1.0);
        assertThat(number(sales2Board, "$.inquiry.data.validCount")).isEqualTo(0.0);
        assertThat(number(sales2Board, "$.inquiry.data.validRate")).isEqualTo(0.0);
        assertThat(JsonPath.<List<?>>read(sales2Board, "$.opportunity.data.stages")).isEmpty();
        assertThat(number(sales2Board, "$.opportunity.data.wonCount")).isEqualTo(1.0);
        assertThat(number(sales2Board, "$.opportunity.data.winRate")).isCloseTo(100.0, within(0.001));
        assertThat(JsonPath.<List<?>>read(sales2Board, "$.orderPerformance.data.periodApprovedOrders")).isEmpty();
        assertThat(JsonPath.<List<?>>read(sales2Board, "$.receipt.data.receiptAmountRanking")).isEmpty();
        assertThat(JsonPath.<List<?>>read(sales2Board, "$.receivable.data.items")).isEmpty();
        assertThat(number(sales2Board, "$.customer.data.newCustomerCount")).isEqualTo(1.0);
        // sales2 的计划到期了但没有跟进 -> 0%
        assertThat(number(sales2Board, "$.followUpCompletion.data.dueCount")).isEqualTo(1.0);
        assertThat(number(sales2Board, "$.followUpCompletion.data.doneCount")).isEqualTo(0.0);
        assertThat(number(sales2Board, "$.followUpCompletion.data.completionRate")).isEqualTo(0.0);
        assertThat((String) JsonPath.read(sales2Board, "$.customer.data.sourceDistribution[0].label")).isEqualTo("INQUIRY");

        // 业务主管（本部门及下级范围）：跟进计划按记录人当时的所属部门过滤，能看到整个部门的计划
        String managerBoard = getDashboard(manager.token(), rangeStart, rangeEnd);
        assertThat(number(managerBoard, "$.followUpCompletion.data.dueCount")).isEqualTo(2.0);
        assertThat(number(managerBoard, "$.followUpCompletion.data.doneCount")).isEqualTo(1.0);

        // 8. 只有看板入口权限的账号：接口可以访问，但每张卡片都标记为无权查看且不带数据
        String viewerBoard = getDashboard(viewer.token(), rangeStart, rangeEnd);
        for (String card : cards) {
            assertThat(JsonPath.<Boolean>read(viewerBoard, "$." + card + ".permitted"))
                    .as("没有业务域查询权限时卡片 %s 应标记为无权查看", card).isFalse();
            assertThat((Object) JsonPath.read(viewerBoard, "$." + card + ".data")).isNull();
        }

        // 9. 跟单有订单查询权限但没有回款查询权限：订单卡片可查看，回款与应收卡片无权查看
        String merchandiserBoard = getDashboard(merchandiser.token(), rangeStart, rangeEnd);
        assertThat(JsonPath.<Boolean>read(merchandiserBoard, "$.orderPerformance.permitted")).isTrue();
        assertThat(JsonPath.<Boolean>read(merchandiserBoard, "$.receipt.permitted")).isFalse();
        assertThat(JsonPath.<Boolean>read(merchandiserBoard, "$.receivable.permitted")).isFalse();
        // 跟单有跟进查询权限：能看跟进完成率，但只统计本人登记的计划（这里是 0）
        assertThat(JsonPath.<Boolean>read(merchandiserBoard, "$.followUpCompletion.permitted")).isTrue();
        assertThat(number(merchandiserBoard, "$.followUpCompletion.data.dueCount")).isEqualTo(0.0);

        // 10. 不传时间时默认统计最近 30 天；时间格式不合法或开始时间不早于结束时间时报参数错误
        String defaultBoard = getDashboard(sales1.token(), null, null);
        assertThat((String) JsonPath.read(defaultBoard, "$.startTime")).isNotBlank();
        assertThat((String) JsonPath.read(defaultBoard, "$.endTime")).isNotBlank();
        assertThat(number(defaultBoard, "$.customer.data.newCustomerCount")).isEqualTo(1.0);

        mvc.perform(get("/admin-api/statistics/dashboard")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("startTime", rangeEnd)
                        .param("endTime", rangeStart))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/admin-api/statistics/dashboard")
                        .header("Authorization", "Bearer " + sales1.token())
                        .param("startTime", "2026-11-01"))
                .andExpect(status().isBadRequest());

        // 11. 公海周转按流水的原负责人、领取人结合数据范围过滤：sales2 退回一个客户，sales1 把它领走
        long recycledCustomer = createCustomerByAdmin("Dashboard Gamma Ltd", sales2.id());
        mvc.perform(post("/admin-api/customer/pool/put-back")
                        .header("Authorization", "Bearer " + sales2.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\",\"reason\":\"看板：客户暂无采购计划\"}".formatted(recycledCustomer)))
                .andExpect(status().isOk());
        mvc.perform(post("/admin-api/customer/pool/claim")
                        .header("Authorization", "Bearer " + sales1.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"customerId\":\"%d\"}".formatted(recycledCustomer)))
                .andExpect(status().isOk());

        // 老板看全公司：回收 1（手动退回）、领取 1；领取的客户尚未成交
        String bossPoolBoard = getDashboard(adminToken, rangeStart, rangeEnd);
        assertThat(number(bossPoolBoard, "$.poolTurnover.data.recycledCount")).isEqualTo(1.0);
        assertThat(number(bossPoolBoard, "$.poolTurnover.data.putBackCount")).isEqualTo(1.0);
        assertThat(number(bossPoolBoard, "$.poolTurnover.data.autoRecycledCount")).isEqualTo(0.0);
        assertThat(number(bossPoolBoard, "$.poolTurnover.data.claimedCount")).isEqualTo(1.0);
        assertThat(number(bossPoolBoard, "$.poolTurnover.data.claimedThenDealtCount")).isEqualTo(0.0);
        // 业务员只看自己的：sales1 只有领取，sales2 只有退回
        String sales1PoolBoard = getDashboard(sales1.token(), rangeStart, rangeEnd);
        assertThat(number(sales1PoolBoard, "$.poolTurnover.data.recycledCount")).isEqualTo(0.0);
        assertThat(number(sales1PoolBoard, "$.poolTurnover.data.claimedCount")).isEqualTo(1.0);
        String sales2PoolBoard = getDashboard(sales2.token(), rangeStart, rangeEnd);
        assertThat(number(sales2PoolBoard, "$.poolTurnover.data.recycledCount")).isEqualTo(1.0);
        assertThat(number(sales2PoolBoard, "$.poolTurnover.data.claimedCount")).isEqualTo(0.0);
        // 业务主管看本部门：退回与领取都能看到
        String managerPoolBoard = getDashboard(manager.token(), rangeStart, rangeEnd);
        assertThat(number(managerPoolBoard, "$.poolTurnover.data.recycledCount")).isEqualTo(1.0);
        assertThat(number(managerPoolBoard, "$.poolTurnover.data.claimedCount")).isEqualTo(1.0);
    }

    @Test
    void currencyConfigIsSetOnceAndOnlyBossCanMaintainIt() throws Exception {
        // 1. 验证 V31 迁移：系统管理下的“币种与汇率”页面与维护按钮，默认只授予 BOSS
        Integer currencyMenus = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_menu WHERE id IN (125, 126) AND deleted_millis = 0"
                        + " AND perms IN ('system:currency:query', 'system:currency:update')",
                Integer.class);
        assertThat(currencyMenus).isEqualTo(2);
        Integer currencyGrants = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_role_menu WHERE menu_id IN (125, 126) AND role_id = 1 AND deleted_millis = 0",
                Integer.class);
        assertThat(currencyGrants).isEqualTo(2);

        // 币种设置全局只有一份。主币种一旦设置不能修改，这里把它清回未设置状态，保证首次设置的流程不受其他用例影响
        jdbcTemplate.update("DELETE FROM sys_currency_rate");
        jdbcTemplate.update("UPDATE sys_currency_config SET main_currency = NULL WHERE id = 1");

        // 2. 非 BOSS 既不能查看也不能维护
        long deptId = createDept("币种设置事业部", 100L);
        StaffAccount sales = createStaff("currency_s1", "币种业务员", deptId, List.of(3L));
        mvc.perform(get("/admin-api/system/currency-config/get")
                        .header("Authorization", "Bearer " + sales.token()))
                .andExpect(status().isForbidden());
        mvc.perform(put("/admin-api/system/currency-config/update")
                        .header("Authorization", "Bearer " + sales.token())
                        .contentType(APPLICATION_JSON)
                        .content("{\"mainCurrency\":\"USD\"}"))
                .andExpect(status().isForbidden());

        // 3. 未设置主币种：主币种为空、没有固定汇率；汇率都相对主币种，所以不能先维护汇率
        String initial = getCurrencyConfig();
        assertThat((Object) JsonPath.read(initial, "$.mainCurrency")).isNull();
        assertThat(JsonPath.<List<?>>read(initial, "$.fixedRates")).isEmpty();
        updateCurrencyConfig("{\"fixedRates\":[{\"currency\":\"USD\",\"rate\":7.1}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.CURRENCY_MAIN_REQUIRED.code()));

        // 4. 首次设置：币种大小写不敏感，汇率统一成 6 位小数并按币种排序；再查与看板都读到同一份设置
        String saved = updateCurrencyConfig(
                        "{\"mainCurrency\":\"cny\",\"fixedRates\":[{\"currency\":\"USD\",\"rate\":7.1},{\"currency\":\"eur\",\"rate\":7.8}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainCurrency").value("CNY"))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<?>>read(saved, "$.fixedRates")).hasSize(2);
        assertThat((String) JsonPath.read(saved, "$.fixedRates[0].currency")).isEqualTo("EUR");
        assertThat((String) JsonPath.read(saved, "$.fixedRates[1].currency")).isEqualTo("USD");
        assertThat(number(saved, "$.fixedRates[1].rate")).isCloseTo(7.1, within(0.000001));
        String reloaded = getCurrencyConfig();
        assertThat((String) JsonPath.read(reloaded, "$.mainCurrency")).isEqualTo("CNY");
        assertThat(number(reloaded, "$.fixedRates[0].rate")).isCloseTo(7.8, within(0.000001));
        assertThat((String) JsonPath.read(getDashboard(adminToken, null, null), "$.mainCurrency")).isEqualTo("CNY");

        // 5. 主币种不能修改；重复提交同一币种不算修改；固定汇率传了就整体替换
        updateCurrencyConfig("{\"mainCurrency\":\"USD\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.CURRENCY_MAIN_ALREADY_SET.code()));
        updateCurrencyConfig("{\"mainCurrency\":\"CNY\",\"fixedRates\":[{\"currency\":\"USD\",\"rate\":7.200000}]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainCurrency").value("CNY"))
                .andExpect(jsonPath("$.fixedRates.length()").value(1));
        assertThat(number(getCurrencyConfig(), "$.fixedRates[0].rate")).isCloseTo(7.2, within(0.000001));
        // 清空后主币种仍然保留
        updateCurrencyConfig("{\"fixedRates\":[]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fixedRates.length()").value(0));
        assertThat((String) JsonPath.read(getCurrencyConfig(), "$.mainCurrency")).isEqualTo("CNY");

        // 6. 校验：汇率不能包含主币种自身；币种须为真实存在的 ISO 4217 代码；同一币种不能重复；汇率必须大于 0
        updateCurrencyConfig("{\"fixedRates\":[{\"currency\":\"USD\",\"rate\":7.2},{\"currency\":\"CNY\",\"rate\":1}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.CURRENCY_RATE_FOR_MAIN.code()));
        updateCurrencyConfig("{\"fixedRates\":[{\"currency\":\"RMB\",\"rate\":1}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.CURRENCY_CODE_INVALID.code()));
        updateCurrencyConfig("{\"fixedRates\":[{\"currency\":\"USD\",\"rate\":7.2},{\"currency\":\"USD\",\"rate\":7.3}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(SystemErrorCodes.CURRENCY_RATE_DUPLICATED.code()));
        updateCurrencyConfig("{\"fixedRates\":[{\"currency\":\"USD\",\"rate\":0}]}")
                .andExpect(status().isBadRequest());
        // 校验失败不落库：固定汇率仍是空
        assertThat(JsonPath.<List<?>>read(getCurrencyConfig(), "$.fixedRates")).isEmpty();
    }

    private String getCurrencyConfig() throws Exception {
        return mvc.perform(get("/admin-api/system/currency-config/get")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private ResultActions updateCurrencyConfig(String body) throws Exception {
        return mvc.perform(put("/admin-api/system/currency-config/update")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(APPLICATION_JSON)
                .content(body));
    }

    /** 以指定账号调用基础看板并返回响应 JSON；时间为空时不传该参数。 */
    private String getDashboard(String token, String startTime, String endTime) throws Exception {
        var request = get("/admin-api/statistics/dashboard").header("Authorization", "Bearer " + token);
        if (startTime != null) {
            request.param("startTime", startTime);
        }
        if (endTime != null) {
            request.param("endTime", endTime);
        }
        return mvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static double number(String json, String path) {
        return ((Number) JsonPath.read(json, path)).doubleValue();
    }

    /**
     * 把企业币种设置整理成主币种 CNY、固定汇率 rateJson 描述的状态。
     * 主币种只能设置一次：尚未设置时连同汇率一起首次设置，已经设置过时只整体替换汇率。
     */
    private void ensureMainCurrencyCnyWithRates(String rateJson) throws Exception {
        String current = mvc.perform(get("/admin-api/system/currency-config/get")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String mainCurrency = JsonPath.read(current, "$.mainCurrency");
        assertThat(mainCurrency).as("看板用例要求主币种为 CNY 或尚未设置，实际：%s", mainCurrency).isIn(null, "CNY");
        mvc.perform(put("/admin-api/system/currency-config/update")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"mainCurrency\":\"CNY\",\"fixedRates\":[%s]}".formatted(rateJson)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainCurrency").value("CNY"));
    }

    /** 新建一条跟进记录；followUpTime、nextContactTime 为空时由服务端取当前时刻、不登记下次联系时间。 */
    private void createDashboardFollowUp(
            String token, long customerId, String content, String followUpTime, String nextContactTime) throws Exception {
        String body = """
                {
                  "bizType": "customer",
                  "bizId": "%d",
                  "followUpWay": "EMAIL",
                  "content": "%s",
                  "followUpTime": %s,
                  "nextContactTime": %s
                }
                """.formatted(customerId, content,
                followUpTime == null ? "null" : "\"" + followUpTime + "\"",
                nextContactTime == null ? "null" : "\"" + nextContactTime + "\"");
        mvc.perform(post("/admin-api/activity/follow-up/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }

    /** 自 from 起（含）第一个周五 20:00（上海时间，对应 UTC 周五 12:00）。 */
    private static Instant firstFridayEveningFrom(String from) {
        ZoneId shanghai = ZoneId.of("Asia/Shanghai");
        ZonedDateTime fridayEvening = Instant.parse(from).atZone(shanghai).toLocalDate()
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
                .atTime(20, 0)
                .atZone(shanghai);
        return fridayEvening.toInstant();
    }

    /** 把时刻格式化为 UTC 的 DATETIME 字面量；集成库的会话时区固定为 UTC，原样写入即为同一时刻。 */
    private static String utcDateTime(Instant instant) {
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneOffset.UTC).format(instant);
    }

    /** 新建一条手动录入的询盘（归录入人负责），返回询盘 ID。 */
    private long createManualInquiry(String token, String subject, String content, String email) throws Exception {
        String body = mvc.perform(post("/admin-api/inquiry/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"source": "MANUAL", "subject": "%s", "content": "%s", "email": "%s"}
                                """.formatted(subject, content, email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(JsonPath.read(body, "$.id"));
    }

    /**
     * 模拟“父记录正在被删除、事务还没提交”的窗口：
     * 先在一个未提交的事务里执行父记录删除请求（删除已做完、行锁一直握着），再从另一个线程发起子单据写入请求，
     * 等子单据请求发出后才提交删除事务。子单据写入必须等删除提交之后才能继续，这里返回它的响应供各用例断言。
     */
    private ApiResult raceChildWriteAgainstParentDelete(
            MockHttpServletRequestBuilder parentDelete, MockHttpServletRequestBuilder childWrite) throws Exception {
        CountDownLatch parentDeletedUncommitted = new CountDownLatch(1);
        CountDownLatch childStarted = new CountDownLatch(1);
        AtomicLong parentCommitAt = new AtomicLong();
        AtomicReference<ApiResult> childResult = new AtomicReference<>();

        try (var executor = Executors.newSingleThreadExecutor()) {
            Future<Long> childFinishedAt = executor.submit(() -> {
                await(parentDeletedUncommitted, "父记录删除必须先执行完");
                childStarted.countDown();
                childResult.set(performUnchecked(childWrite));
                return System.nanoTime();
            });
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                ApiResult parentResult = performUnchecked(parentDelete);
                assertThat(parentResult.status())
                        .as("父记录删除请求必须成功，响应：%s", parentResult.body())
                        .isEqualTo(200);
                parentDeletedUncommitted.countDown();
                await(childStarted, "子单据写入请求必须及时发出");
                // 留出时间让子单据请求走到父行锁上等待
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(800));
                parentCommitAt.set(System.nanoTime());
            });
            assertThat(childFinishedAt.get(20, TimeUnit.SECONDS))
                    .as("子单据写入必须等父记录删除提交后才返回")
                    .isGreaterThan(parentCommitAt.get());
        }
        return childResult.get();
    }

    private static void await(CountDownLatch latch, String message) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).as(message).isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private ApiResult performUnchecked(MockHttpServletRequestBuilder request) {
        try {
            var response = mvc.perform(request).andReturn().getResponse();
            return new ApiResult(response.getStatus(), response.getContentAsString());
        } catch (Exception e) {
            throw new IllegalStateException("请求执行失败", e);
        }
    }

    /** 新建线索并直接转化，返回线索 ID 与转化生成的客户 ID（该客户归线索负责人）。 */
    private TransformedLead transformNewLead(String token, String leadName) throws Exception {
        String leadJson = mvc.perform(post("/admin-api/lead/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\": \"%s\", \"source\": \"EXHIBITION\"}".formatted(leadName)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long leadId = Long.parseLong(JsonPath.read(leadJson, "$.id"));
        String transformJson = mvc.perform(post("/admin-api/lead/transform")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content("{\"leadId\": \"%d\"}".formatted(leadId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new TransformedLead(leadId, Long.parseLong(JsonPath.read(transformJson, "$.customerId")));
    }

    private record TransformedLead(long leadId, long customerId) {
    }

    private record ApiResult(int status, String body) {

        int code() {
            return ((Number) JsonPath.read(body, "$.code")).intValue();
        }
    }

    private void assertPageCustomerIds(String token, String sceneType, List<Long> expectedIds) throws Exception {
        var req = get("/admin-api/customer/page")
                .header("Authorization", "Bearer " + token)
                .param("pageNo", "1")
                .param("pageSize", "20");
        if (sceneType != null) {
            req.param("sceneType", sceneType);
        }
        String body = mvc.perform(req)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(expectedIds.size()))
                .andExpect(jsonPath("$.list.length()").value(expectedIds.size()))
                .andReturn().getResponse().getContentAsString();
        List<String> actualIds = JsonPath.read(body, "$.list[*].id");
        assertThat(actualIds).containsExactlyElementsOf(
                expectedIds.stream().map(id -> Long.toString(id)).toList());
    }

    private long createDept(String name, long parentId) throws Exception {
        String body = mvc.perform(post("/admin-api/system/dept/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"parentId\":\"%d\",\"sort\":1,\"status\":0}".formatted(name, parentId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(JsonPath.read(body, "$.id"));
    }

    private long createCustomRoleWithScope(String code, String name, int dataScope,
                                           List<Long> customDeptIds, List<String> menuIds) throws Exception {
        String roleJson = mvc.perform(post("/admin-api/system/role/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"code\":\"%s\",\"name\":\"%s\",\"sort\":1}".formatted(code, name)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long roleId = Long.parseLong(JsonPath.read(roleJson, "$.id"));

        String menusJson = String.join(",", menuIds.stream().map(id -> "\"" + id + "\"").toList());
        mvc.perform(put("/admin-api/system/role/assign-menu")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"roleId\":\"%d\",\"expectedMenuIds\":[],\"menuIds\":[%s]}".formatted(roleId, menusJson)))
                .andExpect(status().isOk());

        String deptsJson = String.join(",", customDeptIds.stream().map(id -> "\"" + id + "\"").toList());
        mvc.perform(put("/admin-api/system/role/assign-data-scope-dept")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"roleId\":\"%d\",\"dataScope\":%d,\"deptIds\":[%s]}".formatted(roleId, dataScope, deptsJson)))
                .andExpect(status().isOk());
        return roleId;
    }

    private StaffAccount createStaff(String username, String nickname, long deptId, List<Long> roleIds) throws Exception {
        String created = mvc.perform(post("/admin-api/system/user/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "%s",
                                  "password": "Staff@123",
                                  "nickname": "%s",
                                  "deptId": "%d"
                                }
                                """.formatted(username, nickname, deptId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long userId = Long.parseLong(JsonPath.read(created, "$.id"));
        String rolesJson = String.join(",", roleIds.stream().map(id -> "\"" + id + "\"").toList());
        mvc.perform(put("/admin-api/system/permission/assign-user-role")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"userId\":\"%d\",\"expectedRoleIds\":[],\"roleIds\":[%s]}".formatted(userId, rolesJson)))
                .andExpect(status().isOk());

        String firstToken = login(username, "Staff@123");
        mvc.perform(put("/admin-api/system/user/update-password")
                        .header("Authorization", "Bearer " + firstToken)
                        .contentType(APPLICATION_JSON)
                        .content("{\"oldPassword\":\"Staff@123\",\"newPassword\":\"Staff@456\"}"))
                .andExpect(status().isOk());
        String activeToken = login(username, "Staff@456");
        return new StaffAccount(userId, activeToken);
    }

    private long createCustomerByAdmin(String name, long ownerUserId) throws Exception {
        String body = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "ownerUserId": "%d"
                                }
                                """.formatted(name, ownerUserId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(JsonPath.read(body, "$.id"));
    }

    /** 清空会引用客户、产品、商机、报价单、销售订单的业务表，供删除保护用例使用（每个用例自行重建所需数据）。 */
    private void clearReferencingDocuments() {
        for (String table : List.of("crm_customer_owner_record", "crm_customer_claim_log",
                "crm_receipt", "crm_receipt_plan", "crm_order_item", "crm_order",
                "crm_quotation_item", "crm_quotation", "crm_opportunity_item", "crm_opportunity",
                "crm_inquiry", "crm_lead", "crm_follow_up", "crm_activity_task",
                "crm_product_price_tier", "crm_product", "crm_product_category",
                "crm_contact", "crm_customer")) {
            jdbcTemplate.update("DELETE FROM " + table);
        }
    }

    /** 新建一个基准价 10、底价 8 的简单产品（调用人需具备产品新建权限），返回产品 ID。 */
    private long createPlainProduct(String token) throws Exception {
        String categoryJson = mvc.perform(post("/admin-api/product/category/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"parentId": "0", "name": "删除保护测试分类", "code": "GUARD-DELETE", "sort": 1}
                                """))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long categoryId = Long.parseLong(JsonPath.read(categoryJson, "$.id"));
        String productJson = mvc.perform(post("/admin-api/product/create")
                        .header("Authorization", "Bearer " + token)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "sku": "guard-delete-sku",
                                  "name": "删除保护测试产品",
                                  "categoryId": "%d",
                                  "unit": "PCS",
                                  "moq": 1,
                                  "currency": "USD",
                                  "basePrice": 10.00,
                                  "floorPrice": 8.00,
                                  "costPrice": 5.00
                                }
                                """.formatted(categoryId)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(JsonPath.read(productJson, "$.id"));
    }

    private long createCustomerWithContactByAdmin(String name, long ownerUserId,
                                                  String email, String mobile) throws Exception {
        String body = mvc.perform(post("/admin-api/customer/create")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "%s",
                                  "ownerUserId": "%d",
                                  "primaryContact": {
                                    "name": "Contact of %s",
                                    "email": "%s",
                                    "mobile": "%s"
                                  }
                                }
                                """.formatted(name, ownerUserId, name, email, mobile)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(JsonPath.read(body, "$.id"));
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/admin-api/system/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private record StaffAccount(long id, String token) {
    }
}
