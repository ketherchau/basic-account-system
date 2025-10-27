package com.example.banking.controller

import com.example.banking.domain.User
import com.example.banking.dto.AuthResponse
import com.example.banking.dto.LoginRequest
import com.example.banking.dto.RegisterRequest
import com.example.banking.dto.UserResponse
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureWebMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import org.springframework.transaction.annotation.Transactional
import kotlin.test.assertNotNull

@SpringBootTest
@AutoConfigureWebMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@ActiveProfiles("test")
@Transactional
class AuthControllerIntegrationTest @Autowired constructor(
    private val webApplicationContext: WebApplicationContext,
    private val objectMapper: ObjectMapper
) {

    private lateinit var mockMvc: MockMvc

    @BeforeAll
    fun setupAll() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(webApplicationContext)
            .build()
    }

    @Test
    fun `should register user successfully`() {
        // Given
        val registerRequest = RegisterRequest(
            username = "integrationtest",
            email = "integration@test.com",
            password = "TestPassword123!",
            firstName = "Integration",
            lastName = "Test",
            phoneNumber = "+1234567890",
            role = User.UserRole.CUSTOMER
        )

        // When & Then
        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest))
        )
            .andExpect(status().isCreated)
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.username").value("integrationtest"))
            .andExpect(jsonPath("$.email").value("integration@test.com"))
            .andExpect(jsonPath("$.firstName").value("Integration"))
            .andExpect(jsonPath("$.lastName").value("Test"))
            .andExpect(jsonPath("$.role").value("CUSTOMER"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
    }

    @Test
    fun `should return conflict when registering with existing username`() {
        // First register a user
        val registerRequest = RegisterRequest(
            username = "existinguser",
            email = "existing@test.com",
            password = "TestPassword123!",
            firstName = "Existing",
            lastName = "User"
        )

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest))
        ).andExpect(status().isCreated)

        // Try to register again with same username
        val duplicateRequest = registerRequest.copy(email = "different@test.com")

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicateRequest))
        )
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.message").value("Username 'existinguser' is already taken"))
    }

    @Test
    fun `should login successfully with valid credentials`() {
        // First register a user
        val registerRequest = RegisterRequest(
            username = "logintest",
            email = "login@test.com",
            password = "TestPassword123!",
            firstName = "Login",
            lastName = "Test"
        )

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest))
        ).andExpect(status().isCreated)

        // Now login
        val loginRequest = LoginRequest(
            username = "logintest",
            password = "TestPassword123!"
        )

        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest))
        )
            .andExpect(status().isOk)
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.token").isNotEmpty)
            .andExpect(jsonPath("$.type").value("Bearer"))
            .andExpect(jsonPath("$.user.username").value("logintest"))
            .andExpect(jsonPath("$.user.email").value("login@test.com"))
    }

    @Test
    fun `should return unauthorized for invalid credentials`() {
        val loginRequest = LoginRequest(
            username = "nonexistent",
            password = "wrongpassword"
        )

        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest))
        )
            .andExpect(status().isUnauthorized)
    }

    @Test
    fun `should access protected endpoint with valid token`() {
        // Register and login to get token
        val registerRequest = RegisterRequest(
            username = "protectedtest",
            email = "protected@test.com",
            password = "TestPassword123!",
            firstName = "Protected",
            lastName = "Test"
        )

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest))
        ).andExpect(status().isCreated)

        val loginRequest = LoginRequest(
            username = "protectedtest",
            password = "TestPassword123!"
        )

        val loginResult = mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest))
        )
            .andExpect(status().isOk)
            .andReturn()

        val authResponse = objectMapper.readValue(
            loginResult.response.contentAsString,
            AuthResponse::class.java
        )

        // Use token to access protected endpoint
        mockMvc.perform(
            get("/api/auth/me")
                .header("Authorization", "Bearer ${authResponse.token}")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.username").value("protectedtest"))
    }

    @Test
    fun `should deny access to protected endpoint without token`() {
        mockMvc.perform(
            get("/api/auth/me")
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should deny access to protected endpoint with invalid token`() {
        mockMvc.perform(
            get("/api/auth/me")
                .header("Authorization", "Invalid token")
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should change password successfully`() {
        // Register and login to get token
        val registerRequest = RegisterRequest(
            username = "changepassword",
            email = "changepassword@test.com",
            password = "OldPassword123!",
            firstName = "Change",
            lastName = "Password"
        )

        mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest))
        ).andExpect(status().isCreated)

        val loginRequest = LoginRequest(
            username = "changepassword",
            password = "OldPassword123!"
        )

        val loginResult = mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest))
        ).andExpect(status().isOk).andReturn()

        val authResponse = objectMapper.readValue(
            loginResult.response.contentAsString,
            AuthResponse::class.java
        )

        // Change password
        val changePasswordRequest = mapOf(
            "currentPassword" to "OldPassword123!",
            "newPassword" to "NewPassword123!"
        )

        mockMvc.perform(
            post("/api/auth/change-password")
                .header("Authorization", "Bearer ${authResponse.token}")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(changePasswordRequest))
        ).andExpect(status().isOk)

        // Try to login with old password (should fail)
        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginRequest))
        ).andExpect(status().isUnauthorized)

        // Login with new password (should succeed)
        val newLoginRequest = LoginRequest(
            username = "changepassword",
            password = "NewPassword123!"
        )

        mockMvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(newLoginRequest))
        ).andExpect(status().isOk)
    }
}
