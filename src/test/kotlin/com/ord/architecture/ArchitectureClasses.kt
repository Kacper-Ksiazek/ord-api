package com.ord.architecture

import com.tngtech.archunit.base.DescribedPredicate
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import org.springframework.data.relational.core.mapping.Table
import org.springframework.web.bind.annotation.RestController

/** Classes imported once per test JVM and shared by every architecture test. */
object ArchitectureClasses {
    const val ROOT_PACKAGE = "com.ord"

    val main: JavaClasses by lazy {
        ClassFileImporter()
            .withImportOption(ImportOption.DoNotIncludeTests())
            .importPackages(ROOT_PACKAGE)
    }

    val tests: JavaClasses by lazy {
        ClassFileImporter()
            .withImportOption(ImportOption.OnlyIncludeTests())
            .importPackages(ROOT_PACKAGE)
    }
}

/**
 * The outermost class that encloses this one. Kotlin compiles lambdas, `when` mappings and
 * companion objects into nested classes, so layer membership is decided by the top-level class.
 */
val JavaClass.topLevel: JavaClass
    get() = enclosingClass.map { it.topLevel }.orElse(this)

private fun topLevelMatches(description: String, test: (JavaClass) -> Boolean): DescribedPredicate<JavaClass> =
    DescribedPredicate.describe(description) { javaClass ->
        val topLevel = javaClass.topLevel
        topLevel.packageName.startsWith(ArchitectureClasses.ROOT_PACKAGE) && test(topLevel)
    }

/** Predicates for the `Controller → Facade → Service → Repository → Entity/Mapper/DTO` layers. */
object Layers {
    val controllers = topLevelMatches("controllers (@RestController)") {
        it.isAnnotatedWith(RestController::class.java)
    }

    val facades = topLevelMatches("facades (*Facade / *FacadeImpl)") {
        it.simpleName.endsWith("Facade") || it.simpleName.endsWith("FacadeImpl")
    }

    val services = topLevelMatches("services (*Service / *ServiceImpl)") {
        it.simpleName.endsWith("Service") || it.simpleName.endsWith("ServiceImpl")
    }

    val repositories = topLevelMatches("repositories (*Repository / *RepositoryCustomMethods[Impl])") {
        it.simpleName.endsWith("Repository") ||
            it.simpleName.endsWith("RepositoryCustomMethods") ||
            it.simpleName.endsWith("RepositoryCustomMethodsImpl")
    }

    val mappers = topLevelMatches("mappers (*Mapper)") {
        it.simpleName.endsWith("Mapper")
    }

    val entities = topLevelMatches("entities (@Table)") {
        it.isAnnotatedWith(Table::class.java)
    }
}
