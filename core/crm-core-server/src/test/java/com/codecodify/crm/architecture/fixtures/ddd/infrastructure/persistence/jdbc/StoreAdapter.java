package com.codecodify.crm.architecture.fixtures.ddd.infrastructure.persistence.jdbc;

import com.codecodify.crm.architecture.fixtures.ddd.application.dto.query.SearchQuery;
import com.codecodify.crm.architecture.fixtures.ddd.application.dto.view.ItemView;
import com.codecodify.crm.architecture.fixtures.ddd.application.port.query.ReadPort;
import com.codecodify.crm.architecture.fixtures.ddd.domain.model.identity.Entity;
import com.codecodify.crm.architecture.fixtures.ddd.domain.repository.store.EntityRepository;

import java.util.List;
import java.util.Optional;

/** 同一持久化适配器实现两侧端口的合法结构夹具，不访问数据库。 */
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
