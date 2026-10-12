package com.points.velurebackend.video.internal.domain.storage

import com.points.velurebackend.video.internal.domain.models.CompletedUploadPart
import com.points.velurebackend.video.internal.domain.models.PresignedUrl
import java.nio.file.Path

internal interface VideoStorage {

    fun initiateUpload(objectKey: String, contentType: String): String

    fun createUploadPartUrl(objectKey: String, uploadId: String, partNumber: Int): PresignedUrl

    fun completeUpload(objectKey: String, uploadId: String, parts: List<CompletedUploadPart>): Long

    fun abortUpload(objectKey: String, uploadId: String)

    fun putObject(objectKey: String, contentType: String, content: ByteArray)

    fun putObject(objectKey: String, contentType: String, content: Path)

    fun getObject(objectKey: String): ByteArray

    fun deleteObjects(objectKeys: List<String>)

    fun deleteObjectsByPrefix(prefix: String)

    fun createPlaybackUrl(objectKey: String): PresignedUrl
}
