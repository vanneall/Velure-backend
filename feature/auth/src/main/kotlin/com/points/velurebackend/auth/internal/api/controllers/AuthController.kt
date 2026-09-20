package com.points.velurebackend.auth.internal.api.controllers

import com.points.velurebackend.auth.internal.api.generated.AuthorizationApi
import com.points.velurebackend.auth.internal.api.generated.model.DeleteAccountRequest
import com.points.velurebackend.auth.internal.api.generated.model.LoginRequest
import com.points.velurebackend.auth.internal.api.generated.model.RefreshRequest
import com.points.velurebackend.auth.internal.api.generated.model.RegisterRequest
import com.points.velurebackend.auth.internal.api.generated.model.TokenResponse
import com.points.velurebackend.auth.internal.data.UserEntity
import com.points.velurebackend.auth.internal.domain.authorization.AuthService
import com.points.velurebackend.auth.internal.domain.errors.AuthErrorCode
import com.points.velurebackend.auth.internal.domain.errors.AuthException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

@RestController
internal class AuthController(
    private val authService: AuthService
) : AuthorizationApi {

    override fun postApiAuthRegister(
        registerRequest: RegisterRequest
    ): ResponseEntity<TokenResponse> {
        if (registerRequest.password != registerRequest.passwordConfirmation) {
            throw AuthException(
                AuthErrorCode.PASSWORDS_DO_NOT_MATCH,
                "Passwords do not match"
            )
        }

        val tokenPair = authService.register(
            firstName = registerRequest.firstName,
            lastName = registerRequest.lastName,
            email = registerRequest.email,
            password = registerRequest.password
        )

        return ResponseEntity.status(HttpStatus.CREATED).body(
            TokenResponse(
                accessToken = tokenPair.accessToken,
                refreshToken = tokenPair.refreshToken
            )
        )
    }

    override fun postApiAuthLogin(
        loginRequest: LoginRequest
    ): ResponseEntity<TokenResponse> {
        val tokenPair = authService.login(loginRequest.email, loginRequest.password)

        return ResponseEntity.ok(
            TokenResponse(
                accessToken = tokenPair.accessToken,
                refreshToken = tokenPair.refreshToken
            )
        )
    }

    override fun postApiAuthRefresh(
        refreshRequest: RefreshRequest
    ): ResponseEntity<TokenResponse> {
        val tokenPair = authService.refresh(refreshRequest.refreshToken)

        return ResponseEntity.ok(
            TokenResponse(
                accessToken = tokenPair.accessToken,
                refreshToken = tokenPair.refreshToken
            )
        )
    }

    override fun postApiAuthLogout(): ResponseEntity<Unit> {
        authService.logout(currentUserId())
        return ResponseEntity.noContent().build()
    }

    override fun deleteApiAuthAccount(
        deleteAccountRequest: DeleteAccountRequest
    ): ResponseEntity<Unit> {
        authService.delete(currentUserId(), deleteAccountRequest.password)
        return ResponseEntity.noContent().build()
    }

    private fun currentUserId(): UUID {
        val user = SecurityContextHolder.getContext().authentication?.principal as? UserEntity
            ?: throw IllegalStateException("Authentication required")

        return requireNotNull(user.id)
    }
}
