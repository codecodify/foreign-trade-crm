package com.codecodify.crm.architecture.fixtures.ddd.application.port.query;

import com.codecodify.crm.architecture.fixtures.ddd.application.dto.query.SearchQuery;
import com.codecodify.crm.architecture.fixtures.ddd.application.dto.view.ItemView;

import java.util.List;

public interface ReadPort {
    List<ItemView> find(SearchQuery query);
}
