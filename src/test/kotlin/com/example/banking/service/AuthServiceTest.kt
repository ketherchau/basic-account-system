package com.example.banking.service

import com.example.banking.domain.User
import com.example.banking.dto.RegisterRequest
import com.example.banking.exception.UserAlreadyExistsException
import com.example.banking.exception.InvalidCredentialsException
import com.example.banking.exception.InvalidUserOperationException
import com.example.banking.repository.UserRepository
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentMatchers.any
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.crypto.password.PasswordEncoder
import java.util.*

class AuthServiceTest {

    @Mock
    private lateinit var userRepository: UserRepository

    @Mock
    private lateinit var passwordEncoder: PasswordEncoder

    @Mock
    private lateinit var authenticationManager: AuthenticationManager

    @Mock
    private lateinit var jwtService: JwtService

    private lateinit var authService: AuthService

    @BeforeEach
    fun setUp() {
        MockitoAnnotations.openMocks(this)
        authService = AuthService(userRepository, passwordEncoder, authenticationManager, jwtService)
    }

    @Test
    fun `should register user successfully with valid request`() {
        // Given
        val request = RegisterRequest(
            username = "testuser",
            email = "test@example.com",
            password = "Password123!",
            firstName = "Alex",
            lastName = "Mac",
            phoneNumber = "+1234567890",
            role = User.UserRole.CUSTOMER
        )

        val savedUser = User(
            id = 1L,
            username = request.username,
            email = request.email,
            passwordHash = "hashedPassword",
            firstName = request.firstName,
            lastName = request.lastName,
            phoneNumber = request.phoneNumber,
            role = request.role,
            status = User.UserStatus.ACTIVE
        )

        `when`(userRepository.existsByUsername(request.username)).thenReturn(false)
        `when`(userRepository.existsByEmail(request.email)).thenReturn(false)
        `when`(passwordEncoder.encode(request.password)).thenReturn("hashedPassword")
        `when`(userRepository.save(any(User::class.java))).thenReturn(savedUser)

        // When
        val result = authService.register(request)

        // Then
        assertNotNull(result)
        assertEquals(request.username, result.username)
        assertEquals(request.email, result.email)
        assertEquals(User.UserStatus.ACTIVE, result.status)

        verify(userRepository).existsByUsername(request.username)
        verify(userRepository).existsByEmail(request.email)
        verify(userRepository).save(any(User::class.java))
    }

    @Test
    fun `should throw exception when username already exists`() {
        // Given
        val request = RegisterRequest(
            username = "existinguser",
            email = "test@example.com",
            password = "Password123!",
            firstName = "Alex",
            lastName = "Mac"
        )

        `when`(userRepository.existsByUsername(request.username)).thenReturn(true)

        // When & Then
        val exception = assertThrows<UserAlreadyExistsException> {
            authService.register(request)
        }

        assertEquals("Username 'existinguser' is already taken", exception.message)
        verify(userRepository, never()).save(any(User::class.java))
    }

    @Test
    fun `should throw exception when email already exists`() {
        // Given
        val request = RegisterRequest(
            username = "testuser",
            email = "existing@example.com",
            password = "Password123!",
            firstName = "Alex",
            lastName = "Mac"
        )

        `when`(userRepository.existsByUsername(request.username)).thenReturn(false)
        `when`(userRepository.existsByEmail(request.email)).thenReturn(true)

        // When & Then
        val exception = assertThrows<UserAlreadyExistsException> {
            authService.register(request)
        }

        assertEquals("Email 'existing@example.com' is already registered", exception.message)
        verify(userRepository, never()).save(any(User::class.java))
    }

    @Test
    fun `should throw exception for weak password`() {
        // Given
        val request = RegisterRequest(
            username = "testuser",
            email = "test@example.com",
            password = "weak",
            firstName = "Alex",
            lastName = "Mac"
        )

        `when`(userRepository.existsByUsername(request.username)).thenReturn(false)
        `when`(userRepository.existsByEmail(request.email)).thenReturn(false)

        // When & Then
        val exception = assertThrows<InvalidUserOperationException> {
            authService.register(request)
        }

        assertTrue(exception.message?.contains("Password must be at least 8 characters") == true)
        verify(userRepository, never()).save(any(User::class.java))
    }

    @Test
    fun `should authenticate user successfully`() {
        // Given
        val username = "testuser"
        val password = "Password123!"
        val authentication = mock(Authentication::class.java)

        `when`(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken::class.java)))
            .thenReturn(authentication)

        // When
        val result = authService.authenticate(username, password)

        // Then
        assertEquals(authentication, result)
        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken::class.java))
    }

    @Test
    fun `should generate token from authentication`() {
        // Given
        val authentication = mock(Authentication::class.java)
        val expectedToken = "jwt.token.here"

        `when`(jwtService.generateToken(authentication)).thenReturn(expectedToken)

        // When
        val result = authService.generateToken(authentication)

        // Then
        assertEquals(expectedToken, result)
        verify(jwtService).generateToken(authentication)
    }

    @Test
    fun `should change password successfully`() {
        // Given
        val currentPassword = "OldPassword123!"
        val newPassword = "NewPassword123!"
        val user = User(
            id = 1L,
            username = "testuser",
            email = "test@example.com",
            passwordHash = "hashedOldPassword",
            firstName = "Alex",
            lastName = "Mac",
            role = User.UserRole.CUSTOMER,
            status = User.UserStatus.ACTIVE
        )

        `when`(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user))
        `when`(passwordEncoder.matches(currentPassword, user.passwordHash)).thenReturn(true)
        `when`(passwordEncoder.encode(newPassword)).thenReturn("hashedNewPassword")
        `when`(userRepository.save(any(User::class.java))).thenReturn(user.copy(passwordHash = "hashedNewPassword"))

        // Mock SecurityContext to return our test user
        val mockAuth = mock(org.springframework.security.core.Authentication::class.java)
        `when`(mockAuth.name).thenReturn("testuser")
        val securityContext = org.springframework.security.core.context.SecurityContextHolder.createEmptyContext()
        securityContext.authentication = mockAuth
        org.springframework.security.core.context.SecurityContextHolder.setContext(securityContext)

        // When
        val result = authService.changePassword(currentPassword, newPassword)

        // Then
        assertNotNull(result)
        verify(passwordEncoder).encode(newPassword)
        verify(userRepository).save(any(User::class.java))
    }

    @Test
    fun `should throw exception for incorrect current password`() {
        // Given
        val currentPassword = "WrongPassword123!"
        val newPassword = "NewPassword123!"
        val user = User(
            id = 1L,
            username = "testuser",
            email = "test@example.com",
            passwordHash = "hashedOldPassword",
            firstName = "Alex",
            lastName = "Mac",
            role = User.UserRole.CUSTOMER,
            status = User.UserStatus.ACTIVE
        )

        // Mock SecurityContext
        val mockAuth = mock(org.springframework.security.core.Authentication::class.java)
        `when`(mockAuth.name).thenReturn("testuser")
        val securityContext = org.springframework.security.core.context.SecurityContextHolder.createEmptyContext()
        securityContext.authentication = mockAuth
        org.springframework.security.core.context.SecurityContextHolder.setContext(securityContext)

        `when`(userRepository.findByUsername("testuser")).thenReturn(Optional.of(user))
        `when`(passwordEncoder.matches(currentPassword, user.passwordHash)).thenReturn(false)

        // When & Then
        val exception = assertThrows<InvalidCredentialsException> {
            authService.changePassword(currentPassword, newPassword)
        }

        assertEquals("Current password is incorrect", exception.message)
        verify(userRepository, never()).save(any(User::class.java))
    }
}
