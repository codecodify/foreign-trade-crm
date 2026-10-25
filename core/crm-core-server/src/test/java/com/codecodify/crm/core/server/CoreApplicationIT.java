package com.codecodify.crm.core.server;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.server.persistence.PersistenceProbe;
import com.codecodify.crm.core.server.persistence.PersistenceProbeMapper;
import com.codecodify.crm.core.server.persistence.PersistenceProbeView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
class CoreApplicationIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PersistenceProbeMapper mapper;

    @Test
    void mysqlSupportsEntityMappingPaginationRecordProjectionAndLogicalDeletion() {
        assertThat(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("crm");
        assertThat(jdbcTemplate.queryForObject("SELECT VERSION()", String.class)).startsWith("8.0.");
        assertThat(jdbcTemplate.queryForObject("SELECT @@session.time_zone", String.class)).isEqualTo("+00:00");

        jdbcTemplate.execute("""
                CREATE TEMPORARY TABLE crm_persistence_probe (
                    id BIGINT NOT NULL PRIMARY KEY,
                    username VARCHAR(64) NOT NULL,
                    dept_id BIGINT NULL,
                    deleted_millis BIGINT NOT NULL DEFAULT 0
                ) ENGINE=InnoDB
                """);
        try {
            var entity = new PersistenceProbe();
            entity.setUsername("integration-probe");
            entity.setDeptId(100L);

            assertThat(mapper.insert(entity)).isEqualTo(1);
            assertThat(entity.getId()).isPositive();

            entity.setUsername("updated-probe");
            assertThat(mapper.updateById(entity)).isEqualTo(1);
            assertThat(mapper.selectView(entity.getId()))
                    .isEqualTo(new PersistenceProbeView(entity.getId(), "updated-probe", 100L));

            var page = mapper.selectPage(new Page<>(1, 1), Wrappers.<PersistenceProbe>lambdaQuery()
                    .eq(PersistenceProbe::getUsername, "updated-probe"));
            assertThat(page.getTotal()).isEqualTo(1);
            assertThat(page.getRecords()).singleElement()
                    .extracting(PersistenceProbe::getId).isEqualTo(entity.getId());

            assertThat(mapper.deleteById(entity.getId())).isEqualTo(1);
            assertThat(mapper.selectById(entity.getId())).isNull();
            assertThat(mapper.selectView(entity.getId())).isNull();
            assertThat(mapper.selectCount(Wrappers.emptyWrapper())).isZero();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT deleted_millis FROM crm_persistence_probe WHERE id = ?", Long.class, entity.getId()))
                    .isBetween(1_000_000_000_000L, 100_000_000_000_000L);
        } finally {
            jdbcTemplate.execute("DROP TEMPORARY TABLE crm_persistence_probe");
        }
    }
}
