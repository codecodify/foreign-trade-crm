package com.codecodify.crm.architecture.fixtures.ddd.application.usecase.registration;

import com.codecodify.crm.architecture.fixtures.ddd.application.dto.view.ItemView;

/** 纯测试用例组：服务和包内助手一起分组，不注册 Bean 或业务入口。 */
public final class RegistrationService {
    public ItemView view(long id, String name) {
        return SnapshotBuilder.view(id, name);
    }
}

final class SnapshotBuilder {
    private SnapshotBuilder() {
    }

    static ItemView view(long id, String name) {
        return new ItemView(id, name, new ItemView.Detail(name));
    }
}
