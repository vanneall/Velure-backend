plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
    kotlin("plugin.jpa")
    id("org.openapi.generator") version "7.17.0"
}

dependencies {
    implementation(project(":core:api"))
    implementation("org.springframework.boot:spring-boot-starter-data-jpa:4.1.1")
    implementation("org.springframework.boot:spring-boot-starter-security:4.1.1")
    implementation("org.springframework.boot:spring-boot-starter-validation:4.1.1")
    implementation("org.springframework.boot:spring-boot-starter-webmvc:4.1.1")
    implementation("io.jsonwebtoken:jjwt-api:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:0.13.0")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:0.13.0")
    testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
}

openApiGenerate {
    generatorName.set("kotlin-spring")
    inputSpec.set("$projectDir/src/main/resources/openapi.yaml")
    outputDir.set("$buildDir/generated/openapi")
    apiPackage.set("com.points.velurebackend.auth.internal.api.generated")
    modelPackage.set("com.points.velurebackend.auth.internal.api.generated.model")
    configOptions.set(mapOf(
        "library" to "spring-boot",
        "interfaceOnly" to "true",
        "useTags" to "true",
        "useSpringBoot3" to "true",
        "useBeanValidation" to "true",
        "additionalModelTypeAnnotations" to "@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)",
        "exceptionHandler" to "false",
        "documentationProvider" to "none",
        "serializationLibrary" to "jackson",
        "enumPropertyNaming" to "UPPERCASE"
    ))
}

tasks.named("compileKotlin") { dependsOn("openApiGenerate") }
tasks.named("openApiGenerate") { doFirst { delete("$buildDir/generated/openapi") } }
kotlin.sourceSets.named("main") { kotlin.srcDir("$buildDir/generated/openapi/src/main/kotlin") }
