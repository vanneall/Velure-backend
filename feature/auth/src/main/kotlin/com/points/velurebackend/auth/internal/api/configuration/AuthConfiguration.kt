package com.points.velurebackend.auth.internal.api.configuration

import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.jwt.configuration.JwtProperties
import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.api.filters.JwtFilter
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import com.points.velurebackend.core.api.errors.ErrorResponse
import jakarta.servlet.http.HttpServletResponse
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import tools.jackson.databind.ObjectMapper

@Configuration
@EnableConfigurationProperties(JwtProperties::class, PasswordProperties::class)
internal class AuthConfiguration {

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun securityFilterChain(
        http: HttpSecurity,
        jwt: JwtService,
        userDatasource: UserDatasource,
        errors: ApplicationControllerAdvice,
        mapper: ObjectMapper,
    ) =
        http.csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .exceptionHandling {
                it.authenticationEntryPoint { _, response, _ ->
                    response.writeError(errors.handleUnauthorized(), mapper)
                }
                it.accessDeniedHandler { _, response, _ ->
                    response.writeError(errors.handleForbidden(), mapper)
                }
            }
            .authorizeHttpRequests {
                it.requestMatchers("/v1/api/auth/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/videos").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/videos/new").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/videos/*/reviews").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/videos/*/reviews/distribution").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/actors", "/api/v1/actors/*").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/genres").permitAll()
                    .anyRequest().authenticated()
            }
            .addFilterBefore(
                JwtFilter(jwt, userDatasource),
                UsernamePasswordAuthenticationFilter::class.java
            )
            .build()

    private fun HttpServletResponse.writeError(error: ResponseEntity<ErrorResponse>, mapper: ObjectMapper) {
        status = error.statusCode.value()
        error.headers.forEach { name, values -> values.forEach { addHeader(name, it) } }
        contentType = MediaType.APPLICATION_JSON_VALUE
        mapper.writeValue(outputStream, error.body)
    }
}
