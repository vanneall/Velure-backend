package com.points.velurebackend.auth.internal.api.configuration

import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.jwt.configuration.JwtProperties
import com.points.velurebackend.auth.internal.domain.jwt.configuration.PasswordProperties
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.auth.internal.api.filters.JwtFilter
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.servlet.HandlerExceptionResolver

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
        @Qualifier("handlerExceptionResolver") resolver: HandlerExceptionResolver,
    ) =
        http.csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .exceptionHandling {
                it.authenticationEntryPoint { request, response, exception ->
                    if (resolver.resolveException(request, response, null, exception) == null) {
                        response.status = HttpStatus.UNAUTHORIZED.value()
                        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                    }
                }
                it.accessDeniedHandler { request, response, exception ->
                    if (resolver.resolveException(request, response, null, exception) == null) {
                        response.status = HttpStatus.FORBIDDEN.value()
                    }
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
}
