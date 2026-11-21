package com.codecodify.crm.core.server;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.system.datapermission.application.DataPermissionQueryConfiguration;
import com.codecodify.crm.core.server.persistence.PersistenceProbe;
import com.codecodify.crm.core.server.persistence.PersistenceProbeMapper;
import com.codecodify.crm.core.server.persistence.PersistenceProbeView;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(CoreApplicationIT.ProbeMapperConfiguration.class)
@ContextConfiguration(initializers = CoreItDatabaseBoundary.class)
@Transactional
class CoreApplicationIT {

    @Value("${crm.test.database}")
    private String expectedDatabase;

    /**
     * System 通过 @MapperScan 指定包后，MyBatis-Plus 的自动扫描会退避，
     * 因此在此显式导入测试校验用的 Mapper。
     */
    @TestConfiguration(proxyBeanMethods = false)
    @MapperScan(basePackageClasses = PersistenceProbeMapper.class, annotationClass = Mapper.class)
    static class ProbeMapperConfiguration {
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PersistenceProbeMapper mapper;

    @Autowired
    private DataPermissionQueryConfiguration dataPermissionQueryConfiguration;

    /** 数据权限拦截器默认拒绝未登记的表；装配检查用临时表显式登记豁免，不放宽业务表规则。 */
    @BeforeEach
    void exemptTemporaryProbeTable() {
        dataPermissionQueryConfiguration.exemptTable("crm_persistence_probe", "持久化装配检查用临时表，不承载业务数据");
    }

    @Test
    void mysqlSupportsEntityMappingPaginationRecordProjectionAndLogicalDeletion() {
        assertThat(jdbcTemplate.queryForObject("SELECT DATABASE()", String.class)).isEqualTo(expectedDatabase);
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
