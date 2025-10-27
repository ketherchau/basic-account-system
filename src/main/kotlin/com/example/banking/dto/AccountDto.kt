package com.example.banking.dto

import com.example.banking.domain.Account
import jakarta.validation.constraints.*
import java.math.BigDecimal
import java.time.LocalDateTime

data class CreateAccountRequest(
    @field:NotBlank(message = "Account holder name is required")
    @field:Size(min = 2, max = 100, message = "Account holder name must be between 2 and 100 characters")
    val accountHolderName: String,

    @field:NotNull(message = "User ID is required")
    val userId: Long,

    @field:NotBlank(message = "Email is required")
    @field:Email(message = "Email should be valid")
    val email: String,

    @field:Pattern(regexp = "^\\+?[1-9]\\d{1,14}$", message = "Phone number should be valid", flags = [Pattern.Flag.CASE_INSENSITIVE])
    val phoneNumber: String? = null,

    @field:NotNull(message = "Initial deposit is required")
    @field:DecimalMin(value = "0.01", inclusive = true, message = "Initial deposit must be greater than 0")
    @field:Digits(integer = 17, fraction = 2, message = "Initial deposit must have at most 17 integer digits and 2 fractional digits")
    val initialDeposit: BigDecimal,

    @field:NotNull(message = "Account type is required")
    val accountType: Account.AccountType = Account.AccountType.SAVINGS
)

data class AccountResponse(
    val id: Long,
    val accountNumber: String,
    val accountHolderName: String,
    val email: String,
    val phoneNumber: String?,
    val balance: BigDecimal,
    val accountType: Account.AccountType,
    val status: Account.AccountStatus,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime
) {
    companion object {
        fun from(account: Account): AccountResponse {
            return AccountResponse(
                id = account.id!!,
                accountNumber = account.accountNumber,
                accountHolderName = account.accountHolderName,
                email = account.email,
                phoneNumber = account.phoneNumber,
                balance = account.balance,
                accountType = account.accountType,
                status = account.status,
                createdAt = account.createdAt!!,
                updatedAt = account.updatedAt!!
            )
        }
    }
}

data class DepositRequest(
    @field:NotBlank(message = "Account number is required")
    @field:Size(min = 10, max = 20, message = "Account number must be between 10 and 20 characters")
    val accountNumber: String,

    @field:NotNull(message = "Deposit amount is required")
    @field:DecimalMin(value = "0.01", inclusive = true, message = "Deposit amount must be greater than 0")
    @field:Digits(integer = 17, fraction = 2, message = "Deposit amount must have at most 17 integer digits and 2 fractional digits")
    val amount: BigDecimal,

    val description: String? = null
)

data class WithdrawRequest(
    @field:NotBlank(message = "Account number is required")
    @field:Size(min = 10, max = 20, message = "Account number must be between 10 and 20 characters")
    val accountNumber: String,

    @field:NotNull(message = "Withdraw amount is required")
    @field:DecimalMin(value = "0.01", inclusive = true, message = "Withdraw amount must be greater than 0")
    @field:Digits(integer = 17, fraction = 2, message = "Withdraw amount must have at most 17 integer digits and 2 fractional digits")
    val amount: BigDecimal,

    val description: String? = null
)

data class TransferRequest(
    @field:NotBlank(message = "From account number is required")
    @field:Size(min = 10, max = 20, message = "From account number must be between 10 and 20 characters")
    val fromAccountNumber: String,
    @field:NotBlank(message = "To account number is required")
    @field:Size(min = 10, max = 20, message = "To account number must be between 10 and 20 characters")
    val toAccountNumber: String,

    @field:NotNull(message = "Transfer amount is required")
    @field:DecimalMin(value = "0.01", inclusive = true, message = "Transfer amount must be greater than 0")
    @field:Digits(integer = 17, fraction = 2, message = "Transfer amount must have at most 17 integer digits and 2 fractional digits")
    val amount: BigDecimal,
    
    val description: String? = null
)

data class AccountSummaryResponse(
    val accountNumber: String,
    val accountHolderName: String,
    val balance: BigDecimal,
    val accountType: Account.AccountType,
    val status: Account.AccountStatus
) {
    companion object {
        fun from(account: Account): AccountSummaryResponse {
            return AccountSummaryResponse(
                accountNumber = account.accountNumber,
                accountHolderName = account.accountHolderName,
                balance = account.balance,
                accountType = account.accountType,
                status = account.status
            )
        }
    }
}
