package com.example.banking.service

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.test.util.ReflectionTestUtils

class JwtServiceTest {

    private lateinit var jwtService: JwtService

    @BeforeEach
    fun setUp() {
        jwtService = JwtService()
        // Set the secret key for testing
        ReflectionTestUtils.setField(jwtService, "jwtSecret", "testSecretKeyForJwtTokenGeneration12345678901234567890")
        ReflectionTestUtils.setField(jwtService, "jwtExpirationMs", 3600000L) // 1 hour
    }

    @Test
    fun `should generate token for username`() {
        // Given
        val username = "testuser"

        // When
        val token = jwtService.generateTokenFromUsername(username)

        // Then
        assertNotNull(token)
        assertTrue(token.startsWith("eyJ")) // JWT tokens start with "eyJ"
    }

    @Test
    fun `should extract username from token`() {
        // Given
        val username = "testuser"
        val token = jwtService.generateTokenFromUsername(username)

        // When
        val extractedUsername = jwtService.getUsernameFromToken(token)

        // Then
        assertEquals(username, extractedUsername)
    }

    @Test
    fun `should validate valid token`() {
        // Given
        val username = "testuser"
        val token = jwtService.generateTokenFromUsername(username)

        // When & Then
        assertTrue(jwtService.validateToken(token))
    }

    @Test
    fun `should not validate invalid token`() {
        // Given
        val invalidToken = "invalid.jwt.token"

        // When & Then
        assertFalse(jwtService.validateToken(invalidToken))
    }
}
