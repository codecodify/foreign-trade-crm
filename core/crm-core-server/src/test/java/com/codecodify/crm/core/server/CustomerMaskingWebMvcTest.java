package com.codecodify.crm.core.server;

import com.codecodify.crm.core.modules.activity.followup.infrastructure.persistence.FollowUpPersistenceAdapter;
import com.codecodify.crm.core.modules.activity.task.infrastructure.persistence.ActivityTaskPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.inquiry.inbox.infrastructure.persistence.InquiryPersistenceAdapter;
import com.codecodify.crm.core.modules.lead.lead.infrastructure.persistence.LeadPersistenceAdapter;
import com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence.OpportunityPersistenceAdapter;
import com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence.ProductPersistenceAdapter;
import com.codecodify.crm.core.modules.quotation.quote.infrastructure.persistence.QuotationPersistenceAdapter;
import com.codecodify.crm.core.modules.product.category.infrastructure.persistence.ProductCategoryPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence.CustomerBlacklistPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.pool.infrastructure.persistence.CustomerPoolPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.ContactPersistenceAdapter;
import com.codecodify.crm.core.modules.customer.profile.infrastructure.persistence.CustomerPersistenceAdapter;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.sensitive.application.MaskingContextHolder;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 客户与联系人 HTTP 接口的脱敏模式（ALWAYS_MASKED / BY_PERMISSION）、CSV 导出打码与防遮罩回写 WebMvc 测试。
 */
@SpringBootTest(classes = CoreApplication.class, properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/customer_masking_web?connectTimeout=250",
        "spring.datasource.username=masking-check", "spring.datasource.password=masking-check",
        "spring.flyway.enabled=false"})
class CustomerMaskingWebMvcTest {

    private static final Instant NOW = Instant.parse("2026-11-21T08:00:00Z");

    private static final ContactView SAMPLE_CONTACT = new ContactView(
            6001L,
            5001L,
            "Hans Mueller",
            "Purchasing Director",
            "hans@acme-tools.de",
            "13812345678",
            "+86 13812345678",
            true,
            "主联系人",
            NOW);

    private static final CustomerView SAMPLE_CUSTOMER = new CustomerView(
            5001L,
            "Acme Tools GmbH",
            "https://www.acme-tools.de",
            "acme-tools.de",
            "DE",
            "B",
            "INQUIRY",
            "EXHIBITION",
            "VIP,Germany",
            10L,
            100L,
            NOW,
            null,
            null,
            null,
            0L,
            false,
            false,
            null,
            null,
            "展会重点客户",
            NOW,
            null,
            null);

    private static final LoginUser QUERY_ONLY = new LoginUser(
            10L, 100L,
            Set.of("customer:customer:query", "customer:contact:query", "customer:contact:create"),
            Set.of("SALES"), false);

    private static final LoginUser WITH_PLAIN_AND_EXPORT = new LoginUser(
            20L, 100L,
            Set.of("customer:customer:query", "customer:customer:export",
                    "customer:contact:query", "customer:contact:plain"),
            Set.of("SALES_MANAGER"), false);

    @Autowired
    WebApplicationContext context;
    @MockitoBean
    CustomerPersistenceAdapter customerPersistence;
    @MockitoBean
    ContactPersistenceAdapter contactPersistence;
    @MockitoBean
    CustomerBlacklistPersistenceAdapter blacklistPersistence;
    @MockitoBean
    CustomerPoolPersistenceAdapter poolPersistence;
    @MockitoBean
    FollowUpPersistenceAdapter followUpPersistence;
    @MockitoBean
    ActivityTaskPersistenceAdapter activityTaskPersistence;
    @MockitoBean
    ProductCategoryPersistenceAdapter productCategoryPersistence;
    @MockitoBean
    ProductPersistenceAdapter productPersistence;
    @MockitoBean
    LeadPersistenceAdapter leadPersistence;
    @MockitoBean
    InquiryPersistenceAdapter inquiryPersistence;
    @MockitoBean
    OpportunityPersistenceAdapter opportunityPersistence;
    @MockitoBean
    QuotationPersistenceAdapter quotationPersistence;
    @MockitoBean
    DataPermissionApi dataPermissionApi;
    @MockitoBean
    PlatformTransactionManager transactions;
    @MockitoBean
    AuthApplicationService authService;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Filter securityChain = context.getBean("springSecurityFilterChain", Filter.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(securityChain).build();
        MaskingContextHolder.clear();
        when(transactions.getTransaction(any())).thenAnswer(_ -> new SimpleTransactionStatus());
        when(authService.authenticate("query-only")).thenReturn(Optional.of(QUERY_ONLY));
        when(authService.authenticate("with-plain")).thenReturn(Optional.of(WITH_PLAIN_AND_EXPORT));

        when(customerPersistence.getCustomer(5001L)).thenReturn(Optional.of(SAMPLE_CUSTOMER));
        when(customerPersistence.getCustomerPage(any(), any()))
                .thenReturn(new CustomerPageView(1L, List.of(SAMPLE_CUSTOMER)));
        when(customerPersistence.listCustomersForExport(any(), any(), eq(2000)))
                .thenReturn(List.of(SAMPLE_CUSTOMER));
        when(contactPersistence.getContact(6001L)).thenReturn(Optional.of(SAMPLE_CONTACT));
        when(contactPersistence.findPrimaryByCustomerId(5001L)).thenReturn(Optional.of(SAMPLE_CONTACT));
        when(contactPersistence.findPrimariesByCustomerIds(List.of(5001L)))
                .thenReturn(Map.of(5001L, SAMPLE_CONTACT));
        when(contactPersistence.listByCustomerId(5001L)).thenReturn(List.of(SAMPLE_CONTACT));
        when(dataPermissionApi.getMyPermissionLevel(any())).thenReturn(0);
    }

    @Test
    void customerPageAndContactListAlwaysMaskEvenWhenUserHasPlainPermission() throws Exception {
        mvc.perform(get("/admin-api/customer/page")
                        .header("Authorization", "Bearer with-plain")
                        .param("plain", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.list[0].id").value("5001"))
                .andExpect(jsonPath("$.list[0].primaryContact.email").value("h***@acme-tools.de"))
                .andExpect(jsonPath("$.list[0].primaryContact.mobile").value("138****5678"))
                .andExpect(jsonPath("$.list[0].primaryContact.whatsapp").value("+86 138****5678"));

        mvc.perform(get("/admin-api/customer/contact/list-by-customer")
                        .header("Authorization", "Bearer with-plain")
                        .param("customerId", "5001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("6001"))
                .andExpect(jsonPath("$[0].email").value("h***@acme-tools.de"))
                .andExpect(jsonPath("$[0].mobile").value("138****5678"))
                .andExpect(jsonPath("$[0].whatsapp").value("+86 138****5678"));

        assertThat(MaskingContextHolder.getMode()).isEqualTo(MaskingMode.ALWAYS_MASKED);
        assertThat(context.getBean(HikariDataSource.class).isRunning()).isFalse();
    }

    @Test
    void customerGetAndContactGetRespectPlainPermission() throws Exception {
        mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer query-only")
                        .param("id", "5001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.myPermissionLevel").value(0))
                .andExpect(jsonPath("$.primaryContact.email").value("h***@acme-tools.de"))
                .andExpect(jsonPath("$.primaryContact.mobile").value("138****5678"))
                .andExpect(jsonPath("$.primaryContact.whatsapp").value("+86 138****5678"));

        mvc.perform(get("/admin-api/customer/get")
                        .header("Authorization", "Bearer with-plain")
                        .param("id", "5001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.primaryContact.email").value("hans@acme-tools.de"))
                .andExpect(jsonPath("$.primaryContact.mobile").value("13812345678"))
                .andExpect(jsonPath("$.primaryContact.whatsapp").value("+86 13812345678"));

        mvc.perform(get("/admin-api/customer/contact/get")
                        .header("Authorization", "Bearer query-only")
                        .param("id", "6001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("h***@acme-tools.de"))
                .andExpect(jsonPath("$.mobile").value("138****5678"))
                .andExpect(jsonPath("$.whatsapp").value("+86 138****5678"));

        mvc.perform(get("/admin-api/customer/contact/get")
                        .header("Authorization", "Bearer with-plain")
                        .param("id", "6001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("hans@acme-tools.de"))
                .andExpect(jsonPath("$.mobile").value("13812345678"))
                .andExpect(jsonPath("$.whatsapp").value("+86 13812345678"));
    }

    @Test
    void exportRequiresExportPermissionAndOutputsMaskedCsv() throws Exception {
        mvc.perform(get("/admin-api/customer/export")
                        .header("Authorization", "Bearer query-only"))
                .andExpect(status().isForbidden());

        byte[] body = mvc.perform(get("/admin-api/customer/export")
                        .header("Authorization", "Bearer with-plain"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();

        String csv = new String(body, StandardCharsets.UTF_8);
        assertThat(csv).contains("5001,Acme Tools GmbH,https://www.acme-tools.de,DE,B,INQUIRY,EXHIBITION,\"VIP,Germany\",10,false,Hans Mueller,h***@acme-tools.de,138****5678,+86 138****5678");
        assertThat(csv).doesNotContain("hans@acme-tools.de", "13812345678");
    }

    @Test
    void contactCreateRejectsMaskedAsteriskWithSpecificErrorCode() throws Exception {
        mvc.perform(post("/admin-api/customer/contact/create")
                        .header("Authorization", "Bearer query-only")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "customerId": "5001",
                                  "name": "Hans",
                                  "mobile": "138****5678"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(CustomerErrorCodes.CONTACT_MASKED_VALUE_REJECTED.code()));
    }
}
