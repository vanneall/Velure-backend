plugins {
    kotlin("jvm")
    `java-library`
}

dependencies {
    api(project(":core:pagination"))
    compileOnly(libs.spring.boot.starter.security)
    compileOnly(libs.spring.boot.starter.webmvc)
    compileOnly(libs.spring.boot.starter.validation)
}
