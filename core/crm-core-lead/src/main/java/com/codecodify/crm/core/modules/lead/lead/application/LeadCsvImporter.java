package com.codecodify.crm.core.modules.lead.lead.application;

import com.codecodify.crm.core.common.csv.CsvRow;
import com.codecodify.crm.core.common.csv.CsvTable;
import com.codecodify.crm.core.common.csv.CsvTableParser;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupCheckQuery;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCreateCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportError;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportPreviewView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportRowData;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportRowView;
import com.codecodify.crm.core.modules.lead.lead.domain.model.LeadContactProfile;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 线索 CSV 导入模板生成与预览校验组件（包内可见）。
 */
@Component
final class LeadCsvImporter {

    private static final int MAX_NAME_LEN = 255;
    private static final int MAX_SOURCE_LEN = 64;
    private static final int MAX_PRODUCT_INTENT_LEN = 500;
    private static final int MAX_REMARK_LEN = 1_000;

    private static final String TEMPLATE_CSV =
            "公司名称,联系人姓名,职位,邮箱,电话,WhatsApp,网站,国家/地区,线索来源,意向产品,备注\n"
                    + "Nordic Grid AB,Erik Lindqvist,Procurement Lead,erik@nordicgrid.example,+46-8-5550100,+46-70-5550100,https://www.nordicgrid.example,SE,WEBSITE,50kW 储能柜,官网留资询价\n";

    byte[] templateBytes() {
        return CsvTableParser.toUtf8BomBytes(TEMPLATE_CSV);
    }

    LeadCsvImportPreviewView preview(byte[] rawBytes, CustomerApi customerApi) {
        CsvTable table = CsvTableParser.parse(rawBytes);
        List<LeadCsvImportRowView> previewRows = new ArrayList<>(table.rows().size());
        int validRows = 0;
        int duplicateRows = 0;
        int errorRows = 0;

        for (CsvRow row : table.rows()) {
            LeadCsvImportRowData data = toRowData(row);
            List<LeadCsvImportError> errors = validateRow(data);
            String duplicateMessage = null;
            if (errors.isEmpty() && customerApi != null && hasAnyDupCriterion(data)) {
                try {
                    List<CustomerDupMatchDto> matches = customerApi.checkDuplicates(new CustomerDupCheckQuery(
                            data.name(),
                            data.website(),
                            data.contactEmail(),
                            data.contactMobile(),
                            data.contactWhatsapp(),
                            null));
                    if (!matches.isEmpty()) {
                        CustomerDupMatchDto hit = matches.getFirst();
                        duplicateMessage = "线索资料命中已有客户「" + hit.customerName() + "」（"
                                + (hit.exact() ? "精确" : "相似") + "，仅提示不阻断建档）";
                    }
                } catch (InvalidParameterException _) {
                    // 无有效查重字段或查重格式不符时仅跳过查重提示
                }
            }

            String status;
            if (!errors.isEmpty()) {
                status = "ERROR";
                errorRows++;
            } else if (duplicateMessage != null) {
                status = "DUPLICATE_WARNING";
                duplicateRows++;
                validRows++;
            } else {
                status = "READY";
                validRows++;
            }
            previewRows.add(new LeadCsvImportRowView(row.rowNo(), status, duplicateMessage, false, errors, data));
        }

        return new LeadCsvImportPreviewView(
                previewRows.size(),
                validRows,
                duplicateRows,
                errorRows,
                previewRows);
    }

    LeadCreateCommand toCreateCommand(LeadCsvImportRowData data) {
        String effectiveName = hasText(data.name()) ? data.name().trim() : data.contactName();
        return new LeadCreateCommand(
                effectiveName,
                data.contactName(),
                data.contactTitle(),
                data.contactEmail(),
                data.contactMobile(),
                data.contactWhatsapp(),
                data.website(),
                data.countryCode(),
                data.source(),
                data.productInterest(),
                null,
                null,
                data.remark());
    }

    private static LeadCsvImportRowData toRowData(CsvRow row) {
        return new LeadCsvImportRowData(
                row.rowNo(),
                row.get("公司名称", "线索名称", "客户名称", "name", "companyName"),
                row.get("联系人姓名", "联系人", "contactName"),
                row.get("职位", "联系人职位", "contactTitle", "title"),
                row.get("邮箱", "联系人邮箱", "contactEmail", "email"),
                row.get("电话", "手机", "联系人电话", "contactMobile", "mobile"),
                row.get("WhatsApp", "联系人WhatsApp", "contactWhatsapp", "whatsapp"),
                row.get("网站", "官网", "website"),
                row.get("国家/地区", "国家代码", "countryCode", "country"),
                row.get("线索来源", "来源", "source"),
                row.get("意向产品", "productInterest", "productIntent"),
                row.get("备注", "remark"));
    }

    private static List<LeadCsvImportError> validateRow(LeadCsvImportRowData data) {
        List<LeadCsvImportError> errors = new ArrayList<>();
        if (!hasText(data.name()) && !hasText(data.contactName())) {
            errors.add(new LeadCsvImportError(data.rowNo(), "公司名称", "公司名称与联系人姓名不能同时为空"));
            return errors;
        }
        String effectiveName = hasText(data.name()) ? data.name().trim() : data.contactName().trim();
        if (effectiveName.length() > MAX_NAME_LEN) {
            errors.add(new LeadCsvImportError(data.rowNo(), "公司名称", "长度不能超过 " + MAX_NAME_LEN + " 个字符"));
        }
        checkMaxLength(data.rowNo(), "线索来源", data.source(), MAX_SOURCE_LEN, errors);
        checkMaxLength(data.rowNo(), "意向产品", data.productInterest(), MAX_PRODUCT_INTENT_LEN, errors);
        checkMaxLength(data.rowNo(), "备注", data.remark(), MAX_REMARK_LEN, errors);
        try {
            new LeadContactProfile(
                    data.contactName(),
                    data.contactTitle(),
                    data.contactEmail(),
                    data.contactMobile(),
                    data.contactWhatsapp(),
                    data.website(),
                    data.countryCode());
        } catch (InvalidParameterException ex) {
            errors.add(new LeadCsvImportError(data.rowNo(), "联系方式", ex.getMessage()));
        }
        return errors;
    }

    private static void checkMaxLength(
            int rowNo, String column, String raw, int maxLen, List<LeadCsvImportError> errors) {
        if (raw != null && raw.trim().length() > maxLen) {
            errors.add(new LeadCsvImportError(rowNo, column, column + "长度不能超过 " + maxLen + " 个字符"));
        }
    }

    private static boolean hasAnyDupCriterion(LeadCsvImportRowData data) {
        return hasText(data.name())
                || hasText(data.website())
                || hasText(data.contactEmail())
                || hasText(data.contactMobile())
                || hasText(data.contactWhatsapp());
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
