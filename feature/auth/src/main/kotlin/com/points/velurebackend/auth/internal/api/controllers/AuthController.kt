package com.points.velurebackend.auth.internal.api.controllers

import com.points.velurebackend.auth.CurrentUserProvider
import com.points.velurebackend.auth.internal.api.generated.AuthorizationApi
import com.points.velurebackend.auth.internal.api.generated.model.DeleteAccountRequest
import com.points.velurebackend.auth.internal.api.generated.model.LoginRequest
import com.points.velurebackend.auth.internal.api.generated.model.RefreshRequest
import com.points.velurebackend.auth.internal.api.generated.model.RegisterRequest
import com.points.velurebackend.auth.internal.api.generated.model.TokenResponse
import com.points.velurebackend.auth.internal.api.extensions.toDeleteAccountInput
import com.points.velurebackend.auth.internal.api.extensions.toLoginInput
import com.points.velurebackend.auth.internal.api.extensions.toRegistrationInput
import com.points.velurebackend.auth.internal.domain.authorization.AuthService
import com.points.velurebackend.auth.internal.domain.jwt.service.TokenPair
import com.points.velurebackend.auth.internal.errors.InvalidSessionException
import com.points.velurebackend.core.logging.handle
import com.points.velurebackend.core.logging.runBlockingWithLoggingContext
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController

@RestController
internal class AuthController(
    private val authService: AuthService,
    private val currentUser: CurrentUserProvider,
) : AuthorizationApi {

    override fun postApiAuthRegister(
        registerRequest: RegisterRequest
    ): ResponseEntity<TokenResponse> = runBlockingWithLoggingContext {
        handle(
            map = { registerRequest.toRegistrationInput() },
            process = { registrationInput -> authService.register(input = registrationInput) },
            respond = { tokenPair -> ResponseEntity.status(HttpStatus.CREATED).body(tokenPair.toResponse()) },
        )
    }

    override fun postApiAuthLogin(
        loginRequest: LoginRequest
    ): ResponseEntity<TokenResponse> = runBlockingWithLoggingContext {
        handle(
            map = { loginRequest.toLoginInput() },
            process = { loginInput -> authService.login(input = loginInput) },
            respond = { tokenPair -> ResponseEntity.ok(tokenPair.toResponse()) },
        )
    }

    override fun postApiAuthRefresh(
        refreshRequest: RefreshRequest
    ): ResponseEntity<TokenResponse> = runBlockingWithLoggingContext {
        handle(
            map = { refreshRequest.refreshToken },
            process = { refreshToken -> authService.refresh(token = refreshToken) },
            respond = { tokenPair -> ResponseEntity.ok(tokenPair.toResponse()) },
        )
    }

    override fun postApiAuthLogout(): ResponseEntity<Unit> = runBlockingWithLoggingContext {
        handle(
            map = { requireSessionUserId() },
            process = { userId -> authService.logout(userId = userId) },
            respond = { ResponseEntity.noContent().build() },
        )
    }

    override fun deleteApiAuthAccount(
        deleteAccountRequest: DeleteAccountRequest
    ): ResponseEntity<Unit> = runBlockingWithLoggingContext {
        handle(
            map = { deleteAccountRequest.toDeleteAccountInput(userId = requireSessionUserId()) },
            process = { input -> authService.delete(input = input) },
            respond = { ResponseEntity.noContent().build() },
        )
    }

    private fun requireSessionUserId() = currentUser.idOrNull() ?: throw InvalidSessionException()
}

private fun TokenPair.toResponse() = TokenResponse(
    accessToken = accessToken,
    refreshToken = refreshToken,
)
