package com.points.velurebackend.core.preview.internal

import com.points.velurebackend.core.preview.PreviewStorageException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.S3Configuration
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import java.net.URI
import java.time.Duration
import java.util.UUID
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class S3PreviewDatasourceTest {
    private val key = UUID.randomUUID().toString()
    private val client = mock<S3Client>()
    private val presigner = S3Presigner.builder()
        .endpointOverride(URI("http://localhost:9000"))
        .region(Region.US_EAST_1)
        .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test")))
        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
        .build()
    private val datasource = S3PreviewDatasource(client, presigner)

    @AfterEach
    fun close() = presigner.close()

    @Test
    fun `upload preserves bytes and content type`() {
        val bytes = byteArrayOf(1, 2, 3)
        datasource.upload("pictures", key, "image/png", bytes)

        val request = argumentCaptor<PutObjectRequest>()
        val body = argumentCaptor<RequestBody>()
        verify(client).putObject(request.capture(), body.capture())
        assertEquals("pictures", request.firstValue.bucket())
        assertEquals(key, request.firstValue.key())
        assertEquals("image/png", request.firstValue.contentType())
        assertContentEquals(bytes, body.firstValue.contentStreamProvider().newStream().use { it.readBytes() })
    }

    @Test
    fun `signs the requested object for the specified duration`() {
        val uri = datasource.createUrl("pictures", key, Duration.ofMinutes(17))
        assertEquals("/pictures/$key", uri.path)
        assertTrue("X-Amz-Expires=1020" in uri.query.split('&'))
        assertTrue(uri.query.contains("X-Amz-Signature="))
    }

    @Test
    fun `deletes the requested object`() {
        datasource.delete("movies", key)
        verify(client).deleteObject(DeleteObjectRequest.builder().bucket("movies").key(key).build())
    }

    @Test
    fun `storage failure keeps original cause`() {
        val cause = S3Exception.builder().message("details").build()
        whenever(client.deleteObject(any<DeleteObjectRequest>())).thenThrow(cause)
        val error = assertFailsWith<PreviewStorageException> { datasource.delete("pictures", key) }
        assertSame(cause, error.cause)
    }
}
