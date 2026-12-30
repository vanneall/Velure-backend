plugins {
    kotlin("jvm")
}

dependencies {
    implementation(libs.kotlin.logging)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.slf4j)
    implementation(libs.spring.web)
    compileOnly(libs.slf4j.api)
}
