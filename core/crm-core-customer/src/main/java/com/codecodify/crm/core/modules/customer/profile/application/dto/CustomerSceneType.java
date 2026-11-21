package com.codecodify.crm.core.modules.customer.profile.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 私海客户分页视图范围：ALL（全部可见）、OWNED_BY_ME（我负责的）、PARTICIPATED_BY_ME（我参与的）、SUBORDINATE（下属负责的）。
 */
public enum CustomerSceneType {
    ALL,
    OWNED_BY_ME,
    PARTICIPATED_BY_ME,
    SUBORDINATE;

    /** 解析场景类型，为空时默认 ALL。 */
    public static CustomerSceneType fromCodeOrDefault(String code) {
        if (code == null || code.isBlank()) {
            return ALL;
        }
        try {
            return CustomerSceneType.valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException _) {
            throw new InvalidParameterException("sceneType 只允许 ALL、OWNED_BY_ME、PARTICIPATED_BY_ME、SUBORDINATE");
        }
    }
}
