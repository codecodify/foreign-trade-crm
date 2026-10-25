package com.codecodify.crm.probe;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codecodify.crm.core.server.CoreApplication;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

/** 仅将这个探针类加入正式 JAR 的类路径，不携带测试库或其他测试夹具。 */
public final class RuntimeApplicationProbe {

    private RuntimeApplicationProbe() {
    }

    public static void main(String[] args) {
        String source = CoreApplication.class.getResource("CoreApplication.class").toString();
        require(source.contains("BOOT-INF/classes/"), "启动类必须来自正式 Boot JAR：" + source);
        try (var context = SpringApplication.run(CoreApplication.class,
                "--spring.main.web-application-type=none",
                "--spring.config.location=classpath:/",
                "--spring.profiles.active=runtime-check",
                "--spring.datasource.url=jdbc:mysql://127.0.0.1:1/runtime_check?connectTimeout=250&socketTimeout=250",
                "--spring.datasource.username=runtime-check",
                "--spring.datasource.password=runtime-check",
                "--spring.sql.init.mode=never")) {
            require(context.getBeansOfType(DataSource.class).size() == 1, "必须装配唯一 DataSource");
            require(context.getBeansOfType(SqlSessionFactory.class).size() == 1, "必须装配唯一 SqlSessionFactory");
            require(context.getBeansOfType(PlatformTransactionManager.class).size() == 1, "必须装配唯一事务管理器");
            var interceptor = context.getBean(MybatisPlusInterceptor.class);
            require(interceptor.getInterceptors().size() == 1
                    && interceptor.getInterceptors().getFirst() instanceof PaginationInnerInterceptor,
                    "必须保留统一分页插件");
            require(!context.getBean(HikariDataSource.class).isRunning(), "装配检查不能启动连接池或访问数据库");
            var configuration = context.getBean(SqlSessionFactory.class).getConfiguration();
            require(configuration.isMapUnderscoreToCamelCase(), "必须读取 application.yaml 的映射配置");
            require(configuration.isArgNameBasedConstructorAutoMapping(), "必须读取 record 构造映射配置");
            System.out.println("PACKAGED_RUNTIME_OK dataSources=1 sqlSessionFactories=1 transactionManagers=1");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
