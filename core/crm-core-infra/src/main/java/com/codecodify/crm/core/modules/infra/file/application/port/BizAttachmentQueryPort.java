package com.codecodify.crm.core.modules.infra.file.application.port;

import com.codecodify.crm.core.modules.infra.file.application.dto.BizAttachmentView;

import java.util.List;

/**
 * 业务单据附件联合只读查询端口。
 */
public interface BizAttachmentQueryPort {

    List<BizAttachmentView> listByBiz(String bizType, long bizId);
}
