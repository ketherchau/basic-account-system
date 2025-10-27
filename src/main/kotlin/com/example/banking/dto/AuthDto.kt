package com.example.banking.dto

import com.example.banking.domain.User
import jakarta.validation.constraints.*

data class RegisterRequest(
    @field:NotBlank(message = "Username is required")
    @field:Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    val username: String,

    @field:NotBlank(message = "Email is required")
    @field:Email(message = "Email should be valid")
    val email: String,

    @field:NotBlank(message = "Password is required")
    @field:Size(min = 8, message = "Password must be at least 8 characters long")
    val password: String,

    @field:NotBlank(message = "First name is required")
    @field:Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
    val firstName: String,

    @field:NotBlank(message = "Last name is required")
    @field:Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
    val lastName: String,

    @field:Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Phone number should be valid", flags = [Pattern.Flag.CASE_INSENSITIVE])
    val phoneNumber: String? = null,

    @field:NotNull(message = "Role is required")
    val role: User.UserRole = User.UserRole.CUSTOMER
)

data class LoginRequest(
    @field:NotBlank(message = "Username is required")
    val username: String,

    @field:NotBlank(message = "Password is required")
    val password: String
)

data class AuthResponse(
    val token: String,
    val type: String = "Bearer",
    val user: UserResponse
) {
    val tokenType: String = type
}

data class UserResponse(
    val id: Long,
    val username: String,
    val email: String,
    val firstName: String,
    val lastName: String,
    val phoneNumber: String?,
    val role: User.UserRole,
    val status: User.UserStatus,
    val createdAt: java.time.LocalDateTime,
    val updatedAt: java.time.LocalDateTime
) {
    companion object {
        fun from(user: User): UserResponse {
            return UserResponse(
                id = user.id!!,
                username = user.username,
                email = user.email,
                firstName = user.firstName,
                lastName = user.lastName,
                phoneNumber = user.phoneNumber,
                role = user.role,
                status = user.status,
                createdAt = user.createdAt!!,
                updatedAt = user.updatedAt!!
            )
        }
    }
}

data class ChangePasswordRequest(
    @field:NotBlank(message = "Current password is required")
    val currentPassword: String,

    @field:NotBlank(message = "New password is required")
    @field:Size(min = 8, message = "New password must be at least 8 characters long")
    val newPassword: String
)

data class UpdateUserRequest(
    @field:Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
    val firstName: String? = null,

    @field:Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
    val lastName: String? = null,

    @field:Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Phone number should be valid", flags = [Pattern.Flag.CASE_INSENSITIVE])
    val phoneNumber: String? = null
)
