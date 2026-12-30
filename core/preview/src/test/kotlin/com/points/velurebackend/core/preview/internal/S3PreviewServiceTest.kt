package com.points.velurebackend.core.preview.internal

import com.points.velurebackend.core.preview.PreviewStorageException
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.net.URI
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CancellationException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

class S3PreviewServiceTest {
    private val id = UUID.randomUUID()
    private val datasource = mock<S3PreviewDatasource>()
    private val properties = PreviewStorageProperties("pictures", "movies", Duration.ofMinutes(17))
    private val previews = S3PreviewService(datasource, properties)

    @Test
    fun `stores JPEG by image id`() = assertStored("image/jpeg", byteArrayOf(-1, -40, -1))

    @Test
    fun `preserves PNG bytes`() = assertStored("image/png", byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10))

    @Test
    fun `recognizes WebP`() = assertStored("image/webp", "RIFF0000WEBP".toByteArray())

    @Test
    fun `rejects unknown formats before writing`() {
        assertFailsWith<IllegalArgumentException> { previews.upload(id, byteArrayOf(1, 2)) }
        verifyNoInteractions(datasource)
    }

    private fun assertStored(contentType: String, bytes: ByteArray) {
        val key = previews.upload(id, bytes)
        assertEquals(id.toString(), key)
        verify(datasource).upload("pictures", key, contentType, bytes)
        assertSignedAndDeleted(key, "pictures")
    }

    @Test
    fun `existing posters avatars and wallpapers keep their original bucket`() {
        assertSignedAndDeleted("previews/$id/poster.jpg", "movies")
        assertSignedAndDeleted("profiles/$id/avatar/photo.png", "movies")
        assertSignedAndDeleted("profiles/$id/wallpaper/wall.jpg", "movies")
    }

    private fun assertSignedAndDeleted(key: String, bucket: String) {
        val uri = URI("https://example.org/$bucket/$key")
        whenever(datasource.createUrl(bucket, key, properties.urlTtl)).thenReturn(uri)
        assertEquals(uri, previews.createUrl(key))
        assertEquals(uri, previews.createUrl(key, throwOnError = true))
        previews.delete(key)
        verify(datasource).delete(bucket, key)
    }

    @Test
    fun `signing failure returns null by default or propagates the same exception on request`() {
        val key = id.toString()
        val failure = PreviewStorageException(IllegalStateException())
        whenever(datasource.createUrl(properties.bucket, key, properties.urlTtl)).thenThrow(failure)

        assertNull(previews.createUrl(key))
        assertNull(previews.createUrl(key, throwOnError = false))
        val thrown = assertFailsWith<PreviewStorageException> { previews.createUrl(key, throwOnError = true) }
        assertSame(failure, thrown)
    }

    @Test
    fun `cancellation is propagated even in default mode`() {
        val key = id.toString()
        whenever(datasource.createUrl(properties.bucket, key, properties.urlTtl)).thenThrow(CancellationException())
        assertFailsWith<CancellationException> { previews.createUrl(key) }
    }

    @Test
    fun `video sources cannot be signed or removed through previews`() {
        val key = "originals/$id/source.mp4"
        assertNull(previews.createUrl(key))
        assertFailsWith<IllegalArgumentException> { previews.createUrl(key, throwOnError = true) }
        assertFailsWith<IllegalArgumentException> { previews.delete("hls/$id/index.m3u8") }
        verifyNoInteractions(datasource)
    }

    @Test
    fun `invalid storage settings fail early`() {
        assertFailsWith<IllegalArgumentException> { properties.copy(bucket = properties.legacyBucket) }
        assertFailsWith<IllegalArgumentException> { properties.copy(urlTtl = Duration.ZERO) }
        assertFailsWith<IllegalArgumentException> { properties.copy(urlTtl = Duration.ofDays(8)) }
    }
}
