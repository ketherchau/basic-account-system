package com.example.banking.domain

import jakarta.persistence.*
import jakarta.validation.constraints.*
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import java.time.LocalDateTime

@Entity
@Table(name = "users", indexes = [
    Index(name = "idx_users_email", columnList = "email"),
    Index(name = "idx_users_username", columnList = "username")
])
class User() : UserDetails {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        private set

    @get:JvmName("getUserName")
    @Column(name = "username", unique = true, nullable = false, length = 50)
    @field:NotBlank(message = "Username is required")
    @field:Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    lateinit var username: String

    @Column(name = "email", unique = true, nullable = false, length = 255)
    @field:NotBlank(message = "Email is required")
    @field:Email(message = "Email should be valid")
    lateinit var email: String

    @Column(name = "password_hash", nullable = false, length = 255)
    @field:NotBlank(message = "Password is required")
    lateinit var passwordHash: String

    @Column(name = "first_name", nullable = false, length = 50)
    @field:NotBlank(message = "First name is required")
    @field:Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
    lateinit var firstName: String

    @Column(name = "last_name", nullable = false, length = 50)
    @field:NotBlank(message = "Last name is required")
    @field:Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
    lateinit var lastName: String

    @Column(name = "phone_number", length = 20)
    @field:Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Phone number should be valid", flags = [Pattern.Flag.CASE_INSENSITIVE])
    var phoneNumber: String? = null

    @Column(name = "role", nullable = false, length = 20)
    @field:NotNull(message = "Role is required")
    @Enumerated(EnumType.STRING)
    var role: UserRole = UserRole.CUSTOMER

    @Column(name = "status", nullable = false, length = 20)
    @field:NotNull(message = "Status is required")
    @Enumerated(EnumType.STRING)
    var status: UserStatus = UserStatus.ACTIVE

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null
        private set

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime? = null
        private set

    @Version
    @Column(name = "version", nullable = false)
    var version: Long = 0
        private set

    constructor(
        id: Long? = null,
        username: String,
        email: String,
        passwordHash: String,
        firstName: String,
        lastName: String,
        phoneNumber: String? = null,
        role: UserRole = UserRole.CUSTOMER,
        status: UserStatus = UserStatus.ACTIVE,
        createdAt: LocalDateTime? = null,
        updatedAt: LocalDateTime? = null,
        version: Long = 0
    ) : this() {
        this.id = id
        this.username = username
        this.email = email
        this.passwordHash = passwordHash
        this.firstName = firstName
        this.lastName = lastName
        this.phoneNumber = phoneNumber
        this.role = role
        this.status = status
        this.createdAt = createdAt
        this.updatedAt = updatedAt
        this.version = version
    }

    enum class UserRole {
        CUSTOMER,
        EMPLOYEE,
        MANAGER,
        ADMIN
    }

    enum class UserStatus {
        ACTIVE,
        INACTIVE,
        SUSPENDED,
        LOCKED
    }

    // UserDetails implementation for Spring Security
    override fun getAuthorities(): Collection<GrantedAuthority> {
        return listOf(SimpleGrantedAuthority("ROLE_${role.name}"))
    }

    override fun getPassword(): String = passwordHash

    override fun getUsername(): String = username

    override fun isAccountNonExpired(): Boolean = status == UserStatus.ACTIVE

    override fun isAccountNonLocked(): Boolean = status != UserStatus.LOCKED

    override fun isCredentialsNonExpired(): Boolean = true // We don't expire credentials

    override fun isEnabled(): Boolean = status == UserStatus.ACTIVE

    fun getFullName(): String = "$firstName $lastName"

    fun hasRole(requiredRole: UserRole): Boolean = role == requiredRole

    fun hasAnyRole(vararg roles: UserRole): Boolean = roles.contains(role)

    fun canAccessCustomerData(): Boolean = hasAnyRole(UserRole.EMPLOYEE, UserRole.MANAGER, UserRole.ADMIN)

    fun canManageUsers(): Boolean = hasAnyRole(UserRole.MANAGER, UserRole.ADMIN)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as User

        return username == other.username
    }

    override fun hashCode(): Int {
        return username.hashCode()
    }

    override fun toString(): String {
        return "User(id=$id, username='$username', email='$email', firstName='$firstName', lastName='$lastName', role=$role, status=$status)"
    }

    fun copy(
        id: Long? = this.id,
        username: String = this.username,
        email: String = this.email,
        passwordHash: String = this.passwordHash,
        firstName: String = this.firstName,
        lastName: String = this.lastName,
        phoneNumber: String? = this.phoneNumber,
        role: UserRole = this.role,
        status: UserStatus = this.status,
        createdAt: LocalDateTime? = this.createdAt,
        updatedAt: LocalDateTime? = this.updatedAt,
        version: Long = this.version
    ): User {
        return User(
            id = id,
            username = username,
            email = email,
            passwordHash = passwordHash,
            firstName = firstName,
            lastName = lastName,
            phoneNumber = phoneNumber,
            role = role,
            status = status,
            createdAt = createdAt,
            updatedAt = updatedAt,
            version = version
        )
    }

    companion object {
        // Password validation rules
        const val MIN_PASSWORD_LENGTH = 8
        val PASSWORD_PATTERN = Regex("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@\$!%*?&])[A-Za-z\\d@\$!%*?&]{$MIN_PASSWORD_LENGTH,}$")

        fun isValidPassword(password: String): Boolean {
            return password.length >= MIN_PASSWORD_LENGTH &&
                   password.matches(PASSWORD_PATTERN)
        }
    }
}
