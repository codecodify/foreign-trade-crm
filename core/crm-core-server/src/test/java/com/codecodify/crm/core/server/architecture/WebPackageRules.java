package com.codecodify.crm.core.server.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/** 可按业务子域根包复用的 HTTP 组织规则；允许职责包继续按真实用例分组。 */
public final class WebPackageRules {
    public static final String SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.system.support.web.binding";
    public static final String CUSTOMER_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.customer.support.web.binding";
    public static final String ACTIVITY_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.activity.support.web.binding";
    public static final String PRODUCT_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.product.support.web.binding";
    public static final String LEAD_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.lead.support.web.binding";
    public static final String INQUIRY_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.inquiry.support.web.binding";
    public static final String OPPORTUNITY_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.opportunity.support.web.binding";
    public static final String QUOTATION_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.quotation.support.web.binding";
    public static final String ORDER_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.order.support.web.binding";
    public static final String RECEIPT_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.receipt.support.web.binding";
    public static final String INFRA_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.infra.support.web.binding";
    public static final String MAIL_SUPPORT_BINDING =
            "com.codecodify.crm.core.modules.mail.support.web.binding";
    public static final String STRICT_INTEGER_DESERIALIZER =
            SUPPORT_BINDING + ".StrictIntegerDeserializer";
    public static final String STRICT_CUSTOMER_ID_DESERIALIZER =
            CUSTOMER_SUPPORT_BINDING + ".StrictCustomerIdDeserializer";
    public static final String STRICT_CUSTOMER_INTEGER_DESERIALIZER =
            CUSTOMER_SUPPORT_BINDING + ".StrictCustomerIntegerDeserializer";
    public static final String STRICT_ACTIVITY_ID_DESERIALIZER =
            ACTIVITY_SUPPORT_BINDING + ".StrictActivityIdDeserializer";
    public static final String STRICT_ACTIVITY_INTEGER_DESERIALIZER =
            ACTIVITY_SUPPORT_BINDING + ".StrictActivityIntegerDeserializer";
    public static final String STRICT_PRODUCT_ID_DESERIALIZER =
            PRODUCT_SUPPORT_BINDING + ".StrictProductIdDeserializer";
    public static final String STRICT_PRODUCT_INTEGER_DESERIALIZER =
            PRODUCT_SUPPORT_BINDING + ".StrictProductIntegerDeserializer";
    public static final String STRICT_LEAD_ID_DESERIALIZER =
            LEAD_SUPPORT_BINDING + ".StrictLeadIdDeserializer";
    public static final String STRICT_LEAD_INTEGER_DESERIALIZER =
            LEAD_SUPPORT_BINDING + ".StrictLeadIntegerDeserializer";
    public static final String STRICT_INQUIRY_ID_DESERIALIZER =
            INQUIRY_SUPPORT_BINDING + ".StrictInquiryIdDeserializer";
    public static final String STRICT_INQUIRY_INTEGER_DESERIALIZER =
            INQUIRY_SUPPORT_BINDING + ".StrictInquiryIntegerDeserializer";
    public static final String STRICT_OPPORTUNITY_ID_DESERIALIZER =
            OPPORTUNITY_SUPPORT_BINDING + ".StrictOpportunityIdDeserializer";
    public static final String STRICT_OPPORTUNITY_INTEGER_DESERIALIZER =
            OPPORTUNITY_SUPPORT_BINDING + ".StrictOpportunityIntegerDeserializer";
    public static final String STRICT_QUOTATION_ID_DESERIALIZER =
            QUOTATION_SUPPORT_BINDING + ".StrictQuotationIdDeserializer";
    public static final String STRICT_QUOTATION_INTEGER_DESERIALIZER =
            QUOTATION_SUPPORT_BINDING + ".StrictQuotationIntegerDeserializer";
    public static final String STRICT_ORDER_ID_DESERIALIZER =
            ORDER_SUPPORT_BINDING + ".StrictOrderIdDeserializer";
    public static final String STRICT_ORDER_INTEGER_DESERIALIZER =
            ORDER_SUPPORT_BINDING + ".StrictOrderIntegerDeserializer";
    public static final String STRICT_RECEIPT_ID_DESERIALIZER =
            RECEIPT_SUPPORT_BINDING + ".StrictReceiptIdDeserializer";
    public static final String STRICT_RECEIPT_INTEGER_DESERIALIZER =
            RECEIPT_SUPPORT_BINDING + ".StrictReceiptIntegerDeserializer";
    public static final String STRICT_INFRA_ID_DESERIALIZER =
            INFRA_SUPPORT_BINDING + ".StrictInfraIdDeserializer";
    public static final String STRICT_MAIL_ID_DESERIALIZER =
            MAIL_SUPPORT_BINDING + ".StrictMailIdDeserializer";
    public static final String STRICT_MAIL_INTEGER_DESERIALIZER =
            MAIL_SUPPORT_BINDING + ".StrictMailIntegerDeserializer";
    private static final Set<String> REQUEST_JSON_TYPES = Set.of(
            "tools.jackson.databind.KeyDeserializer$None",
            "tools.jackson.databind.ValueDeserializer$None",
            "tools.jackson.databind.util.Converter$None",
            STRICT_INTEGER_DESERIALIZER,
            STRICT_CUSTOMER_ID_DESERIALIZER,
            STRICT_CUSTOMER_INTEGER_DESERIALIZER,
            STRICT_ACTIVITY_ID_DESERIALIZER,
            STRICT_ACTIVITY_INTEGER_DESERIALIZER,
            STRICT_PRODUCT_ID_DESERIALIZER,
            STRICT_PRODUCT_INTEGER_DESERIALIZER,
            STRICT_LEAD_ID_DESERIALIZER,
            STRICT_LEAD_INTEGER_DESERIALIZER,
            STRICT_INQUIRY_ID_DESERIALIZER,
            STRICT_INQUIRY_INTEGER_DESERIALIZER,
            STRICT_OPPORTUNITY_ID_DESERIALIZER,
            STRICT_OPPORTUNITY_INTEGER_DESERIALIZER,
            STRICT_QUOTATION_ID_DESERIALIZER,
            STRICT_QUOTATION_INTEGER_DESERIALIZER,
            STRICT_ORDER_ID_DESERIALIZER,
            STRICT_ORDER_INTEGER_DESERIALIZER,
            STRICT_RECEIPT_ID_DESERIALIZER,
            STRICT_RECEIPT_INTEGER_DESERIALIZER,
            STRICT_INFRA_ID_DESERIALIZER,
            STRICT_MAIL_ID_DESERIALIZER,
            STRICT_MAIL_INTEGER_DESERIALIZER);

    private WebPackageRules() {
    }

    public static void checkLayout(JavaClasses production, String webRoot) {
        // 总入口非空，避免根包拼写错误导致整组约束被跳过。
        classes().that().resideInAPackage(webRoot + "..")
                .should().resideInAnyPackage(webRoot, webRoot + ".controller..", webRoot + ".request..",
                        webRoot + ".response..", webRoot + ".binding..").check(production);
        // 控制器可以保留根包，也可以在确有多个入口时统一归 controller/。
        classes().that().resideInAnyPackage(webRoot, webRoot + ".controller..")
                .and().areTopLevelClasses().should().haveSimpleNameEndingWith("Controller")
                .allowEmptyShould(true).check(production);
        classes().that().resideInAPackage(webRoot + "..").and().areTopLevelClasses()
                .and().haveSimpleNameEndingWith("Controller")
                .should().resideInAnyPackage(webRoot, webRoot + ".controller..")
                .allowEmptyShould(true).check(production);
        classes().that().resideInAPackage(webRoot + "..").and().areTopLevelClasses()
                .and().haveSimpleNameEndingWith("Request")
                .should().resideInAPackage(webRoot + ".request..")
                .allowEmptyShould(true).check(production);
        classes().that().resideInAPackage(webRoot + "..").and().areTopLevelClasses()
                .and().haveSimpleNameEndingWith("Response")
                .should().resideInAPackage(webRoot + ".response..")
                .allowEmptyShould(true).check(production);
        // 同包内的辅助枚举和嵌套条目不强求 Request/Response 后缀，但仍受依赖规则约束。
    }

    public static void checkModels(JavaClasses production, String webRoot, String dtoRoot,
                                   Set<String> additionalResponseTypes) {
        classes().that().resideInAPackage(webRoot + ".request..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", webRoot + ".request", webRoot + ".binding",
                                SUPPORT_BINDING, CUSTOMER_SUPPORT_BINDING, ACTIVITY_SUPPORT_BINDING,
                                PRODUCT_SUPPORT_BINDING, LEAD_SUPPORT_BINDING, INQUIRY_SUPPORT_BINDING,
                                OPPORTUNITY_SUPPORT_BINDING, QUOTATION_SUPPORT_BINDING, ORDER_SUPPORT_BINDING,
                                RECEIPT_SUPPORT_BINDING, INFRA_SUPPORT_BINDING, MAIL_SUPPORT_BINDING, dtoRoot,
                                "jakarta.validation", "tools.jackson.databind.annotation"), REQUEST_JSON_TYPES))
                .allowEmptyShould(true).check(production);
        classes().that().resideInAPackage(webRoot + ".response..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", webRoot + ".response", SUPPORT_BINDING, CUSTOMER_SUPPORT_BINDING,
                                ACTIVITY_SUPPORT_BINDING, PRODUCT_SUPPORT_BINDING, LEAD_SUPPORT_BINDING,
                                INQUIRY_SUPPORT_BINDING, OPPORTUNITY_SUPPORT_BINDING, QUOTATION_SUPPORT_BINDING,
                                ORDER_SUPPORT_BINDING, RECEIPT_SUPPORT_BINDING, INFRA_SUPPORT_BINDING,
                                MAIL_SUPPORT_BINDING, dtoRoot),
                        additionalResponseTypes))
                .allowEmptyShould(true).check(production);
    }

    public static void checkBinding(JavaClasses production, String webRoot, String dtoRoot) {
        classes().that().resideInAPackage(webRoot + ".binding..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", webRoot + ".binding", SUPPORT_BINDING,
                                CUSTOMER_SUPPORT_BINDING, ACTIVITY_SUPPORT_BINDING, PRODUCT_SUPPORT_BINDING,
                                LEAD_SUPPORT_BINDING, INQUIRY_SUPPORT_BINDING, OPPORTUNITY_SUPPORT_BINDING,
                                QUOTATION_SUPPORT_BINDING, ORDER_SUPPORT_BINDING, RECEIPT_SUPPORT_BINDING,
                                INFRA_SUPPORT_BINDING, MAIL_SUPPORT_BINDING, dtoRoot, "org.springframework.stereotype",
                                "tools.jackson"), Set.of()))
                .allowEmptyShould(true).check(production);
    }
}
