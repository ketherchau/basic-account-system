package com.example.banking.service

import com.example.banking.domain.User
import com.example.banking.dto.RegisterRequest
import com.example.banking.exception.UserAlreadyExistsException
import com.example.banking.exception.UserNotFoundException
import com.example.banking.exception.InvalidCredentialsException
import com.example.banking.exception.InvalidUserOperationException
import com.example.banking.repository.UserRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.Authentication
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
open class AuthService @Autowired constructor(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val authenticationManager: AuthenticationManager,
    private val jwtService: JwtService
) {

    @Transactional
    fun register(request: RegisterRequest): User {
        // Validate username uniqueness
        if (userRepository.existsByUsername(request.username)) {
            throw UserAlreadyExistsException("Username '${request.username}' is already taken")
        }

        // Validate email uniqueness
        if (userRepository.existsByEmail(request.email)) {
            throw UserAlreadyExistsException("Email '${request.email}' is already registered")
        }

        // Validate password strength
        if (!User.isValidPassword(request.password)) {
            throw InvalidUserOperationException("Password must be at least 8 characters long and contain at least one uppercase letter, one lowercase letter, one digit, and one special character")
        }

        // Create user
        val user = User(
            username = request.username,
            email = request.email,
            passwordHash = passwordEncoder.encode(request.password),
            firstName = request.firstName,
            lastName = request.lastName,
            phoneNumber = request.phoneNumber,
            role = request.role,
            status = User.UserStatus.ACTIVE
        )

        return userRepository.save(user)
    }

    fun authenticate(username: String, password: String): Authentication {
        val authentication = authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken(username, password)
        )

        SecurityContextHolder.getContext().authentication = authentication
        return authentication
    }

    fun generateToken(authentication: Authentication): String {
        return jwtService.generateToken(authentication)
    }

    @Transactional(readOnly = true)
    fun getCurrentUser(): User {
        val authentication = SecurityContextHolder.getContext().authentication
        val username = authentication.name

        return userRepository.findByUsername(username)
            .orElseThrow { UserNotFoundException("User not found: $username") }
    }

    @Transactional
    fun changePassword(currentPassword: String, newPassword: String): User {
        val user = getCurrentUser()

        // Verify current password
        if (!passwordEncoder.matches(currentPassword, user.passwordHash)) {
            throw InvalidCredentialsException("Current password is incorrect")
        }

        // Validate new password strength
        if (!User.isValidPassword(newPassword)) {
            throw InvalidUserOperationException("New password must be at least 8 characters long and contain at least one uppercase letter, one lowercase letter, one digit, and one special character")
        }

        // Update password
        val updatedUser = User(
            id = user.id,
            username = user.username,
            email = user.email,
            passwordHash = passwordEncoder.encode(newPassword),
            firstName = user.firstName,
            lastName = user.lastName,
            phoneNumber = user.phoneNumber,
            role = user.role,
            status = user.status,
            createdAt = user.createdAt,
            updatedAt = null, // Let @UpdateTimestamp handle this
            version = user.version
        )

        println("updatedUser: $updatedUser")
        return userRepository.save(updatedUser)
    }

    @Transactional
    fun updateProfile(firstName: String?, lastName: String?, phoneNumber: String?): User {
        val user = getCurrentUser()

        val updatedUser = User(
            id = user.id,
            username = user.username,
            email = user.email,
            passwordHash = user.passwordHash,
            firstName = firstName ?: user.firstName,
            lastName = lastName ?: user.lastName,
            phoneNumber = phoneNumber,
            role = user.role,
            status = user.status,
            createdAt = user.createdAt,
            updatedAt = null, // Let @UpdateTimestamp handle this
            version = user.version
        )

        return userRepository.save(updatedUser)
    }

    @Transactional(readOnly = true)
    fun getUserByUsername(username: String): User? {
        return userRepository.findByUsername(username).orElse(null)
    }

    @Transactional(readOnly = true)
    fun getUserById(id: Long): User? {
        return userRepository.findById(id).orElse(null)
    }

    @Transactional(readOnly = true)
    fun getAllUsers(): List<User> {
        return userRepository.findAll()
    }

    @Transactional(readOnly = true)
    fun getActiveUsers(): List<User> {
        return userRepository.findByStatus(User.UserStatus.ACTIVE)
    }

    @Transactional(readOnly = true)
    fun getUsersByRole(role: User.UserRole): List<User> {
        return userRepository.findByRole(role)
    }

    @Transactional(readOnly = true)
    fun getUserCount(): Long {
        return userRepository.count()
    }

    @Transactional(readOnly = true)
    fun getActiveUserCount(): Long {
        return userRepository.countActiveUsers()
    }
}
