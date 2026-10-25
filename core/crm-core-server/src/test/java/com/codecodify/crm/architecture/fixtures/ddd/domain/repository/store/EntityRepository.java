package com.codecodify.crm.architecture.fixtures.ddd.domain.repository.store;

import com.codecodify.crm.architecture.fixtures.ddd.domain.model.identity.Entity;

import java.util.Optional;

public interface EntityRepository {
    Optional<Entity> load(long id);
}
