package com.codecodify.crm.core.server;

import com.codecodify.crm.probe.RuntimeApplicationProbe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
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
    void executableArchiveContainsRuntimeDependenciesAndExcludesTestFiles() throws IOException {
        try (var archive = new ZipFile(applicationJar.toFile())) {
            var entries = archive.stream().map(ZipEntry::getName).toList();
            for (String library : List.of("spring-boot-jdbc-", "spring-jdbc-", "spring-tx-", "HikariCP-",
                    "mybatis-spring-", "mybatis-plus-spring-boot-autoconfigure-")) {
                assertThat(entries).as("运行包必须包含 %s", library)
                        .anyMatch(name -> name.startsWith("BOOT-INF/lib/" + library));
            }
            for (String library : List.of("crm-core-common", "crm-core-system-api", "crm-core-system",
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
                            .noneMatch(nestedName -> nestedName.startsWith("BOOT-INF/"));
                }
            }
            assertThat(entries).noneMatch(name -> name.contains("application-local")
                    || name.contains("PersistenceProbe") || name.contains("TestConfiguration")
                    || name.contains("RuntimeApplicationProbe") || name.contains("ModuleAssemblyTest")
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
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }
}
