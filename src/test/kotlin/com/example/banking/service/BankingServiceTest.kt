package com.example.banking.service

import com.example.banking.domain.Account
import com.example.banking.domain.User
import com.example.banking.dto.CreateAccountRequest
import com.example.banking.dto.DepositRequest
import com.example.banking.dto.WithdrawRequest
import com.example.banking.dto.TransferRequest
import com.example.banking.dto.RegisterRequest
import com.example.banking.exception.AccountAlreadyExistsException
import com.example.banking.exception.AccountNotFoundException
import com.example.banking.exception.InsufficientInitialDepositException
import com.example.banking.exception.InvalidAccountOperationException
import com.example.banking.exception.InvalidAmountException
import com.example.banking.exception.InsufficientFundsException
import com.example.banking.repository.AccountRepository
import com.example.banking.repository.UserRepository
import com.example.banking.service.AuthService
import com.example.banking.service.BankingService
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.authentication.AuthenticationManager
import com.example.banking.service.JwtService
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentMatchers.any
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations
import java.math.BigDecimal
import java.util.*

class BankingServiceTest {

    @Mock
    private lateinit var accountRepository: AccountRepository

    private lateinit var bankingService: BankingService

    private lateinit var authService: AuthService

    @Mock
    private lateinit var userRepository: UserRepository

    @Mock
    private lateinit var passwordEncoder: PasswordEncoder

    @Mock
    private lateinit var authenticationManager: AuthenticationManager

    @Mock
    private lateinit var jwtService: JwtService

    private lateinit var user: User

    @BeforeEach
    fun setup() {
        MockitoAnnotations.openMocks(this)
        bankingService = BankingService(accountRepository, userRepository)
        authService = AuthService(userRepository, passwordEncoder, authenticationManager, jwtService)

        // Create a user for the account
        val userRequest = RegisterRequest(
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
            username = userRequest.username,
            email = userRequest.email,
            passwordHash = "hashedPassword",
            firstName = userRequest.firstName,
            lastName = userRequest.lastName,
            phoneNumber = userRequest.phoneNumber,
            role = userRequest.role,
            status = User.UserStatus.ACTIVE
        )

        `when`(userRepository.findById(1L)).thenReturn(Optional.of(savedUser))
        `when`(userRepository.existsByUsername(userRequest.username)).thenReturn(false)
        `when`(userRepository.existsByEmail(userRequest.email)).thenReturn(false)
        `when`(passwordEncoder.encode(userRequest.password)).thenReturn("hashedPassword")
        `when`(userRepository.save(any(User::class.java))).thenReturn(savedUser)

        // Register the user
        user = authService.register(userRequest)
    }

    @Test
    fun `should create account successfully with valid request`() {
        // Given
        val request = CreateAccountRequest(
            accountHolderName = "Alex Mac",
            userId = user.id!!,
            email = "alex.mac@example.com",
            phoneNumber = "+1234567890",
            initialDeposit = BigDecimal("150.00"),
            accountType = Account.AccountType.SAVINGS,
        )

        val savedAccount = Account(
            id = 1L,
            user = user,
            accountNumber = "ACC1234567890123456",
            accountHolderName = request.accountHolderName,
            email = request.email,
            phoneNumber = request.phoneNumber,
            balance = request.initialDeposit,
            accountType = request.accountType,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.existsByEmail(request.email)).thenReturn(false)
        `when`(accountRepository.existsByAccountNumber(anyString())).thenReturn(false)
        `when`(accountRepository.save(any(Account::class.java))).thenReturn(savedAccount)

        // When
        val result = bankingService.createAccount(request)

        // Then
        assertNotNull(result)
        assertEquals(request.accountHolderName, result.accountHolderName)
        assertEquals(request.email, result.email)
        assertEquals(request.initialDeposit, result.balance)
        assertEquals(Account.AccountStatus.ACTIVE, result.status)
        assertTrue(result.accountNumber.startsWith("ACC"))

        verify(accountRepository).existsByEmail(request.email)
        verify(accountRepository).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when email already exists`() {
        // Given
        val request = CreateAccountRequest(
            accountHolderName = "Alex Mac",
            userId = user.id!!,
            email = "existing@example.com",
            initialDeposit = BigDecimal("150.00")
        )

        `when`(accountRepository.existsByEmail(request.email)).thenReturn(true)

        // When & Then
        val exception = assertThrows<AccountAlreadyExistsException> {
            bankingService.createAccount(request)
        }

        assertEquals("Account with email 'existing@example.com' already exists", exception.message)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when initial deposit is below minimum for savings account`() {
        // Given
        val request = CreateAccountRequest(
            accountHolderName = "Alex Mac",
            userId = user.id!!,
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("50.00"), // Below minimum 100.00
            accountType = Account.AccountType.SAVINGS
        )

        `when`(accountRepository.existsByEmail(request.email)).thenReturn(false)

        // When & Then
        val exception = assertThrows<InsufficientInitialDepositException> {
            bankingService.createAccount(request)
        }

        assertTrue(exception.message!!.contains("below minimum required amount"))
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when initial deposit is below minimum for checking account`() {
        // Given
        val request = CreateAccountRequest(
            accountHolderName = "Alex Mac",
            userId = user.id!!,
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("25.00"), // Below minimum 50.00
            accountType = Account.AccountType.CHECKING
        )

        `when`(accountRepository.existsByEmail(request.email)).thenReturn(false)

        // When & Then
        val exception = assertThrows<InsufficientInitialDepositException> {
            bankingService.createAccount(request)
        }

        assertTrue(exception.message!!.contains("below minimum required amount"))
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should create checking account with minimum deposit`() {
        // Given
        val request = CreateAccountRequest(
            accountHolderName = "Jane Will",
            userId = user.id!!,
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("50.00"), // Minimum for checking
            accountType = Account.AccountType.CHECKING
        )

        val savedAccount = Account(
            id = 2L,
            user = user,
            accountNumber = "ACC9876543210987654",
            accountHolderName = request.accountHolderName,
            email = request.email,
            balance = request.initialDeposit,
            accountType = request.accountType,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.existsByEmail(request.email)).thenReturn(false)
        `when`(accountRepository.existsByAccountNumber(anyString())).thenReturn(false)
        `when`(accountRepository.save(any(Account::class.java))).thenReturn(savedAccount)

        // When
        val result = bankingService.createAccount(request)

        // Then
        assertNotNull(result)
        assertEquals(BigDecimal("50.00"), result.balance)
        assertEquals(Account.AccountType.CHECKING, result.accountType)
    }

    @Test
    fun `should generate unique account number when collision occurs`() {
        // Given
        val request = CreateAccountRequest(
            accountHolderName = "Alex Mac",
            userId = user.id!!,
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("150.00")
        )

        `when`(accountRepository.existsByEmail(request.email)).thenReturn(false)
        `when`(accountRepository.existsByAccountNumber(anyString())).thenReturn(true, false)

        val savedAccount = Account(
            id = 1L,
            user = user,
            accountNumber = "ACC987654321",
            accountHolderName = request.accountHolderName,
            email = request.email,
            balance = request.initialDeposit,
            accountType = request.accountType,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.save(any(Account::class.java))).thenReturn(savedAccount)

        // When
        val result = bankingService.createAccount(request)

        // Then
        assertNotNull(result)
        verify(accountRepository, times(2)).existsByAccountNumber(anyString())
    }

    @Test
    fun `should retrieve account by account number`() {
        // Given
        val accountNumber = "ACC123456789"
        val account = Account(
            id = 1L,
            user = user,
            accountNumber = accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("150.00")
        )

        `when`(accountRepository.findByAccountNumber(accountNumber)).thenReturn(Optional.of(account))

        // When
        val result = bankingService.getAccount(accountNumber)

        // Then
        assertNotNull(result)
        assertEquals(accountNumber, result?.accountNumber)
        assertEquals("Alex Mac", result?.accountHolderName)
    }

    @Test
    fun `should return null when account not found by account number`() {
        // Given
        val accountNumber = "ACC999999999"
        `when`(accountRepository.findByAccountNumber(accountNumber)).thenReturn(Optional.empty())

        // When
        val result = bankingService.getAccount(accountNumber)

        // Then
        assertNull(result)
    }

    @Test
    fun `should return active accounts only`() {
        // Given
        val activeAccount = Account(
            id = 1L,
            user = user,
            accountNumber = "ACC1",
            accountHolderName = "Active User",
            email = "active@example.com",
            balance = BigDecimal("100.00"),
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByStatus(Account.AccountStatus.ACTIVE)).thenReturn(listOf(activeAccount))

        // When
        val result = bankingService.getActiveAccounts()

        // Then
        assertEquals(1, result.size)
        assertEquals(Account.AccountStatus.ACTIVE, result[0].status)
    }

    // Deposit Tests
    @Test
    fun `should deposit successfully into active account`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00"),
            description = "Salary deposit"
        )

        val existingAccount = Account(
            id = 1L,
            user = user,
            accountNumber = depositRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        val expectedUpdatedAccount = existingAccount.copy(balance = BigDecimal("150.00"))

        `when`(accountRepository.findByAccountNumber(depositRequest.accountNumber))
            .thenReturn(Optional.of(existingAccount))
        `when`(accountRepository.save(any(Account::class.java)))
            .thenReturn(expectedUpdatedAccount)

        // When
        val result = bankingService.deposit(depositRequest)

        // Then
        assertNotNull(result)
        assertEquals(BigDecimal("150.00"), result.balance)
        assertEquals(existingAccount.accountNumber, result.accountNumber)
        assertEquals(existingAccount.accountHolderName, result.accountHolderName)

        verify(accountRepository).findByAccountNumber(depositRequest.accountNumber)
        verify(accountRepository).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when depositing into non-existent account`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC9999999999999999",
            amount = BigDecimal("50.00")
        )

        `when`(accountRepository.findByAccountNumber(depositRequest.accountNumber))
            .thenReturn(Optional.empty())

        // When & Then
        val exception = assertThrows<AccountNotFoundException> {
            bankingService.deposit(depositRequest)
        }

        assertEquals("Account with number 'ACC9999999999999999' not found", exception.message)
        verify(accountRepository).findByAccountNumber(depositRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when depositing into inactive account`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00")
        )

        val inactiveAccount = Account(
            id = 1L,
            user = user,
            accountNumber = depositRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.INACTIVE
        )

        `when`(accountRepository.findByAccountNumber(depositRequest.accountNumber))
            .thenReturn(Optional.of(inactiveAccount))

        // When & Then
        val exception = assertThrows<InvalidAccountOperationException> {
            bankingService.deposit(depositRequest)
        }

        assertEquals("Cannot deposit into account with status INACTIVE. Account must be ACTIVE", exception.message)
        verify(accountRepository).findByAccountNumber(depositRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when depositing into closed account`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00")
        )

        val closedAccount = Account(
            id = 1L,
            user = user,
            accountNumber = depositRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.CLOSED
        )

        `when`(accountRepository.findByAccountNumber(depositRequest.accountNumber))
            .thenReturn(Optional.of(closedAccount))

        // When & Then
        val exception = assertThrows<InvalidAccountOperationException> {
            bankingService.deposit(depositRequest)
        }

        assertEquals("Cannot deposit into account with status CLOSED. Account must be ACTIVE", exception.message)
        verify(accountRepository).findByAccountNumber(depositRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when depositing into frozen account`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00")
        )

        val frozenAccount = Account(
            id = 1L,
            user = user,
            accountNumber = depositRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.FROZEN
        )

        `when`(accountRepository.findByAccountNumber(depositRequest.accountNumber))
            .thenReturn(Optional.of(frozenAccount))

        // When & Then
        val exception = assertThrows<InvalidAccountOperationException> {
            bankingService.deposit(depositRequest)
        }

        assertEquals("Cannot deposit into account with status FROZEN. Account must be ACTIVE", exception.message)
        verify(accountRepository).findByAccountNumber(depositRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when deposit amount is zero`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal.ZERO
        )

        val activeAccount = Account(
            id = 1L,
            user = user,
            accountNumber = depositRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(depositRequest.accountNumber))
            .thenReturn(Optional.of(activeAccount))

        // When & Then
        val exception = assertThrows<InvalidAmountException> {
            bankingService.deposit(depositRequest)
        }

        assertEquals("Deposit amount must be greater than zero", exception.message)
        verify(accountRepository).findByAccountNumber(depositRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when deposit amount is negative`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("-50.00")
        )

        val activeAccount = Account(
            id = 1L,
            user = user,
            accountNumber = depositRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(depositRequest.accountNumber))
            .thenReturn(Optional.of(activeAccount))

        // When & Then
        val exception = assertThrows<InvalidAmountException> {
            bankingService.deposit(depositRequest)
        }

        assertEquals("Deposit amount must be greater than zero", exception.message)
        verify(accountRepository).findByAccountNumber(depositRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    // Withdraw Tests
    @Test
    fun `should withdraw successfully from active account`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00")
        )

        val existingAccount = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        val expectedUpdatedAccount = existingAccount.copy(balance = BigDecimal("50.00"))

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(existingAccount))
        `when`(accountRepository.save(any(Account::class.java)))
            .thenReturn(expectedUpdatedAccount)

        // When
        val result = bankingService.withdraw(withdrawRequest)

        // Then
        assertNotNull(result)
        assertEquals(BigDecimal("50.00"), result.balance)
        assertEquals(existingAccount.accountNumber, result.accountNumber)
        assertEquals(existingAccount.accountHolderName, result.accountHolderName)

        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when withdrawing from non-existent account`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC9999999999999999",
            amount = BigDecimal("50.00")
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.empty())

        // When & Then
        val exception = assertThrows<AccountNotFoundException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Account with number 'ACC9999999999999999' not found", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test fun `should throw exception when withdrawing from inactive account`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00")
        )

        val inactiveAccount = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.INACTIVE
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(inactiveAccount))

        // When & Then
        val exception = assertThrows<InvalidAccountOperationException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Cannot withdraw from account with status INACTIVE. Account must be ACTIVE", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when withdrawing from closed account`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00")
        )

        val closedAccount = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.CLOSED
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(closedAccount))

        // When & Then
        val exception = assertThrows<InvalidAccountOperationException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Cannot withdraw from account with status CLOSED. Account must be ACTIVE", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when withdrawing from frozen account`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("50.00")
        )

        val frozenAccount = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.FROZEN
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(frozenAccount))

        // When & Then
        val exception = assertThrows<InvalidAccountOperationException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Cannot withdraw from account with status FROZEN. Account must be ACTIVE", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when withdrawing from account with insufficient funds`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("150.00")
        )

        val account = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(account))

        // When & Then
        val exception = assertThrows<InsufficientFundsException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Insufficient funds in account ACC1234567890123456", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when withdrawing amount is zero`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal.ZERO
        )

        val account = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(account))

        // When & Then
        val exception = assertThrows<InvalidAmountException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Withdrawal amount must be greater than zero", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when withdrawing amount is negative`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("-50.00")
        )

        val account = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(account))

        // When & Then
        val exception = assertThrows<InvalidAmountException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Withdrawal amount must be greater than zero", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when withdrawing amount is greater than balance`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC1234567890123456",
            amount = BigDecimal("150.00")
        )

        val account = Account(
            id = 1L,
            user = user,
            accountNumber = withdrawRequest.accountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(withdrawRequest.accountNumber))
            .thenReturn(Optional.of(account))

        // When & Then
        val exception = assertThrows<InsufficientFundsException> {
            bankingService.withdraw(withdrawRequest)
        }

        assertEquals("Insufficient funds in account ACC1234567890123456", exception.message)
        verify(accountRepository).findByAccountNumber(withdrawRequest.accountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    // transfer Tests
    @Test
    fun `should transfer successfully from active account to active account`() {
        // Given
        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC1234567890123456",
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("50.00")
        )

        val fromAccount = Account(
            id = 1L,
            user = user,
            accountNumber = transferRequest.fromAccountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        val toAccount = Account(
            id = 2L,
            user = user, // for simplicity, we are using the same user for both accounts
            accountNumber = transferRequest.toAccountNumber,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(transferRequest.fromAccountNumber))
            .thenReturn(Optional.of(fromAccount))
        `when`(accountRepository.findByAccountNumber(transferRequest.toAccountNumber))
            .thenReturn(Optional.of(toAccount))

        val updatedFromAccount = fromAccount.copy(balance = fromAccount.balance.subtract(transferRequest.amount))
        val updatedToAccount = toAccount.copy(balance = toAccount.balance.add(transferRequest.amount))

        `when`(accountRepository.save(any(Account::class.java)))
            .thenReturn(updatedFromAccount)
            .thenReturn(updatedToAccount)

        // When
        val (fromAccountResult, toAccountResult) = bankingService.transfer(transferRequest)

        // Then
        assertNotNull(fromAccountResult)
        assertNotNull(toAccountResult)
        assertEquals(BigDecimal("50.00"), fromAccountResult.balance)
        assertEquals(fromAccount.accountNumber, fromAccountResult.accountNumber)
        assertEquals(fromAccount.accountHolderName, fromAccountResult.accountHolderName)
        assertEquals(BigDecimal("150.00"), toAccountResult.balance)
        assertEquals(toAccount.accountNumber, toAccountResult.accountNumber)
        assertEquals(toAccount.accountHolderName, toAccountResult.accountHolderName)

        verify(accountRepository).findByAccountNumber(transferRequest.fromAccountNumber)
        verify(accountRepository).findByAccountNumber(transferRequest.toAccountNumber)
        verify(accountRepository, times(2)).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when transferring to non-existent account`() {
        // Given
        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC9999999999999999",
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("50.00")
        )

        val fromAccount = Account(
            id = 1L,
            user = user,
            accountNumber = transferRequest.fromAccountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(transferRequest.fromAccountNumber))
            .thenReturn(Optional.of(fromAccount))

        `when`(accountRepository.findByAccountNumber(transferRequest.toAccountNumber))
            .thenReturn(Optional.empty())

        // When & Then
        val exception = assertThrows<AccountNotFoundException> {
            bankingService.transfer(transferRequest)
        }

        assertEquals("Account with number 'ACC1234567890123457' not found", exception.message)
        verify(accountRepository).findByAccountNumber(transferRequest.fromAccountNumber)
        verify(accountRepository).findByAccountNumber(transferRequest.toAccountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }
    
    @Test
    fun `should throw exception when transferring from non-existent account`() {
        // Given
        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC1234567890123456",
            toAccountNumber = "ACC9999999999999999",
            amount = BigDecimal("50.00")
        )

        `when`(accountRepository.findByAccountNumber(transferRequest.fromAccountNumber))
            .thenReturn(Optional.empty())

        // When & Then
        val exception = assertThrows<AccountNotFoundException> {
            bankingService.transfer(transferRequest)
        } 
        
        assertEquals("Account with number 'ACC1234567890123456' not found", exception.message)
        verify(accountRepository).findByAccountNumber(transferRequest.fromAccountNumber)
        verify(accountRepository, never()).findByAccountNumber(transferRequest.toAccountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }
    
    @Test
    fun `should throw exception when transferring from account with insufficient funds`() {

        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC1234567890123456",
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("150.00")
        )

        val fromAccount = Account(
            id = 1L,
            user = user,
            accountNumber = transferRequest.fromAccountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        val toAccount = Account(
            id = 2L,
            user = user, // for simplicity, we are using the same user for both accounts
            accountNumber = transferRequest.toAccountNumber,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(transferRequest.fromAccountNumber))
            .thenReturn(Optional.of(fromAccount))
        `when`(accountRepository.findByAccountNumber(transferRequest.toAccountNumber))
            .thenReturn(Optional.of(toAccount))
        `when`(accountRepository.save(any(Account::class.java)))
            .thenReturn(fromAccount)
        `when`(accountRepository.save(any(Account::class.java)))
            .thenReturn(toAccount)

        // When & Then
        val exception = assertThrows<InsufficientFundsException> {
            bankingService.transfer(transferRequest)
        }

        assertEquals("Insufficient funds in account ACC1234567890123456", exception.message)
        verify(accountRepository).findByAccountNumber(transferRequest.fromAccountNumber)
        verify(accountRepository).findByAccountNumber(transferRequest.toAccountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when transferring amount is zero`() {
        // Given
        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC1234567890123456",
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("0.00")
        )

        val fromAccount = Account(
            id = 1L,
            user = user,
            accountNumber = transferRequest.fromAccountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        val toAccount = Account(
            id = 2L,
            user = user, // for simplicity, we are using the same user for both accounts
            accountNumber = transferRequest.toAccountNumber,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(transferRequest.fromAccountNumber))
            .thenReturn(Optional.of(fromAccount))
        `when`(accountRepository.findByAccountNumber(transferRequest.toAccountNumber))
            .thenReturn(Optional.of(toAccount))

        // When & Then
        val exception = assertThrows<InvalidAmountException> {
            bankingService.transfer(transferRequest)
        }

        assertEquals("Transfer amount must be greater than zero", exception.message)
        verify(accountRepository).findByAccountNumber(transferRequest.fromAccountNumber)
        verify(accountRepository).findByAccountNumber(transferRequest.toAccountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when transferring amount is negative`() {
        // Given
        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC1234567890123456",
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("-50.00")
        )

        val fromAccount = Account(
            id = 1L,
            user = user,
            accountNumber = transferRequest.fromAccountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        val toAccount = Account(
            id = 2L,
            user = user, // for simplicity, we are using the same user for both accounts
            accountNumber = transferRequest.toAccountNumber,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(transferRequest.fromAccountNumber))
            .thenReturn(Optional.of(fromAccount))
        `when`(accountRepository.findByAccountNumber(transferRequest.toAccountNumber))
            .thenReturn(Optional.of(toAccount))

        // When & Then
        val exception = assertThrows<InvalidAmountException> {
            bankingService.transfer(transferRequest)
        }

        assertEquals("Transfer amount must be greater than zero", exception.message)
        verify(accountRepository).findByAccountNumber(transferRequest.fromAccountNumber)
        verify(accountRepository).findByAccountNumber(transferRequest.toAccountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }

    @Test
    fun `should throw exception when transferring amount is greater than balance`() {
        // Given
        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC1234567890123456",
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("150.00")
        )

        val fromAccount = Account(
            id = 1L,
            user = user,
            accountNumber = transferRequest.fromAccountNumber,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        val toAccount = Account(
            id = 2L,
            user = user, // for simplicity, we are using the same user for both accounts
            accountNumber = transferRequest.toAccountNumber,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            balance = BigDecimal("100.00"),
            accountType = Account.AccountType.SAVINGS,
            status = Account.AccountStatus.ACTIVE
        )

        `when`(accountRepository.findByAccountNumber(transferRequest.fromAccountNumber))
            .thenReturn(Optional.of(fromAccount))
        `when`(accountRepository.findByAccountNumber(transferRequest.toAccountNumber))
            .thenReturn(Optional.of(toAccount))

        // When & Then
        val exception = assertThrows<InsufficientFundsException> {
            bankingService.transfer(transferRequest)
        }

        assertEquals("Insufficient funds in account ACC1234567890123456", exception.message)
        verify(accountRepository).findByAccountNumber(transferRequest.fromAccountNumber)
        verify(accountRepository).findByAccountNumber(transferRequest.toAccountNumber)
        verify(accountRepository, never()).save(any(Account::class.java))
    }
}
