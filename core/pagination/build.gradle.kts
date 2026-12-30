plugins {
    kotlin("jvm")
    `java-library`
}

dependencies {
    api(project(":core:logging"))
    implementation(libs.kotlin.logging)

    testImplementation(platform("org.springframework.boot:spring-boot-dependencies:${libs.versions.springBoot.get()}"))
    testImplementation("ch.qos.logback:logback-classic")
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
}
