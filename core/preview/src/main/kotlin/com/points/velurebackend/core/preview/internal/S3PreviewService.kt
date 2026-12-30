package com.points.velurebackend.core.preview.internal

import com.points.velurebackend.core.preview.PreviewService
import com.points.velurebackend.core.preview.detectImageType
import org.slf4j.LoggerFactory
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Service
import java.net.URI
import java.util.UUID
import java.util.concurrent.CancellationException

@Service
@EnableConfigurationProperties(PreviewStorageProperties::class)
internal class S3PreviewService(
    private val datasource: S3PreviewDatasource,
    private val properties: PreviewStorageProperties,
) : PreviewService {

    private val logger = LoggerFactory.getLogger(S3PreviewService::class.java)

    override fun createUrl(objectKey: String, throwOnError: Boolean): URI? = try {
        datasource.createUrl(bucketFor(objectKey), objectKey, properties.urlTtl)
    } catch (exception: Exception) {
        logger.warn("Preview URL generation failed ({})", exception.javaClass.simpleName)
        if (throwOnError || exception is CancellationException) throw exception
        null
    }

    override fun upload(id: UUID, bytes: ByteArray): String {
        val objectKey = id.toString()
        val contentType = requireNotNull(detectImageType(bytes)) { "Unsupported image format" }
        datasource.upload(properties.bucket, objectKey, contentType, bytes)
        return objectKey
    }

    override fun delete(objectKey: String) = datasource.delete(bucketFor(objectKey), objectKey)

    // Older records keep their original keys in the video bucket.
    private fun bucketFor(objectKey: String): String = when (objectKey.substringBefore('/')) {
        "previews", "profiles" -> properties.legacyBucket
        "originals", "hls" -> throw IllegalArgumentException("Video keys are not preview keys")
        else -> properties.bucket
    }
}
