package com.points.velurebackend.core.preview.internal

import com.points.velurebackend.core.preview.PreviewStorageException
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import java.net.URI
import java.time.Duration

@Component
internal class S3PreviewDatasource(
    private val client: S3Client,
    private val presigner: S3Presigner,
) {
    fun upload(bucket: String, objectKey: String, contentType: String, bytes: ByteArray): Unit = storageCall {
        val request = PutObjectRequest.builder()
            .bucket(bucket)
            .key(objectKey)
            .contentType(contentType)
            .build()
        client.putObject(request, RequestBody.fromBytes(bytes))
    }

    fun createUrl(bucket: String, objectKey: String, ttl: Duration): URI = storageCall {
        val request = GetObjectRequest.builder()
            .bucket(bucket)
            .key(objectKey)
            .build()
        val presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(ttl)
            .getObjectRequest(request)
            .build()
        presigner.presignGetObject(presignRequest).url().toURI()
    }

    fun delete(bucket: String, objectKey: String): Unit = storageCall {
        client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(objectKey).build())
    }

    private fun <T> storageCall(action: () -> T): T = try {
        action()
    } catch (exception: SdkException) {
        throw PreviewStorageException(exception)
    }
}
