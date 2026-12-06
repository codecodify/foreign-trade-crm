package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerDedupGuard;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerPoolLifecyclePort;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 客户 CSV 导入预校验组件单元测试。
 */
class CustomerCsvImporterTest {

    private final CustomerCsvImporter importer = new CustomerCsvImporter();
    private final CustomerProfileValidator validator = new CustomerProfileValidator(
            Validation.buildDefaultValidatorFactory().getValidator());

    @Test
    void templateContainsUtf8BomAndHeaderRow() {
        byte[] template = importer.templateBytes();
        assertThat(template.length).isGreaterThan(3);
        assertThat(template[0] & 0xFF).isEqualTo(0xEF);
        assertThat(template[1] & 0xFF).isEqualTo(0xBB);
        assertThat(template[2] & 0xFF).isEqualTo(0xBF);
        String text = new String(template, StandardCharsets.UTF_8);
        assertThat(text).contains("客户名称,网站,国家/地区");
    }

    @Test
    void previewFlagsBlockedExactDuplicateAndAllowsReadyRows() {
        CustomerDedupGuard dedupGuard = mock(CustomerDedupGuard.class);
        CustomerPoolLifecyclePort poolPort = mock(CustomerPoolLifecyclePort.class);
        when(poolPort.remainingPrivateQuota(10L)).thenReturn(15);
        when(dedupGuard.previewDuplicatesBeforeCustomerCreate(
                "Dup Corp", null, null, null, null))
                .thenReturn(new CustomerDedupGuard.PreviewDuplicateOutcome(true, "精确查重命中已有客户：Dup Corp"));
        when(dedupGuard.previewDuplicatesBeforeCustomerCreate(
                "New Corp", null, "buyer@new.example", null, null))
                .thenReturn(CustomerDedupGuard.PreviewDuplicateOutcome.NONE);

        String csv = """
                客户名称,网站,国家/地区,客户等级,客户来源,标签,备注,主联系人姓名,主联系人职位,主联系人邮箱,主联系人电话,主联系人WhatsApp
                Dup Corp,,DE,B,EXHIBITION,,,,
                New Corp,,FR,A,WEBSITE,,,Alice,,buyer@new.example,,
                """;
        var preview = importer.preview(
                csv.getBytes(StandardCharsets.UTF_8),
                10L,
                validator,
                Optional.of(dedupGuard),
                Optional.of(poolPort));

        assertThat(preview.totalRows()).isEqualTo(2);
        assertThat(preview.validRows()).isEqualTo(1);
        assertThat(preview.duplicateRows()).isEqualTo(1);
        assertThat(preview.errorRows()).isEqualTo(1);
        assertThat(preview.remainingPrivateQuota()).isEqualTo(15);
        assertThat(preview.rows().get(0).blocked()).isTrue();
        assertThat(preview.rows().get(0).status()).isEqualTo("ERROR");
        assertThat(preview.rows().get(1).status()).isEqualTo("READY");
    }
}
