package com.points.velurebackend.auth.internal.api.handlers

import com.points.velurebackend.auth.internal.api.configuration.AuthConfiguration
import com.points.velurebackend.auth.internal.data.UserDatasource
import com.points.velurebackend.auth.internal.domain.jwt.service.JwtService
import com.points.velurebackend.core.api.errors.ApplicationControllerAdvice
import io.mockk.mockk
import jakarta.servlet.Filter
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Import
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.springframework.web.servlet.config.annotation.EnableWebMvc
import tools.jackson.databind.json.JsonMapper

@SpringJUnitWebConfig(SecurityErrorsTest.Config::class)
internal class SecurityErrorsTest {

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    @Import(AuthConfiguration::class, ApplicationControllerAdvice::class)
    class Config {
        @Bean fun jwt(): JwtService = mockk()
        @Bean fun mapper(): JsonMapper = JsonMapper.builder().build()
        @Bean fun users(): UserDatasource = mockk()
    }

    @Test
    fun `unauthenticated requests are rendered before MVC dispatch`(@Autowired context: WebApplicationContext) {
        val mvc = MockMvcBuilders.webAppContextSetup(context)
            .addFilters<DefaultMockMvcBuilder>(context.getBean("springSecurityFilterChain", Filter::class.java))
            .build()
        mvc.perform(get("/api/v1/profile").accept("text/plain"))
            .andExpect(status().isUnauthorized)
        mvc.perform(get("/api/v1/profile"))
            .andExpect(status().isUnauthorized)
            .andExpect(header().string("WWW-Authenticate", "Bearer"))
            .andExpect(jsonPath("$.code").value("AUTH.UNAUTHORIZED"))
    }
}
