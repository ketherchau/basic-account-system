package com.example.banking.controller

import com.example.banking.domain.User
import com.example.banking.dto.*
import com.example.banking.service.AuthService
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/api/auth")
open class AuthController (
    private val authService: AuthService
) {

    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequest): ResponseEntity<UserResponse> {
        val user = authService.register(request)
        println("User registered: $user")
        val response = UserResponse.from(user)
        println("Response: $response")
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ResponseEntity<AuthResponse> {
        val authentication = authService.authenticate(request.username, request.password)
        val token = authService.generateToken(authentication)
        val user = authService.getUserByUsername(request.username)!!
        val userResponse = UserResponse.from(user)
        val response = AuthResponse(token = token, user = userResponse)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/change-password")
    fun changePassword(@Valid @RequestBody request: ChangePasswordRequest): ResponseEntity<UserResponse> {
        val user = authService.changePassword(request.currentPassword, request.newPassword)
        val getUser = authService.getUserByUsername(user.username)!!
        val userResponse = UserResponse.from(getUser)
        return ResponseEntity.ok(userResponse)
    }

    @PutMapping("/profile")
    fun updateProfile(@Valid @RequestBody request: UpdateUserRequest): ResponseEntity<UserResponse> {
        val user = authService.updateProfile(request.firstName, request.lastName, request.phoneNumber)
        val response = UserResponse.from(user)
        return ResponseEntity.ok(response)
    }

    @GetMapping("/me")
    fun getCurrentUser(): ResponseEntity<UserResponse> {
        val user = authService.getCurrentUser()
        val response = UserResponse.from(user)
        return ResponseEntity.ok(response)
    }

    @GetMapping("/users/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    fun getUserById(@PathVariable id: Long): ResponseEntity<UserResponse> {
        val user = authService.getUserById(id)
            ?: return ResponseEntity.notFound().build()

        val response = UserResponse.from(user)
        return ResponseEntity.ok(response)
    }

    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    fun getAllUsers(
        @RequestParam(required = false) status: User.UserStatus?,
        @RequestParam(required = false) role: User.UserRole?
    ): ResponseEntity<List<UserResponse>> {
        val users = when {
            status != null && role != null -> {
                authService.getAllUsers().filter { it.status == status && it.role == role }
            }
            status != null -> authService.getAllUsers().filter { it.status == status }
            role != null -> authService.getUsersByRole(role)
            else -> authService.getAllUsers()
        }

        val responses = users.map { UserResponse.from(it) }
        return ResponseEntity.ok(responses)
    }

    @GetMapping("/users/count")
    @PreAuthorize("hasRole('ADMIN') or hasRole('MANAGER')")
    fun getUserCount(): ResponseEntity<Map<String, Long>> {
        val total = authService.getUserCount()
        val active = authService.getActiveUserCount()
        val inactive = total - active

        val counts = mapOf(
            "total" to total,
            "active" to active,
            "inactive" to inactive
        )

        return ResponseEntity.ok(counts)
    }

    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(mapOf("status" to "OK", "timestamp" to java.time.Instant.now().toString()))
    }
}
