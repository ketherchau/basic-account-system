package com.example.banking.domain

import jakarta.persistence.*
import jakarta.validation.constraints.*
import org.hibernate.annotations.CreationTimestamp
import org.hibernate.annotations.UpdateTimestamp
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.*

@Entity
@Table(name = "accounts", indexes = [
    Index(name = "idx_accounts_account_number", columnList = "account_number"),
    Index(name = "idx_accounts_email", columnList = "email"),
    Index(name = "idx_accounts_status", columnList = "status")
])
data class Account(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    val user: User,

    @Column(name = "account_number", unique = true, nullable = false, length = 20)
    @field:NotBlank(message = "Account number is required")
    @field:Size(min = 10, max = 20, message = "Account number must be between 10 and 20 characters")
    val accountNumber: String,

    @Column(name = "account_holder_name", nullable = false, length = 100)
    @field:NotBlank(message = "Account holder name is required")
    @field:Size(min = 2, max = 100, message = "Account holder name must be between 2 and 100 characters")
    val accountHolderName: String,

    @Column(name = "email", unique = true, nullable = false, length = 255)
    @field:NotBlank(message = "Email is required")
    @field:Email(message = "Email should be valid")
    val email: String,

    @Column(name = "phone_number", length = 20)
    @field:Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Phone number should be valid", flags = [Pattern.Flag.CASE_INSENSITIVE])
    val phoneNumber: String? = null,

    @Column(name = "balance", nullable = false, precision = 19, scale = 2)
    @field:NotNull(message = "Balance is required")
    @field:DecimalMin(value = "0.00", inclusive = true, message = "Balance cannot be negative")
    @field:Digits(integer = 17, fraction = 2, message = "Balance must have at most 17 integer digits and 2 fractional digits")
    val balance: BigDecimal,

    @Column(name = "account_type", nullable = false, length = 20)
    @field:NotNull(message = "Account type is required")
    @Enumerated(EnumType.STRING)
    val accountType: AccountType = AccountType.SAVINGS,

    @Column(name = "status", nullable = false, length = 20)
    @field:NotNull(message = "Account status is required")
    @Enumerated(EnumType.STRING)
    val status: AccountStatus = AccountStatus.ACTIVE,

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: LocalDateTime? = null,

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    val updatedAt: LocalDateTime? = null,

    @Version
    @Column(name = "version", nullable = false)
    val version: Long = 0
) {

    enum class AccountType {
        SAVINGS,
        CHECKING,
        BUSINESS
    }

    enum class AccountStatus {
        ACTIVE,
        INACTIVE,
        CLOSED,
        FROZEN
    }

    companion object {
        // Minimum initial deposit for different account types
        const val MINIMUM_SAVINGS_DEPOSIT = 100.00
        const val MINIMUM_CHECKING_DEPOSIT = 50.00
        const val MINIMUM_BUSINESS_DEPOSIT = 500.00

        // Generate account number (simplified for demo)
        fun generateAccountNumber(): String {
            val timestamp = System.currentTimeMillis()
            val random = Random().nextInt(900000) + 100000 // 6-digit random number
            return "ACC${timestamp % 1000000000}$random".take(20)
        }

        // Validate minimum deposit based on account type
        fun validateMinimumDeposit(accountType: AccountType, amount: BigDecimal): Boolean {
            val minimum = when (accountType) {
                AccountType.SAVINGS -> BigDecimal.valueOf(MINIMUM_SAVINGS_DEPOSIT)
                AccountType.CHECKING -> BigDecimal.valueOf(MINIMUM_CHECKING_DEPOSIT)
                AccountType.BUSINESS -> BigDecimal.valueOf(MINIMUM_BUSINESS_DEPOSIT)
            }
            return amount >= minimum
        }
    }

    // Business methods
    fun canWithdraw(amount: BigDecimal): Boolean {
        return status == AccountStatus.ACTIVE && balance >= amount
    }

    fun canDeposit(amount: BigDecimal): Boolean {
        return status == AccountStatus.ACTIVE && amount > BigDecimal.ZERO
    }

    fun isActive(): Boolean = status == AccountStatus.ACTIVE

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as Account

        return accountNumber == other.accountNumber
    }

    override fun hashCode(): Int {
        return accountNumber.hashCode()
    }
}
