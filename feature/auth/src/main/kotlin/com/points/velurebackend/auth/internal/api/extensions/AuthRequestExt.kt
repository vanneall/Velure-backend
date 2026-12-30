package com.points.velurebackend.auth.internal.api.extensions

import com.points.velurebackend.auth.internal.api.generated.model.DeleteAccountRequest
import com.points.velurebackend.auth.internal.api.generated.model.LoginRequest
import com.points.velurebackend.auth.internal.api.generated.model.RegisterRequest
import com.points.velurebackend.auth.internal.domain.authorization.DeleteAccountInput
import com.points.velurebackend.auth.internal.domain.authorization.LoginInput
import com.points.velurebackend.auth.internal.domain.authorization.RegistrationInput
import java.util.UUID

internal fun RegisterRequest.toRegistrationInput() = RegistrationInput(
    firstName = firstName,
    lastName = lastName,
    email = email,
    password = password,
    passwordConfirmation = passwordConfirmation,
)

internal fun LoginRequest.toLoginInput() = LoginInput(
    email = email,
    password = password,
)

internal fun DeleteAccountRequest.toDeleteAccountInput(userId: UUID) = DeleteAccountInput(
    userId = userId,
    password = password,
)
