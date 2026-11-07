package com.codecodify.crm.core.server.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;

import java.util.Set;

import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.ROOT;
import static com.codecodify.crm.core.server.architecture.ArchitectureTestSupport.allowedDependencies;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/** 子域内部的职责目录和契约方向；规则只用于测试，不提供生产框架。 */
public final class DddPackageRules {
    private DddPackageRules() {
    }

    public static void checkInnerLayout(JavaClasses production, String featureRoot,
                                        Set<String> infrastructurePackages) {
        String application = featureRoot + ".application";
        String domain = featureRoot + ".domain";
        // 三个层根必须匹配实际类型，防止根包拼写错误使约束静默跳过。
        classes().that().resideInAPackage(application + "..")
                .should().resideInAnyPackage(application, application + ".dto..",
                        application + ".port..", application + ".usecase..")
                .check(production);
        classes().that().resideInAPackage(domain + "..")
                .should().resideInAnyPackage(domain + ".model..", domain + ".repository..")
                .allowEmptyShould(true).check(production);
        classes().that().resideInAPackage(featureRoot + ".infrastructure..")
                .should().resideInAnyPackage(infrastructurePackages.stream()
                        .map(name -> name + "..").toArray(String[]::new))
                .check(production);
    }

    public static void checkDtos(JavaClasses production, String featureRoot) {
        classes().that().resideInAPackage(featureRoot + ".application.dto..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", featureRoot + ".application.dto"), Set.of()))
                .allowEmptyShould(true).check(production);
    }

    public static void checkPorts(JavaClasses production, String featureRoot) {
        String ports = featureRoot + ".application.port";
        classes().that().resideInAPackage(ports + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", featureRoot + ".application.dto", ports), Set.of()))
                .allowEmptyShould(true).check(production);
        classes().that().resideInAPackage(ports + "..").and().areTopLevelClasses()
                .should().beInterfaces().allowEmptyShould(true).check(production);
    }

    public static void checkDomainModel(JavaClasses production, String featureRoot,
                                        Set<String> errorTypes) {
        classes().that().resideInAPackage(featureRoot + ".domain.model..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", featureRoot + ".domain.model"), errorTypes))
                .allowEmptyShould(true).check(production);
    }

    public static void checkRepositories(JavaClasses production, String featureRoot,
                                         Set<String> errorTypes) {
        String repositories = featureRoot + ".domain.repository";
        classes().that().resideInAPackage(repositories + "..")
                .should().onlyDependOnClassesThat(allowedDependencies(
                        Set.of("java", ROOT + ".common", featureRoot + ".domain.model", repositories), errorTypes))
                .allowEmptyShould(true).check(production);
        classes().that().resideInAPackage(repositories + "..").and().areTopLevelClasses()
                .should().beInterfaces().allowEmptyShould(true).check(production);
    }
}
