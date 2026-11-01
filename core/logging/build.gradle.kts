plugins {
    kotlin("jvm")
}

dependencies {
    implementation(project(":core:api"))
    implementation(libs.kotlin.logging)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.slf4j)
    implementation(libs.spring.web)
    implementation(libs.spring.context)
    compileOnly(libs.jakarta.servlet.api)
    compileOnly(libs.slf4j.api)
}
