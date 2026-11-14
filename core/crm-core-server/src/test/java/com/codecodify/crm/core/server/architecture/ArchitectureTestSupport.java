package com.codecodify.crm.core.server.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

import java.util.Set;

/** 统一加载生产代码类集与依赖匹配规则，测试示例类不进入业务依赖检查。 */
public final class ArchitectureTestSupport {
    public static final String ROOT = "com.codecodify.crm.core";
    private static final JavaClasses PRODUCTION = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    private ArchitectureTestSupport() {
    }

    public static JavaClasses productionClasses() {
        return PRODUCTION;
    }

    public static DescribedPredicate<JavaClass> allowedDependencies(Set<String> packages, Set<String> exactClasses) {
        return new DescribedPredicate<>("只依赖本层允许的包和显式许可类型") {
            @Override
            public boolean test(JavaClass target) {
                return exactClasses.contains(target.getName()) || packages.stream().anyMatch(p -> isInPackage(target, p));
            }
        };
    }

    public static boolean isInPackage(JavaClass type, String packageName) {
        return type.getPackageName().equals(packageName) || type.getPackageName().startsWith(packageName + ".");
    }
}
