package com.points.velurebackend.core.preview

private val JPEG_SIGNATURE = byteArrayOf(-1, -40, -1)
private val PNG_SIGNATURE = byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)

fun detectImageType(bytes: ByteArray): String? = when {
    bytes.startsWith(JPEG_SIGNATURE) -> "image/jpeg"
    bytes.startsWith(PNG_SIGNATURE) -> "image/png"
    bytes.size >= 12 && bytes.decodeToString(0, 4) == "RIFF" && bytes.decodeToString(8, 12) == "WEBP" -> "image/webp"
    else -> null
}

private fun ByteArray.startsWith(signature: ByteArray): Boolean =
    size >= signature.size && signature.indices.all { this[it] == signature[it] }
