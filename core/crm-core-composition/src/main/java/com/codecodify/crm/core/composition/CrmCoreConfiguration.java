package com.codecodify.crm.core.composition;

import com.codecodify.crm.core.composition.security.SecurityConfiguration;
import com.codecodify.crm.core.composition.support.demo.DemoSeedConfiguration;
import com.codecodify.crm.core.composition.support.persistence.MybatisPlusConfiguration;
import com.codecodify.crm.core.composition.support.scheduling.SchedulingConfiguration;
import com.codecodify.crm.core.composition.support.web.MaskingResponseAdvice;
import com.codecodify.crm.core.composition.support.web.WebErrorResponseHandler;
import com.codecodify.crm.core.modules.activity.ActivityModuleConfiguration;
import com.codecodify.crm.core.modules.customer.CustomerModuleConfiguration;
import com.codecodify.crm.core.modules.infra.InfraModuleConfiguration;
import com.codecodify.crm.core.modules.inquiry.InquiryModuleConfiguration;
import com.codecodify.crm.core.modules.lead.LeadModuleConfiguration;
import com.codecodify.crm.core.modules.mail.MailModuleConfiguration;
import com.codecodify.crm.core.modules.opportunity.OpportunityModuleConfiguration;
import com.codecodify.crm.core.modules.order.OrderModuleConfiguration;
import com.codecodify.crm.core.modules.product.ProductModuleConfiguration;
import com.codecodify.crm.core.modules.quotation.QuotationModuleConfiguration;
import com.codecodify.crm.core.modules.receipt.ReceiptModuleConfiguration;
import com.codecodify.crm.core.modules.statistics.StatisticsModuleConfiguration;
import com.codecodify.crm.core.modules.system.SystemModuleConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@Import({SystemModuleConfiguration.class, InfraModuleConfiguration.class, CustomerModuleConfiguration.class,
        ActivityModuleConfiguration.class, ProductModuleConfiguration.class, LeadModuleConfiguration.class,
        InquiryModuleConfiguration.class, OpportunityModuleConfiguration.class, QuotationModuleConfiguration.class,
        OrderModuleConfiguration.class, ReceiptModuleConfiguration.class, StatisticsModuleConfiguration.class,
        MailModuleConfiguration.class,
        MybatisPlusConfiguration.class, SchedulingConfiguration.class, DemoSeedConfiguration.class,
        WebErrorResponseHandler.class, MaskingResponseAdvice.class, SecurityConfiguration.class})
public class CrmCoreConfiguration {
}
