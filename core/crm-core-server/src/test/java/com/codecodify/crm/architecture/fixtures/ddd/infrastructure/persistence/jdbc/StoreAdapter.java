package com.codecodify.crm.architecture.fixtures.ddd.infrastructure.persistence.jdbc;

import com.codecodify.crm.architecture.fixtures.ddd.application.dto.query.SearchQuery;
import com.codecodify.crm.architecture.fixtures.ddd.application.dto.view.ItemView;
import com.codecodify.crm.architecture.fixtures.ddd.application.port.query.ReadPort;
import com.codecodify.crm.architecture.fixtures.ddd.domain.model.identity.Entity;
import com.codecodify.crm.architecture.fixtures.ddd.domain.repository.store.EntityRepository;

import java.util.List;
import java.util.Optional;

/** 示例适配器：演示同一持久化类同时实现仓储与查询端口的合法结构（不访问数据库）。 */
public final class StoreAdapter implements EntityRepository, ReadPort {
    @Override
    public Optional<Entity> load(long id) {
        return Optional.empty();
    }

    @Override
    public List<ItemView> find(SearchQuery query) {
        return List.of();
    }
}
