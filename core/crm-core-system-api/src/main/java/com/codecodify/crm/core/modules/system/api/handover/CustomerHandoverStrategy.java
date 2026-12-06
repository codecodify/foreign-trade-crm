package com.codecodify.crm.core.modules.system.api.handover;

/**
 * 员工离职交接时的私海客户处置策略。
 */
public enum CustomerHandoverStrategy {
    /** 将离职员工名下私海客户整体移交给指定接收人。 */
    TRANSFER_TO_USER,
    /** 将离职员工名下私海客户退回公海池（其关联进行中单据仍移交给接收人处理）。 */
    RETURN_TO_POOL
}
