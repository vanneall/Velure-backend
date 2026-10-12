package com.points.velurebackend.video.internal.data.storage

import com.points.velurebackend.video.internal.data.configuration.VideoStorageProperties
import com.points.velurebackend.video.internal.domain.errors.VideoErrorCode
import com.points.velurebackend.video.internal.domain.errors.VideoException
import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import com.points.velurebackend.video.internal.domain.storage.VideoStorage
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.exception.SdkException
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.AbortMultipartUploadRequest
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload
import software.amazon.awssdk.services.s3.model.CompletedPart
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest
import software.amazon.awssdk.services.s3.model.Delete
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.ObjectIdentifier
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.model.UploadPartRequest
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import software.amazon.awssdk.services.s3.presigner.model.UploadPartPresignRequest
import java.time.Instant
import java.nio.file.Path

@Component
internal class S3VideoStorage(
    private val client: S3Client,
    private val presigner: S3Presigner,
    private val properties: VideoStorageProperties
) : VideoStorage {

    override fun initiateUpload(objectKey: String, contentType: String): String = storageCall {
        val request = CreateMultipartUploadRequest.builder()
            .bucket(properties.bucket)
            .key(objectKey)
            .contentType(contentType)
            .build()

        requireNotNull(client.createMultipartUpload(request).uploadId())
    }

    override fun createUploadPartUrl(
        objectKey: String,
        uploadId: String,
        partNumber: Int
    ): PresignedUrl = storageCall {
        val uploadPartRequest = UploadPartRequest.builder()
            .bucket(properties.bucket)
            .key(objectKey)
            .uploadId(uploadId)
            .partNumber(partNumber)
            .build()
        val presignRequest = UploadPartPresignRequest.builder()
            .signatureDuration(properties.uploadUrlTtl)
            .uploadPartRequest(uploadPartRequest)
            .build()
        val presignedRequest = presigner.presignUploadPart(presignRequest)

        PresignedUrl(
            url = presignedRequest.url().toURI(),
            expiresAt = Instant.now().plus(properties.uploadUrlTtl)
        )
    }

    override fun completeUpload(
        objectKey: String,
        uploadId: String,
        parts: List<CompletedUploadPart>
    ): Long = storageCall {
        val completedParts = parts.map { part ->
            CompletedPart.builder()
                .partNumber(part.partNumber)
                .eTag(part.etag)
                .build()
        }
        val multipartUpload = CompletedMultipartUpload.builder()
            .parts(completedParts)
            .build()
        val completeRequest = CompleteMultipartUploadRequest.builder()
            .bucket(properties.bucket)
            .key(objectKey)
            .uploadId(uploadId)
            .multipartUpload(multipartUpload)
            .build()

        try {
            client.completeMultipartUpload(completeRequest)
        } catch (exception: S3Exception) {
            if (exception.awsErrorDetails()?.errorCode() != NO_SUCH_UPLOAD_ERROR_CODE) {
                throw exception
            }
        }

        objectSize(objectKey)
    }

    override fun abortUpload(objectKey: String, uploadId: String): Unit = storageCall {
        try {
            client.abortMultipartUpload(
                AbortMultipartUploadRequest.builder()
                    .bucket(properties.bucket)
                    .key(objectKey)
                    .uploadId(uploadId)
                    .build()
            )
        } catch (exception: S3Exception) {
            if (exception.awsErrorDetails()?.errorCode() != NO_SUCH_UPLOAD_ERROR_CODE) {
                throw exception
            }

            if (objectExists(objectKey)) {
                throw VideoException(
                    VideoErrorCode.INVALID_STATE,
                    "Video upload was already completed"
                )
            }
        }
    }

    override fun putObject(objectKey: String, contentType: String, content: ByteArray): Unit =
        storageCall {
            client.putObject(
                PutObjectRequest.builder()
                    .bucket(properties.bucket)
                    .key(objectKey)
                    .contentType(contentType)
                    .build(),
                RequestBody.fromBytes(content)
            )
        }

    override fun putObject(objectKey: String, contentType: String, content: Path): Unit =
        storageCall {
            client.putObject(
                PutObjectRequest.builder()
                    .bucket(properties.bucket)
                    .key(objectKey)
                    .contentType(contentType)
                    .build(),
                RequestBody.fromFile(content)
            )
        }

    override fun getObject(objectKey: String): ByteArray = storageCall {
        client.getObjectAsBytes(
            GetObjectRequest.builder()
                .bucket(properties.bucket)
                .key(objectKey)
                .build()
        ).asByteArray()
    }

    override fun deleteObjects(objectKeys: List<String>): Unit = storageCall {
        if (objectKeys.isEmpty()) {
            return@storageCall
        }

        val objects = objectKeys.map { objectKey ->
            ObjectIdentifier.builder().key(objectKey).build()
        }
        client.deleteObjects(
            DeleteObjectsRequest.builder()
                .bucket(properties.bucket)
                .delete(Delete.builder().objects(objects).quiet(true).build())
                .build()
        )
    }

    override fun deleteObjectsByPrefix(prefix: String): Unit = storageCall {
        val objectKeys = client.listObjectsV2Paginator(
            ListObjectsV2Request.builder()
                .bucket(properties.bucket)
                .prefix(prefix)
                .build()
        ).contents().map { it.key() }.toList()

        objectKeys.chunked(MAX_DELETE_OBJECTS).forEach(::deleteObjects)
    }

    override fun createPlaybackUrl(objectKey: String): PresignedUrl = storageCall {
        val getObjectRequest = GetObjectRequest.builder()
            .bucket(properties.bucket)
            .key(objectKey)
            .build()
        val presignRequest = GetObjectPresignRequest.builder()
            .signatureDuration(properties.playbackUrlTtl)
            .getObjectRequest(getObjectRequest)
            .build()
        val presignedRequest = presigner.presignGetObject(presignRequest)

        PresignedUrl(
            url = presignedRequest.url().toURI(),
            expiresAt = Instant.now().plus(properties.playbackUrlTtl)
        )
    }

    private fun <T> storageCall(action: () -> T): T = try {
        action()
    } catch (exception: SdkException) {
        throw VideoException(
            errorCode = VideoErrorCode.STORAGE_UNAVAILABLE,
            message = "Video storage is unavailable",
            cause = exception
        )
    }

    private fun objectSize(objectKey: String): Long = client.headObject(
        HeadObjectRequest.builder()
            .bucket(properties.bucket)
            .key(objectKey)
            .build()
    ).contentLength()

    private fun objectExists(objectKey: String): Boolean = try {
        objectSize(objectKey)
        true
    } catch (exception: S3Exception) {
        if (exception.statusCode() == NOT_FOUND_STATUS_CODE) {
            false
        } else {
            throw exception
        }
    }

    private companion object {
        const val NO_SUCH_UPLOAD_ERROR_CODE = "NoSuchUpload"
        const val NOT_FOUND_STATUS_CODE = 404
        const val MAX_DELETE_OBJECTS = 1_000
    }
}
