plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.jpa")
    id("org.openapi.generator") version "7.17.0"
}

dependencies {
    implementation(project(":core:api"))
    implementation(project(":feature:auth"))
    implementation(project(":feature:video"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa:4.1.1")
    implementation("org.springframework.boot:spring-boot-starter-security:4.1.1")
    implementation("org.springframework.boot:spring-boot-starter-validation:4.1.1")
    implementation("org.springframework.boot:spring-boot-starter-webmvc:4.1.1")
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
}

openApiGenerate {
    generatorName.set("kotlin-spring")
    inputSpec.set("$projectDir/src/main/resources/openapi.yaml")
    outputDir.set("$buildDir/generated/openapi")
    apiPackage.set("com.points.velurebackend.watchhistory.internal.api.generated")
    modelPackage.set("com.points.velurebackend.watchhistory.internal.api.generated.model")
    configOptions.set(mapOf(
        "library" to "spring-boot",
        "interfaceOnly" to "true",
        "useTags" to "true",
        "useSpringBoot3" to "true",
        "useBeanValidation" to "true",
        "additionalModelTypeAnnotations" to "@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)",
        "exceptionHandler" to "false",
        "documentationProvider" to "none",
        "serializationLibrary" to "jackson"
    ))
}

tasks.named("compileKotlin") { dependsOn("openApiGenerate") }
tasks.named("openApiGenerate") { doFirst { delete("$buildDir/generated/openapi") } }
kotlin.sourceSets.named("main") { kotlin.srcDir("$buildDir/generated/openapi/src/main/kotlin") }
