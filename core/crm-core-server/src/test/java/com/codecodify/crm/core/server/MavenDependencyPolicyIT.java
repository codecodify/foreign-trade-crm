package com.codecodify.crm.core.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class MavenDependencyPolicyIT {

    private static final String NAMESPACE = "http://maven.apache.org/POM/4.0.0";
    private static final List<String> MODULES = List.of("crm-core-common", "crm-core-system-api", "crm-core-system",
            "crm-core-infra-api", "crm-core-infra",
            "crm-core-customer-api", "crm-core-customer", "crm-core-activity-api", "crm-core-activity",
            "crm-core-product-api", "crm-core-product", "crm-core-lead-api", "crm-core-lead",
            "crm-core-inquiry-api", "crm-core-inquiry",
            "crm-core-opportunity-api", "crm-core-opportunity",
            "crm-core-quotation-api", "crm-core-quotation",
            "crm-core-order-api", "crm-core-order",
            "crm-core-receipt-api", "crm-core-receipt",
            "crm-core-statistics",
            "crm-core-mail",
            "crm-core-composition", "crm-core-server");

    @TempDir
    Path temporaryDirectory;

    @Test
    void currentDependencyModelsPassValidation() throws Exception {
        Path fixture = copyPomModels();
        assertThat(validate(fixture).exitCode()).isZero();
    }

    @Test
    void commonRejectsUnusedFrameworkDependency() throws Exception {
        Path fixture = copyPomModels();
        addSpringDependency(fixture.resolve("crm-core-common/pom.xml"), "compile");
        assertBanned(validate(fixture), "Common 的非 test 依赖必须保持为空");
    }

    @Test
    void systemApiRejectsUnusedFrameworkDependency() throws Exception {
        Path fixture = copyPomModels();
        addSpringDependency(fixture.resolve("crm-core-system-api/pom.xml"), "runtime");
        assertBanned(validate(fixture), "System API 的非 test 依赖仅允许 Common");
    }

    @Test
    void customerApiRejectsUnusedFrameworkDependency() throws Exception {
        Path fixture = copyPomModels();
        addSpringDependency(fixture.resolve("crm-core-customer-api/pom.xml"), "runtime");
        assertBanned(validate(fixture), "Customer API 的非 test 依赖仅允许 Common");
    }

    @Test
    void infraApiRejectsUnusedFrameworkDependency() throws Exception {
        Path fixture = copyPomModels();
        addSpringDependency(fixture.resolve("crm-core-infra-api/pom.xml"), "runtime");
        assertBanned(validate(fixture), "Infra API 的非 test 依赖仅允许 Common");
    }

    @Test
    void inheritedFrameworkDependencyCannotBypassCommonBoundary() throws Exception {
        Path fixture = copyPomModels();
        addSpringDependency(fixture.resolve("pom.xml"), "provided");
        assertBanned(validate(fixture), "Common 的非 test 依赖必须保持为空");
    }

    @Test
    void systemApiAlsoRejectsFrameworkTransitiveThroughCommon() throws Exception {
        Path fixture = copyPomModels();
        Path commonPom = fixture.resolve("crm-core-common/pom.xml");
        // 仅在隔离模型中关闭 Common 的检查，证明 API 自身仍审核传递依赖。
        Document common = read(commonPom);
        Element build = child(common.getDocumentElement(), "build");
        if (build != null) common.getDocumentElement().removeChild(build);
        write(common, commonPom);
        addSpringDependency(commonPom, "compile");
        assertBanned(validate(fixture), "System API 的非 test 依赖仅允许 Common");
    }

    @Test
    void testOnlyFrameworkDependenciesRemainAllowed() throws Exception {
        Path fixture = copyPomModels();
        addSpringDependency(fixture.resolve("crm-core-common/pom.xml"), "test");
        addSpringDependency(fixture.resolve("crm-core-system-api/pom.xml"), "test");
        assertThat(validate(fixture).exitCode()).isZero();
    }

    private Path copyPomModels() throws Exception {
        Path root = Path.of(System.getProperty("crm.project-root"));
        Path fixture = Files.createDirectory(temporaryDirectory.resolve("reactor"));
        Files.copy(root.resolve("pom.xml"), fixture.resolve("pom.xml"));
        for (String module : MODULES) {
            Path directory = Files.createDirectory(fixture.resolve(module));
            Files.copy(root.resolve(module).resolve("pom.xml"), directory.resolve("pom.xml"));
        }
        return fixture;
    }

    private BuildResult validate(Path fixture) throws Exception {
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        Path executable = Path.of(System.getProperty("crm.maven-home"), "bin", windows ? "mvn.cmd" : "mvn");
        var command = new ArrayList<String>();
        if (windows) command.addAll(List.of("cmd.exe", "/d", "/c"));
        command.addAll(List.of(executable.toString(), "--offline", "--batch-mode", "--no-transfer-progress",
                "-Dmaven.repo.local=" + System.getProperty("crm.local-repository"),
                "-pl", "crm-core-common,crm-core-system-api,crm-core-infra-api,crm-core-customer-api,crm-core-activity-api,crm-core-product-api,crm-core-lead-api,crm-core-inquiry-api,crm-core-opportunity-api,crm-core-quotation-api,crm-core-order-api,crm-core-receipt-api", "-am", "validate"));
        Path log = fixture.resolve("validation.log");
        var process = new ProcessBuilder(command).directory(fixture.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        try {
            assertThat(process.waitFor(Duration.ofSeconds(45).toMillis(), TimeUnit.MILLISECONDS))
                    .as("依赖边界检查超时：%s", log).isTrue();
            return new BuildResult(process.exitValue(), Files.readString(log));
        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    private static void assertBanned(BuildResult result, String message) {
        assertThat(result.exitCode()).as(result.output()).isNotZero();
        assertThat(result.output()).contains("BannedDependencies", "org.springframework:spring-context", message);
    }

    private static void addSpringDependency(Path pom, String scope) throws Exception {
        Document document = read(pom);
        Element project = document.getDocumentElement();
        Element dependencies = child(project, "dependencies");
        if (dependencies == null) {
            dependencies = document.createElementNS(NAMESPACE, "dependencies");
            project.appendChild(dependencies);
        }
        Element dependency = document.createElementNS(NAMESPACE, "dependency");
        for (var entry : List.of(new String[]{"groupId", "org.springframework"},
                new String[]{"artifactId", "spring-context"}, new String[]{"scope", scope})) {
            Element field = document.createElementNS(NAMESPACE, entry[0]);
            field.setTextContent(entry[1]);
            dependency.appendChild(field);
        }
        dependencies.appendChild(dependency);
        write(document, pom);
    }

    private static Element child(Element parent, String name) {
        for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getLocalName())) return element;
        }
        return null;
    }

    private static Document read(Path path) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(path.toFile());
    }

    private static void write(Document document, Path path) throws Exception {
        TransformerFactory.newInstance().newTransformer().transform(new DOMSource(document), new StreamResult(path.toFile()));
    }

    private record BuildResult(int exitCode, String output) {
    }
}
