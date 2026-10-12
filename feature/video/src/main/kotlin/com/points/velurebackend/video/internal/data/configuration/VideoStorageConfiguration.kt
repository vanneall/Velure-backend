package com.points.velurebackend.video.internal.data.configuration

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.presigner.S3Presigner

@Configuration
@EnableConfigurationProperties(VideoStorageProperties::class, VideoProbeProperties::class)
internal class VideoStorageConfiguration {

    @Bean
    fun videoS3Client(properties: VideoStorageProperties): S3Client = S3Client.builder()
        .endpointOverride(properties.endpoint)
        .region(Region.of(properties.region))
        .credentialsProvider(credentialsProvider(properties))
        .serviceConfiguration(serviceConfiguration())
        .build()

    @Bean
    fun videoS3Presigner(properties: VideoStorageProperties): S3Presigner = S3Presigner.builder()
        .endpointOverride(properties.endpoint)
        .region(Region.of(properties.region))
        .credentialsProvider(credentialsProvider(properties))
        .serviceConfiguration(serviceConfiguration())
        .build()

    private fun credentialsProvider(properties: VideoStorageProperties): AwsCredentialsProvider {
        if (properties.accessKey.isBlank() && properties.secretKey.isBlank()) {
            return DefaultCredentialsProvider.builder().build()
        }

        require(properties.accessKey.isNotBlank() && properties.secretKey.isNotBlank()) {
            "Both video storage access key and secret key must be configured"
        }

        return StaticCredentialsProvider.create(
            AwsBasicCredentials.create(properties.accessKey, properties.secretKey)
        )
    }

    private fun serviceConfiguration(): S3Configuration = S3Configuration.builder()
        .pathStyleAccessEnabled(true)
        .build()
}
