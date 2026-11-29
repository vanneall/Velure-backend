package com.points.velurebackend.user.internal.data

import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import java.net.URI
import java.util.UUID

@Component
internal class ProfileImageStorage(
    private val client: S3Client,
    private val presigner: S3Presigner,
    private val properties: ProfileImageStorageProperties,
) {

    fun upload(userId: UUID, imageKind: ProfileImageKind, contentType: String, bytes: ByteArray): String {
        val extension = CONTENT_TYPE_EXTENSIONS.getValue(contentType)
        val objectKey = "profiles/$userId/${imageKind.key}/${UUID.randomUUID()}.$extension"
        client.putObject(
            PutObjectRequest.builder()
                .bucket(properties.bucket)
                .key(objectKey)
                .contentType(contentType)
                .build(),
            RequestBody.fromBytes(bytes),
        )
        return objectKey
    }

    fun createUrl(objectKey: String): URI {
        val request = GetObjectRequest.builder()
            .bucket(properties.bucket)
            .key(objectKey)
            .build()
        val presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(properties.playbackUrlTtl)
            .getObjectRequest(request)
            .build()
        return presigner.presignGetObject(presignRequest).url().toURI()
    }

    fun delete(objectKey: String) {
        client.deleteObject(
            DeleteObjectRequest.builder()
                .bucket(properties.bucket)
                .key(objectKey)
                .build(),
        )
    }

    private companion object {
        val CONTENT_TYPE_EXTENSIONS = mapOf(
            "image/jpeg" to "jpg",
            "image/png" to "png",
            "image/webp" to "webp",
        )
    }
}
