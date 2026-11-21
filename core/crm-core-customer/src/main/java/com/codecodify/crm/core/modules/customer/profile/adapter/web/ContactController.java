package com.codecodify.crm.core.modules.customer.profile.adapter.web;

import com.codecodify.crm.core.modules.customer.profile.adapter.web.binding.ContactUpdateBinder;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.request.ContactCreateRequest;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.request.ContactSetPrimaryRequest;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.ContactResponse;
import com.codecodify.crm.core.modules.customer.profile.application.ContactApplicationService;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerJsonObjectPatchReader;
import com.codecodify.crm.core.modules.customer.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.system.api.sensitive.Masking;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * 客户联系人管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer/contact")
@RequiredArgsConstructor
public class ContactController {

    private final ContactApplicationService contactService;
    private final ContactUpdateBinder updateBinder;

    /** 为指定客户新增联系人（校验客户写权限）。 */
    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('customer:contact:create')")
    public IdResponse create(@Valid @RequestBody ContactCreateRequest request) {
        return IdResponse.of(contactService.createContact(request.toCommand()));
    }

    /** 局部更新联系人资料（校验客户写权限、拒绝 '*' 遮罩值回写）。 */
    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('customer:contact:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        var command = updateBinder.bind(CustomerJsonObjectPatchReader.requireObjectBody(request));
        return MutationResponse.of(contactService.updateContact(command));
    }

    /** 逻辑删除联系人（若为主联系人则自动将最早创建的剩余联系人递补为主联系人）。 */
    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('customer:contact:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        contactService.deleteContact(CustomerHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    /** 将指定联系人设为所属客户的主联系人。 */
    @PutMapping("/set-primary")
    @PreAuthorize("@permission.hasPermission('customer:contact:update')")
    public MutationResponse setPrimary(@Valid @RequestBody ContactSetPrimaryRequest request) {
        return MutationResponse.of(
                contactService.setPrimaryContact(request.resolvedContactId(), request.customerId()));
    }

    /** 查询联系人详情（具备 customer:contact:plain 权限时展示明文邮箱/电话/WhatsApp）。 */
    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('customer:contact:query')")
    @Masking(MaskingMode.BY_PERMISSION)
    public ContactResponse get(@RequestParam("id") String id) {
        long targetId = CustomerHttpIds.parsePositive(id, "id");
        return ContactResponse.from(contactService.getContactDetail(targetId));
    }

    /** 查询客户名下的全部联系人列表（强制打码）。 */
    @GetMapping("/list-by-customer")
    @PreAuthorize("@permission.hasPermission('customer:contact:query')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    public List<ContactResponse> listByCustomer(@RequestParam("customerId") String customerId) {
        long targetCustomerId = CustomerHttpIds.parsePositive(customerId, "customerId");
        return contactService.listContactsByCustomer(targetCustomerId).stream()
                .map(ContactResponse::from)
                .toList();
    }
}
