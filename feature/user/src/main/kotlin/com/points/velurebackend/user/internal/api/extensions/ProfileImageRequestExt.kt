package com.points.velurebackend.user.internal.api.extensions

import com.points.velurebackend.user.internal.api.generated.model.UpdateProfileImageUrlRequest
import com.points.velurebackend.user.internal.domain.models.ProfileImageKind
import com.points.velurebackend.user.internal.domain.models.UpdateProfileImageUrlInput
import com.points.velurebackend.user.internal.domain.models.UploadProfileImageInput
import org.springframework.web.multipart.MultipartFile
import java.util.UUID

internal fun UpdateProfileImageUrlRequest.toInput(userId: UUID, imageKind: ProfileImageKind) =
    UpdateProfileImageUrlInput(
        userId = userId,
        imageKind = imageKind,
        url = url.toString(),
    )

internal fun MultipartFile.toInput(userId: UUID, imageKind: ProfileImageKind) = UploadProfileImageInput(
    userId = userId,
    imageKind = imageKind,
    contentType = contentType,
    bytes = bytes,
)
