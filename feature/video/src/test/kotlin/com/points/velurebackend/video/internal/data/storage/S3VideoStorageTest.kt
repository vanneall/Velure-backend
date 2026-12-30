package com.points.velurebackend.video.internal.data.storage

import com.points.velurebackend.video.internal.data.configuration.VideoStorageProperties
import com.points.velurebackend.video.internal.errors.VideoInvalidStateException
import com.points.velurebackend.video.internal.errors.VideoStorageUnavailableException
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import software.amazon.awssdk.awscore.exception.AwsErrorDetails
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.AbortMultipartUploadRequest
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectResponse
import software.amazon.awssdk.services.s3.model.S3Exception
import java.net.URI
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class S3VideoStorageTest {
    private val client = mock<S3Client>()
    private val config = VideoStorageProperties(
        URI("https://example.org"), "region", "bucket",
        uploadUrlTtl = Duration.ofMinutes(5), playbackUrlTtl = Duration.ofMinutes(5),
    )
    private val storage = S3VideoStorage(client, mock(), config)

    @Test
    fun `sdk failure preserves cause and hides technical message`() {
        val cause = S3Exception.builder().message("private details").build()
        whenever(client.createMultipartUpload(any<CreateMultipartUploadRequest>())).thenThrow(cause)
        val error = assertFailsWith<VideoStorageUnavailableException> { storage.initiateUpload("key", "video/mp4") }
        assertSame(cause, error.cause)
        assertEquals("Video storage is unavailable", error.message)
    }

    @Test
    fun `already completed upload cannot be aborted`() {
        val cause = S3Exception.builder()
            .awsErrorDetails(AwsErrorDetails.builder().errorCode("NoSuchUpload").build()).build()
        whenever(client.abortMultipartUpload(any<AbortMultipartUploadRequest>())).thenThrow(cause)
        whenever(client.headObject(any<HeadObjectRequest>())).thenReturn(HeadObjectResponse.builder().contentLength(123L).build())
        val error = assertFailsWith<VideoInvalidStateException> { storage.abortUpload("key", "upload") }
        assertSame(cause, error.cause)
    }
}
