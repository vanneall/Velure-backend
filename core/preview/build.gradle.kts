plugins {
    kotlin("jvm")
    kotlin("plugin.spring")
}

dependencies {
    implementation(libs.spring.boot.starter)
    implementation(libs.aws.sdk.s3)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.spring.boot.starter.test)
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
}
