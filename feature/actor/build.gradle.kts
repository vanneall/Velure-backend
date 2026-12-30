plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.jpa")
    id("org.openapi.generator") version libs.versions.openapiGenerator.get()
}

dependencies {
    implementation(project(":core:api"))
    implementation(project(":core:coroutines"))
    implementation(project(":core:db"))
    implementation(project(":core:logging"))
    implementation(project(":core:pagination"))
    implementation(project(":core:uuid"))
    implementation(libs.kotlin.logging)
    implementation(project(":feature:auth"))
    implementation(project(":feature:video"))
    implementation(libs.spring.boot.starter.data.jpa)
    implementation(libs.spring.boot.starter.validation)
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.mockk)
    testImplementation(libs.spring.boot.starter.webmvc.test)
    testImplementation(libs.jackson.module.kotlin)
    testImplementation(libs.kotlin.test.junit5)
}

openApiGenerate {
    generatorName.set("kotlin-spring")
    inputSpec.set("$projectDir/src/main/resources/openapi.yaml")
    outputDir.set("$buildDir/generated/openapi")
    templateDir.set("$projectDir/src/main/openapi-templates")
    apiPackage.set("com.points.velurebackend.actor.internal.api.generated")
    modelPackage.set("com.points.velurebackend.actor.internal.api.generated.model")
    configOptions.set(mapOf(
        "library" to "spring-boot", "interfaceOnly" to "true", "useTags" to "true",
        "useSpringBoot3" to "true", "useBeanValidation" to "true",
        "additionalModelTypeAnnotations" to "@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)",
        "exceptionHandler" to "false", "documentationProvider" to "none", "serializationLibrary" to "jackson"
    ))
}

tasks.named("compileKotlin") { dependsOn("openApiGenerate") }
tasks.named("openApiGenerate") { doFirst { delete("$buildDir/generated/openapi") } }
kotlin.sourceSets.named("main") { kotlin.srcDir("$buildDir/generated/openapi/src/main/kotlin") }
