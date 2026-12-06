package com.codecodify.crm.core.modules.product.catalog.application;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;
import com.codecodify.crm.core.modules.product.catalog.application.port.ProductQueryPort;
import com.codecodify.crm.core.modules.product.catalog.domain.repository.ProductRepository;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import com.codecodify.crm.core.modules.product.support.transaction.ProductWriteTransactions;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProductApplicationService#lockProductsRaw} 产品行加锁顺序单元测试。
 */
class ProductApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-29T12:00:00Z");

    private final ProductQueryPort productQueries = mock(ProductQueryPort.class);

    private final ProductApplicationService productService = new ProductApplicationService(
            mock(ProductRepository.class),
            productQueries,
            mock(ProductCategoryQueryPort.class),
            List.of(),
            mock(ProductPriceAccessGuard.class),
            new ProductCsvImporter(),
            () -> 10L,
            new ProductWriteTransactions(mock(PlatformTransactionManager.class)),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void lockProductsLocksEachProductOnceInAscendingIdOrderAndSkipsDeletedOnes() {
        when(productQueries.lockProduct(1L)).thenReturn(Optional.of(view(1L)));
        when(productQueries.lockProduct(3L)).thenReturn(Optional.of(view(3L)));
        // 2L 已被删除：加锁读取返回空

        Map<Long, ProductView> locked = productService.lockProductsRaw(Arrays.asList(3L, 1L, 3L, null, 2L));

        assertThat(locked).containsOnlyKeys(1L, 3L);
        // 所有写入方都按 ID 升序加锁，才不会互相等锁；重复与空 ID 只处理一次或直接忽略
        InOrder lockOrder = inOrder(productQueries);
        lockOrder.verify(productQueries).lockProduct(1L);
        lockOrder.verify(productQueries).lockProduct(2L);
        lockOrder.verify(productQueries).lockProduct(3L);
        verify(productQueries, times(3)).lockProduct(anyLong());
        // 加锁路径不走不带锁的产品查询
        verify(productQueries, never()).getProduct(anyLong());
    }

    @Test
    void lockProductsReturnsEmptyMapWithoutQueryingWhenNoProductIdGiven() {
        assertThat(productService.lockProductsRaw(null)).isEmpty();
        assertThat(productService.lockProductsRaw(List.of())).isEmpty();
        verifyNoInteractions(productQueries);
    }

    private static ProductView view(long id) {
        return new ProductView(id, "SKU-" + id, "产品" + id, "Product " + id, 100L, null, "PCS", 1, null, null,
                "USD", new BigDecimal("10.0000"), new BigDecimal("8.0000"), new BigDecimal("6.0000"),
                0, null, List.of(), NOW);
    }
}
