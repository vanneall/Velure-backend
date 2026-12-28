plugins {
    kotlin("jvm")
}

dependencies {
    compileOnly(libs.spring.boot.starter.security)
    compileOnly(libs.spring.boot.starter.webmvc)
    compileOnly(libs.spring.boot.starter.validation)
}
