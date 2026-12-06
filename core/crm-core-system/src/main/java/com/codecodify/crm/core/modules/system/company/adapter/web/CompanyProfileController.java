package com.codecodify.crm.core.modules.system.company.adapter.web;

import com.codecodify.crm.core.modules.system.company.adapter.web.request.CompanyProfileUpdateRequest;
import com.codecodify.crm.core.modules.system.company.adapter.web.response.CompanyProfileResponse;
import com.codecodify.crm.core.modules.system.company.application.CompanyProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 企业抬头与收款银行账户 HTTP 接口：
 * 查询接口登录即可访问（供业务员打印报价单 / PI 时读取企业抬头与银行账户）；修改接口须具备 {@code system:company:update}。
 */
@RestController
@RequestMapping("/admin-api/system/company")
@RequiredArgsConstructor
public class CompanyProfileController {

    private final CompanyProfileService companyProfileService;

    @GetMapping("/get")
    public CompanyProfileResponse get() {
        return CompanyProfileResponse.from(companyProfileService.getProfile());
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('system:company:update')")
    public CompanyProfileResponse update(@Valid @RequestBody CompanyProfileUpdateRequest request) {
        return CompanyProfileResponse.from(companyProfileService.updateProfile(request.toCommand()));
    }
}
