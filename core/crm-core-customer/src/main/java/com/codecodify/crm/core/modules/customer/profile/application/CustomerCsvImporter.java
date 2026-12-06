package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.csv.CsvRow;
import com.codecodify.crm.core.common.csv.CsvTable;
import com.codecodify.crm.core.common.csv.CsvTableParser;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCreateCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportError;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportPreviewView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportRowData;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportRowView;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerDedupGuard;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerPoolLifecyclePort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerLevel;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerStage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 客户 CSV 导入模板生成与预览校验组件（包内可见）。
 */
@Component
final class CustomerCsvImporter {

    private static final String TEMPLATE_CSV =
            "客户名称,网站,国家/地区,客户等级,客户来源,标签,备注,主联系人姓名,主联系人职位,主联系人邮箱,主联系人电话,主联系人WhatsApp\n"
                    + "Acme Solar GmbH,https://www.acmesolar.example,DE,C,EXHIBITION,\"光伏,重点客户\",广交会名片导入,Hans Weber,Purchasing Manager,hans@acmesolar.example,+49-30-123456,+49-30-123456\n";

    byte[] templateBytes() {
        return CsvTableParser.toUtf8BomBytes(TEMPLATE_CSV);
    }

    CustomerCsvImportPreviewView preview(
            byte[] rawBytes,
            long currentUserId,
            CustomerProfileValidator profileValidator,
            Optional<CustomerDedupGuard> dedupGuard,
            Optional<CustomerPoolLifecyclePort> poolLifecyclePort) {
        CsvTable table = CsvTableParser.parse(rawBytes);
        int remainingQuota = poolLifecyclePort
                .map(port -> port.remainingPrivateQuota(currentUserId))
                .orElse(Integer.MAX_VALUE);

        List<CustomerCsvImportRowView> previewRows = new ArrayList<>(table.rows().size());
        int validCount = 0;
        int duplicateCount = 0;
        int errorCount = 0;

        for (CsvRow row : table.rows()) {
            CustomerCsvImportRowData data = toRowData(row);
            List<CustomerCsvImportError> errors = validateRow(data, profileValidator);
            String dupMessage = null;
            boolean blocked = false;
            if (errors.isEmpty() && dedupGuard.isPresent()) {
                try {
                    var outcome = dedupGuard.get().previewDuplicatesBeforeCustomerCreate(
                            data.name(),
                            data.website(),
                            data.contactEmail(),
                            data.contactMobile(),
                            data.contactWhatsapp());
                    if (outcome.blocked()) {
                        blocked = true;
                        dupMessage = outcome.message();
                        errors.add(new CustomerCsvImportError(row.rowNo(), "查重", outcome.message()));
                    } else if (outcome.message() != null) {
                        dupMessage = outcome.message();
                    }
                } catch (InvalidParameterException ex) {
                    errors.add(new CustomerCsvImportError(row.rowNo(), "查重", ex.getMessage()));
                }
            }

            String status;
            if (!errors.isEmpty()) {
                status = "ERROR";
                errorCount++;
                if (blocked) {
                    duplicateCount++;
                }
            } else if (dupMessage != null) {
                status = "DUPLICATE_WARNING";
                duplicateCount++;
                validCount++;
            } else {
                status = "READY";
                validCount++;
            }
            previewRows.add(new CustomerCsvImportRowView(row.rowNo(), status, dupMessage, blocked, errors, data));
        }

        return new CustomerCsvImportPreviewView(
                previewRows.size(),
                validCount,
                duplicateCount,
                errorCount,
                remainingQuota,
                previewRows);
    }

    CustomerCreateCommand toCreateCommand(CustomerCsvImportRowData data) {
        CustomerCreateCommand.InitialContact contact = hasAnyContactInfo(data)
                ? new CustomerCreateCommand.InitialContact(
                        data.contactName() != null ? data.contactName() : data.name(),
                        data.contactTitle(),
                        data.contactEmail(),
                        data.contactMobile(),
                        data.contactWhatsapp(),
                        null)
                : null;
        return new CustomerCreateCommand(
                data.name(),
                data.website(),
                data.countryCode(),
                data.level(),
                CustomerStage.POTENTIAL.name(),
                data.source(),
                data.tags(),
                null,
                null,
                data.remark(),
                contact);
    }

    private static CustomerCsvImportRowData toRowData(CsvRow row) {
        return new CustomerCsvImportRowData(
                row.rowNo(),
                row.get("客户名称", "name", "公司名称"),
                row.get("网站", "官网", "website"),
                row.get("国家/地区", "国家代码", "countryCode", "country"),
                row.get("客户等级", "等级", "level"),
                row.get("客户来源", "来源", "source"),
                row.get("标签", "tags"),
                row.get("备注", "remark"),
                row.get("主联系人姓名", "联系人姓名", "联系人", "contactName"),
                row.get("主联系人职位", "职位", "contactTitle"),
                row.get("主联系人邮箱", "邮箱", "contactEmail", "email"),
                row.get("主联系人电话", "电话", "手机", "contactMobile", "mobile"),
                row.get("主联系人WhatsApp", "WhatsApp", "contactWhatsapp", "whatsapp"));
    }

    private static List<CustomerCsvImportError> validateRow(CustomerCsvImportRowData data, CustomerProfileValidator validator) {
        List<CustomerCsvImportError> errors = new ArrayList<>();
        if (data.name() == null || data.name().isBlank()) {
            errors.add(new CustomerCsvImportError(data.rowNo(), "客户名称", "客户名称不能为空"));
            return errors;
        }
        try {
            validator.validateCustomer(
                    data.name(),
                    data.website(),
                    data.countryCode(),
                    data.source(),
                    data.tags(),
                    data.remark());
        } catch (InvalidParameterException | BusinessException ex) {
            errors.add(new CustomerCsvImportError(data.rowNo(), "客户资料", ex.getMessage()));
        }
        if (data.level() != null && !data.level().isBlank()) {
            try {
                CustomerLevel.fromCode(data.level());
            } catch (InvalidParameterException ex) {
                errors.add(new CustomerCsvImportError(data.rowNo(), "客户等级", ex.getMessage()));
            }
        }
        if (hasAnyContactInfo(data)) {
            String contactName = data.contactName() != null ? data.contactName() : data.name();
            try {
                validator.validateContact(
                        contactName,
                        data.contactTitle(),
                        data.contactEmail(),
                        data.contactMobile(),
                        data.contactWhatsapp(),
                        null);
            } catch (InvalidParameterException | BusinessException ex) {
                errors.add(new CustomerCsvImportError(data.rowNo(), "主联系人", ex.getMessage()));
            }
        }
        return errors;
    }

    private static boolean hasAnyContactInfo(CustomerCsvImportRowData data) {
        return data.contactName() != null
                || data.contactEmail() != null
                || data.contactMobile() != null
                || data.contactWhatsapp() != null;
    }
}
