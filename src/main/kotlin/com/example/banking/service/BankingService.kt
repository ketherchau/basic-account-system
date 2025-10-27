package com.example.banking.service

import com.example.banking.domain.User
import com.example.banking.domain.Account
import com.example.banking.dto.CreateAccountRequest
import com.example.banking.dto.DepositRequest
import com.example.banking.dto.WithdrawRequest
import com.example.banking.dto.TransferRequest
import com.example.banking.exception.AccountAlreadyExistsException
import com.example.banking.exception.AccountNotFoundException
import com.example.banking.exception.InsufficientInitialDepositException
import com.example.banking.exception.InvalidAccountCreationException
import com.example.banking.exception.InvalidAccountOperationException
import com.example.banking.exception.InvalidAmountException
import com.example.banking.exception.InsufficientFundsException
import com.example.banking.exception.UserNotFoundException
import com.example.banking.repository.AccountRepository
import com.example.banking.repository.UserRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@Service
open class BankingService @Autowired constructor(
    private val accountRepository: AccountRepository,
    private val userRepository: UserRepository
) {

    @Transactional
    fun createAccount(request: CreateAccountRequest): Account {
        // Validate email uniqueness
        if (accountRepository.existsByEmail(request.email)) {
            throw AccountAlreadyExistsException("Account with email '${request.email}' already exists")
        }

        // Validate user exists
        val user = userRepository.findById(request.userId)
            .orElseThrow { UserNotFoundException("User with id '${request.userId}' not found") }

        if (user.status != User.UserStatus.ACTIVE) {
            throw InvalidAccountOperationException("User with id '${request.userId}' is not active")
        }

        // Validate minimum initial deposit
        if (!Account.validateMinimumDeposit(request.accountType, request.initialDeposit)) {
            val minimumAmount = getMinimumDepositForAccountType(request.accountType)
            throw InsufficientInitialDepositException(
                "Initial deposit of ${request.initialDeposit} is below minimum required amount of $minimumAmount for ${request.accountType} account"
            )
        }

        // Generate unique account number
        var accountNumber: String
        var attempts = 0
        do {
            accountNumber = Account.generateAccountNumber()
            attempts++
            if (attempts > 10) {
                throw InvalidAccountCreationException("Unable to generate unique account number after multiple attempts")
            }
        } while (accountRepository.existsByAccountNumber(accountNumber))

        // Create account
        val account = Account(
            user = user,
            accountNumber = accountNumber,
            accountHolderName = request.accountHolderName,
            email = request.email,
            phoneNumber = request.phoneNumber,
            balance = request.initialDeposit,
            accountType = request.accountType,
            status = Account.AccountStatus.ACTIVE
        )

        return accountRepository.save(account)
    }

    @Transactional(readOnly = true)
    fun getAccount(accountNumber: String): Account? {
        return accountRepository.findByAccountNumber(accountNumber).orElse(null)
    }

    @Transactional(readOnly = true)
    fun getAccountById(id: Long): Account? {
        return accountRepository.findById(id).orElse(null)
    }

    @Transactional(readOnly = true)
    fun getAllAccounts(): List<Account> {
        return accountRepository.findAll()
    }

    @Transactional(readOnly = true)
    fun getActiveAccounts(): List<Account> {
        return accountRepository.findByStatus(Account.AccountStatus.ACTIVE)
    }

    @Transactional(readOnly = true)
    fun searchAccountsByName(name: String): List<Account> {
        return accountRepository.findByAccountHolderNameContaining(name)
    }

    @Transactional(readOnly = true)
    fun getAccountCount(): Long {
        return accountRepository.count()
    }

    @Transactional(readOnly = true)
    fun getActiveAccountCount(): Long {
        return accountRepository.countActiveAccounts()
    }

    @Transactional
    fun deposit(request: DepositRequest): Account {
        // Find the account
        val account = accountRepository.findByAccountNumber(request.accountNumber)
            .orElseThrow { AccountNotFoundException("Account with number '${request.accountNumber}' not found") }

        // Validate account status
        if (account.status != Account.AccountStatus.ACTIVE) {
            throw InvalidAccountOperationException("Cannot deposit into account with status ${account.status}. Account must be ACTIVE")
        }

        // Validate deposit amount (additional validation beyond DTO)
        if (request.amount <= BigDecimal.ZERO) {
            throw InvalidAmountException("Deposit amount must be greater than zero")
        }

        // Update balance
        val updatedAccount = account.copy(balance = account.balance.add(request.amount))

        // Save and return updated account
        return accountRepository.save(updatedAccount)
    }

    @Transactional
    fun withdraw(request: WithdrawRequest): Account {
        // Find the account
        val account = accountRepository.findByAccountNumber(request.accountNumber)
            .orElseThrow { AccountNotFoundException("Account with number '${request.accountNumber}' not found") }

        // Validate account status
        if (account.status != Account.AccountStatus.ACTIVE) {
            throw InvalidAccountOperationException("Cannot withdraw from account with status ${account.status}. Account must be ACTIVE")
        }

        // Validate withdrawal amount (additional validation beyond DTO)
        if (request.amount <= BigDecimal.ZERO) {
            throw InvalidAmountException("Withdrawal amount must be greater than zero")
        }

        // Validate withdrawal amount (additional validation beyond DTO)
        if (request.amount > account.balance) {
            throw InsufficientFundsException("Insufficient funds in account ${account.accountNumber}")
        }

        // Update balance
        val updatedAccount = account.copy(balance = account.balance.subtract(request.amount))

        // Save and return updated account
        return accountRepository.save(updatedAccount)
    }

    @Transactional
    fun transfer(request: TransferRequest): Pair<Account, Account> {
        // Find the from account
        val fromAccount = accountRepository.findByAccountNumber(request.fromAccountNumber)
            .orElseThrow { AccountNotFoundException("Account with number '${request.fromAccountNumber}' not found") }

        // Find the to account
        val toAccount = accountRepository.findByAccountNumber(request.toAccountNumber)
            .orElseThrow { AccountNotFoundException("Account with number '${request.toAccountNumber}' not found") }

        // Validate from account status
        if (fromAccount.status != Account.AccountStatus.ACTIVE) {
            throw InvalidAccountOperationException("Cannot transfer from account with status ${fromAccount.status}. Account must be ACTIVE")
        }

        // Validate to account status
        if (toAccount.status != Account.AccountStatus.ACTIVE) {
            throw InvalidAccountOperationException("Cannot transfer to account with status ${toAccount.status}. Account must be ACTIVE")
        }

        // Validate transfer amount (additional validation beyond DTO)
        if (request.amount <= BigDecimal.ZERO) {
            throw InvalidAmountException("Transfer amount must be greater than zero")
        }

        // Validate transfer amount (additional validation beyond DTO)
        if (request.amount > fromAccount.balance) {
            throw InsufficientFundsException("Insufficient funds in account ${fromAccount.accountNumber}")
        }

        // Update balances
        val updatedFromAccount = fromAccount.copy(balance = fromAccount.balance.subtract(request.amount))
        val updatedToAccount = toAccount.copy(balance = toAccount.balance.add(request.amount))

        // Save and return updated accounts
        return Pair(accountRepository.save(updatedFromAccount), accountRepository.save(updatedToAccount))
    }

    private fun getMinimumDepositForAccountType(accountType: Account.AccountType): BigDecimal {
        return when (accountType) {
            Account.AccountType.SAVINGS -> BigDecimal.valueOf(Account.MINIMUM_SAVINGS_DEPOSIT)
            Account.AccountType.CHECKING -> BigDecimal.valueOf(Account.MINIMUM_CHECKING_DEPOSIT)
            Account.AccountType.BUSINESS -> BigDecimal.valueOf(Account.MINIMUM_BUSINESS_DEPOSIT)
        }
    }
}
