package com.codecodify.crm.core.server;

import com.codecodify.crm.probe.RuntimeApplicationProbe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;

class PackagedRuntimeIT {

    private final Path applicationJar = Path.of(System.getProperty("crm.packaged-jar"));

    @TempDir
    Path temporaryDirectory;

    @Test
    void embeddedLibrariesMatchOrdinaryArtifactsEntryForEntry() throws Exception {
        Path root = Path.of(System.getProperty("crm.project-root")).toRealPath();
        String version = System.getProperty("crm.project-version");
        try (var archive = new ZipFile(applicationJar.toFile())) {
            for (String module : List.of("common", "system-api", "system", "customer-api", "customer",
                    "activity-api", "activity", "product-api", "product", "lead-api", "lead",
                    "inquiry-api", "inquiry", "opportunity-api", "opportunity",
                    "quotation-api", "quotation", "composition")) {
                String name = "crm-core-" + module + "-" + version + ".jar";
                var entry = archive.getEntry("BOOT-INF/lib/" + name);
                assertThat(entry).as("必须包含普通库 %s", name).isNotNull();
                Path extracted = temporaryDirectory.resolve(name);
                try (var input = archive.getInputStream(entry)) {
                    Files.copy(input, extracted);
                }
                Path ordinary = root.resolve("crm-core-" + module + "/target/" + name);
                try (var nested = new ZipFile(extracted.toFile()); var expected = new ZipFile(ordinary.toFile())) {
                    assertThat(archiveContent(nested)).as("嵌套库的类和资源必须与普通制品一致：%s", module)
                            .containsExactlyInAnyOrderEntriesOf(archiveContent(expected));
                }
            }
        }
    }

    /** 比较解压后的完整内容，避免 ZIP 条目顺序、压缩方式和时间戳导致误报。 */
    private Map<String, String> archiveContent(ZipFile archive) throws Exception {
        var result = new TreeMap<String, String>();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (var entry : archive.stream().filter(item -> !item.isDirectory()).toList()) {
            try (var input = archive.getInputStream(entry)) {
                String hash = HexFormat.of().formatHex(digest.digest(input.readAllBytes()));
                if (result.put(entry.getName(), hash) != null) {
                    throw new IllegalStateException("制品存在重复条目：" + entry.getName());
                }
            }
        }
        return result;
    }

    @Test
    void departmentApiConsumerCompilesAndRunsWithOnlyOrdinaryContractJars() throws Exception {
        Path root = Path.of(System.getProperty("crm.project-root")).toRealPath();
        String version = System.getProperty("crm.project-version");
        var libraries = new java.util.ArrayList<String>();
        for (String module : List.of("common", "system-api")) {
            Path jar = root.resolve("crm-core-" + module + "/target/crm-core-" + module + "-" + version + ".jar");
            Path copy = temporaryDirectory.resolve(jar.getFileName());
            Files.copy(jar, copy);
            libraries.add(copy.toString());
        }
        String contracts = String.join(File.pathSeparator, libraries);
        Path classes = Files.createDirectory(temporaryDirectory.resolve("consumer-classes"));
        Path source = root.resolve("crm-core-server/src/test/java/com/codecodify/crm/probe/DeptApiConsumerProbe.java");
        // 仅针对 API/Common JAR 现场重新编译调用示例，确认没有隐式依赖实现模块或第三方框架。
        runContractProbe(List.of(Path.of(System.getProperty("java.home"), "bin", "javac").toString(),
                "--release", "25", "-proc:none", "-cp", contracts, "-d", classes.toString(), source.toString()),
                temporaryDirectory.resolve("consumer-compile.log"));
        String output = runContractProbe(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classes + File.pathSeparator + contracts, "com.codecodify.crm.probe.DeptApiConsumerProbe"),
                temporaryDirectory.resolve("consumer-runtime.log"));
        assertThat(output).contains("DEPT_API_CONSUMER_OK fields=5 methods=5");
    }

    private String runContractProbe(List<String> command, Path log) throws Exception {
        var process = new ProcessBuilder(command).directory(temporaryDirectory.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertThat(process.waitFor(30, TimeUnit.SECONDS)).as("公开 API 兼容性检查超时：%s", log).isTrue();
            String output = Files.readString(log);
            assertThat(process.exitValue()).as(output).isZero();
            return output;
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    void executableArchiveContainsRuntimeDependenciesAndExcludesTestFiles() throws IOException {
        try (var archive = new ZipFile(applicationJar.toFile())) {
            var entries = archive.stream().map(ZipEntry::getName).toList();
            for (String library : List.of("spring-boot-jdbc-", "spring-jdbc-", "spring-tx-", "HikariCP-",
                    "mybatis-spring-", "mybatis-plus-spring-boot-autoconfigure-")) {
                assertThat(entries).as("运行包必须包含 %s", library)
                        .anyMatch(name -> name.startsWith("BOOT-INF/lib/" + library));
            }
            for (String library : List.of("crm-core-common", "crm-core-system-api", "crm-core-system",
                    "crm-core-customer-api", "crm-core-customer", "crm-core-activity-api",
                    "crm-core-activity", "crm-core-product-api", "crm-core-product",
                    "crm-core-lead-api", "crm-core-lead", "crm-core-inquiry-api",
                    "crm-core-inquiry", "crm-core-opportunity-api", "crm-core-opportunity",
                    "crm-core-quotation-api", "crm-core-quotation",
                    "crm-core-composition")) {
                String name = "BOOT-INF/lib/" + library + "-" + System.getProperty("crm.project-version") + ".jar";
                var entry = archive.getEntry(name);
                assertThat(entry).as("必须包含普通库 %s", name).isNotNull();
                Path nestedJar = temporaryDirectory.resolve(Path.of(entry.getName()).getFileName());
                try (var input = archive.getInputStream(entry)) {
                    Files.copy(input, nestedJar);
                }
                try (var nested = new ZipFile(nestedJar.toFile())) {
                    assertThat(nested.stream().map(ZipEntry::getName).toList())
                            .noneMatch(nestedName -> nestedName.startsWith("BOOT-INF/")
                                    || nestedName.contains("OutsidePersistenceMapperProbe")
                                    || nestedName.contains("UnannotatedMapperProbe")
                                    || nestedName.contains("DeptItApplication")
                                    || nestedName.contains("UnselectedModuleConfiguration")
                                    || nestedName.contains("UnselectedCompositionConfiguration"));
                }
            }
            assertThat(entries).noneMatch(name -> name.contains("application-local")
                    || name.contains("PersistenceProbe") || name.contains("TestConfiguration")
                    || name.contains("RuntimeApplicationProbe") || name.contains("DeptApiConsumerProbe")
                    || name.contains("OutsidePersistenceMapperProbe") || name.contains("UnannotatedMapperProbe")
                    || name.contains("DeptItApplication") || name.contains("UnselectedModuleConfiguration")
                    || name.contains("UnselectedCompositionConfiguration")
                    || name.contains("ModuleAssemblyTest")
                    || name.startsWith("BOOT-INF/lib/lombok-") || name.startsWith("BOOT-INF/lib/archunit-")
                    || name.startsWith("BOOT-INF/lib/spring-boot-test") || name.startsWith("BOOT-INF/lib/junit-")
                    || name.startsWith("BOOT-INF/lib/mockito-"));
        }
    }

    @Test
    void executableArchiveAssemblesPersistenceWithoutUsingTheTestClasspathOrDatabase() throws Exception {
        Path probeJar = temporaryDirectory.resolve("runtime-probe.jar");
        String resource = RuntimeApplicationProbe.class.getName().replace('.', '/') + ".class";
        try (var input = RuntimeApplicationProbe.class.getResourceAsStream("/" + resource);
             var output = new JarOutputStream(Files.newOutputStream(probeJar))) {
            assertThat(input).isNotNull();
            output.putNextEntry(new JarEntry(resource));
            input.transferTo(output);
            output.closeEntry();
        }
        Path log = temporaryDirectory.resolve("runtime.log");
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Dloader.main=" + RuntimeApplicationProbe.class.getName(), "-Dloader.path=" + probeJar,
                "-cp", applicationJar.toString(), "org.springframework.boot.loader.launch.PropertiesLauncher")
                .directory(temporaryDirectory.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertThat(process.waitFor(Duration.ofSeconds(30).toMillis(), TimeUnit.MILLISECONDS))
                    .as("运行产物装配检查超时：%s", log).isTrue();
            String output = Files.readString(log);
            assertThat(process.exitValue()).as(output).isZero();
            assertThat(output).contains("PACKAGED_RUNTIME_OK dataSources=1 sqlSessionFactories=1 transactionManagers=1");
            assertThat(output).contains("departmentRepositories=1 departmentQueries=1 departmentMappers=1");
            assertThat(output).contains("userRepositories=1 userQueries=1 userDeptPorts=1 userMappers=1");
            assertThat(output).contains("assemblyDeclarations=verified");
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }
}
