package com.example.banking.controller

import com.example.banking.domain.User
import com.example.banking.domain.Account
import com.example.banking.dto.CreateAccountRequest
import com.example.banking.dto.DepositRequest
import com.example.banking.dto.WithdrawRequest
import com.example.banking.dto.TransferRequest
import com.example.banking.dto.RegisterRequest
import com.example.banking.dto.UserResponse
import com.example.banking.dto.LoginRequest
import com.example.banking.dto.AuthResponse
import com.example.banking.service.AuthService
import com.example.banking.repository.UserRepository
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.web.context.WebApplicationContext
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import com.example.banking.service.JwtService
import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.mockito.Mockito.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureWebMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@SpringBootTest
@AutoConfigureWebMvc
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AccountControllerIntegrationTest @Autowired constructor(
    private val webApplicationContext: WebApplicationContext,
    private val objectMapper: ObjectMapper
) {
    private lateinit var mockMvc: MockMvc

    private lateinit var user: UserResponse
    private lateinit var user2: UserResponse

    private lateinit var user_1_token: String
    private lateinit var user_2_token: String

    @BeforeAll
    fun setupAll() {
        mockMvc = MockMvcBuilders
            .webAppContextSetup(webApplicationContext)
            .build()

        val (user, user2) = createTestUser()
        this.user = user
        this.user2 = user2
    }

    // Helper method to create a test user
    private fun createTestUser(): Pair<UserResponse, UserResponse> {
        val registerRequest = RegisterRequest(
            username = "testuser",
            email = "test@example.com",
            password = "Password123!",
            firstName = "Alex",
            lastName = "Mac",
            phoneNumber = "+1234567890",
            role = User.UserRole.CUSTOMER
        )

        val result = mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val userResponse = objectMapper.readValue(
            result.response.contentAsString,
            UserResponse::class.java
        )

        // Login the user
        val loginRequest = LoginRequest(
            username = "testuser",
            password = "Password123!"
        )

        val loginResult = mockMvc.perform(
            post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(loginRequest))
        )
            .andExpect(status().isOk)
            .andReturn()

        user_1_token = objectMapper.readValue(loginResult.response.contentAsString, AuthResponse::class.java).token

        // user 2
        val registerRequest2 = RegisterRequest(
            username = "testuser2",
            email = "test2@example.com",
            password = "Password123!",
            firstName = "Jane",
            lastName = "Will",
            phoneNumber = "+1234567891",
            role = User.UserRole.CUSTOMER
        )

        val result2 = mockMvc.perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(registerRequest2))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val userResponse2 = objectMapper.readValue(
            result2.response.contentAsString,
            UserResponse::class.java
        )

        val loginRequest2 = LoginRequest(
            username = "testuser2",
            password = "Password123!"
        )

        val loginResult2 = mockMvc.perform(
            post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(loginRequest2))
        )
            .andExpect(status().isOk)
            .andReturn()

        user_2_token = objectMapper.readValue(loginResult2.response.contentAsString, AuthResponse::class.java).token

        return Pair(userResponse, userResponse2)
    }

    @Test
    fun `should create account successfully via REST API`() {
        // Given
        val request = CreateAccountRequest(
            userId = user.id,
            accountHolderName = user.firstName + " " + user.lastName,
            email = user.email,
            phoneNumber = user.phoneNumber,
            initialDeposit = BigDecimal("150.00"),
            accountType = Account.AccountType.SAVINGS
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isCreated)
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.accountNumber").exists())
            .andExpect(jsonPath("$.accountHolderName").value(user.firstName + " " + user.lastName))
            .andExpect(jsonPath("$.email").value(user.email))
            .andExpect(jsonPath("$.balance").value(150.00))
            .andExpect(jsonPath("$.accountType").value(Account.AccountType.SAVINGS.name))
            .andExpect(jsonPath("$.status").value(Account.AccountStatus.ACTIVE.name))
    }

    @Test
    fun `should return 400 when email already exists`() {
        // Given - Create first account
        val firstRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = user.firstName + " " + user.lastName,
            email = user.email,
            phoneNumber = user.phoneNumber,
            initialDeposit = BigDecimal("150.00"),
            accountType = Account.AccountType.SAVINGS
        )

        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(firstRequest))
        ).andExpect(status().isCreated)

        // When - Try to create account with same email
        val duplicateRequest = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = user2.firstName + " " + user2.lastName,
            email = user.email,
            phoneNumber = user2.phoneNumber,
            initialDeposit = BigDecimal("150.00"),
            accountType = Account.AccountType.SAVINGS
        )

        // Then
        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicateRequest))
        )
            .andExpect(status().isConflict)
    }

    @Test
    fun `should return 400 when initial deposit is below minimum`() {
        // Given
        val request = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("50.00"), // Below minimum 100.00 for savings
            accountType = Account.AccountType.SAVINGS
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when account holder name is blank`() {
        // Given
        val request = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("150.00")
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when email is invalid`() {
        // Given
        val request = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "invalid-email",
            initialDeposit = BigDecimal("150.00")
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when initial deposit is negative`() {
        // Given
        val request = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("-50.00")
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should retrieve account by account number`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("150.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When & Then - Retrieve the account
        mockMvc.perform(get("/api/accounts/$accountNumber"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.accountNumber").value(accountNumber))
            .andExpect(jsonPath("$.accountHolderName").value("Alex Mac"))
            .andExpect(jsonPath("$.balance").value(150.00))
    }

    @Test
    fun `should return 404 when account not found`() {
        // When & Then
        mockMvc.perform(get("/api/accounts/ACC999999999"))
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should retrieve all accounts summary`() {
        // Given - Create multiple accounts
        val request1 = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("150.00")
        )

        val request2 = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("200.00")
        )

        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request1))
        ).andExpect(status().isCreated)

        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request2))
        ).andExpect(status().isCreated)

        // When & Then
        mockMvc.perform(get("/api/accounts"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].accountHolderName").exists())
            .andExpect(jsonPath("$[1].accountHolderName").exists())
    }

    @Test
    fun `should search accounts by name`() {
        // Given - Create account
        val request = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("150.00")
        )

        mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        ).andExpect(status().isCreated)

        // When & Then - Search by partial name
        mockMvc.perform(get("/api/accounts/search").param("name", "Alex"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isArray)
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].accountHolderName").value(user.firstName + " " + user.lastName))
    }

    // Deposit Integration Tests
    @Test
    fun `should deposit successfully via REST API`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Deposit into the account
        val depositRequest = DepositRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("50.00"),
            description = "Salary deposit"
        )

        // Then - Deposit should succeed and balance should be updated
        mockMvc.perform(
            post("/api/accounts/$accountNumber/deposit")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(depositRequest))
        )
            .andExpect(status().isOk)
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.accountNumber").value(accountNumber))
            .andExpect(jsonPath("$.balance").value(150.00))
            .andExpect(jsonPath("$.accountHolderName").value("Alex Mac"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
    }

    @Test
    fun `should return 404 when depositing into non-existent account`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "ACC9999999999999999",
            amount = BigDecimal("50.00")
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts/ACC9999999999999999/deposit")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(depositRequest))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should return 400 when deposit amount is zero`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to deposit zero amount
        val depositRequest = DepositRequest(
            accountNumber = accountNumber,
            amount = BigDecimal.ZERO
        )

        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/deposit")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(depositRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when deposit amount is negative`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to deposit negative amount
        val depositRequest = DepositRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("-50.00")
        )

        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/deposit")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(depositRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when account number in deposit path does not match request body`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Deposit with mismatched account numbers
        val depositRequest = DepositRequest(
            accountNumber = "ACC9999999999999999", // Different account number
            amount = BigDecimal("50.00")
        )

        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/deposit") // Path has correct account number
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(depositRequest)) // Body has different account number
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when deposit request has invalid account number format`() {
        // Given
        val depositRequest = DepositRequest(
            accountNumber = "INVALID", // Invalid format
            amount = BigDecimal("50.00")
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts/INVALID/deposit")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(depositRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when deposit amount has too many decimal places`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to deposit with too many decimal places
        val depositRequest = DepositRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("50.001") // More than 2 decimal places
        )

        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/deposit")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(depositRequest))
        )
            .andExpect(status().isBadRequest)
    }


    fun `should withdraw successfully via REST API`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Withdraw from the account
        val withdrawRequest = WithdrawRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("50.00")
        )
        
        // Then - Withdraw should succeed and balance should be updated
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isOk)
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.accountNumber").value(accountNumber))
            .andExpect(jsonPath("$.balance").value(50.00))
            .andExpect(jsonPath("$.accountHolderName").value("Alex Mac"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
    }

    @Test
    fun `should return 404 when withdrawing from non-existent account`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC9999999999999999",
            amount = BigDecimal("50.00")
        )
        
        // When & Then
        mockMvc.perform(
            post("/api/accounts/ACC9999999999999999/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should return 400 when withdrawing amount is zero`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to withdraw zero amount
        val withdrawRequest = WithdrawRequest(
            accountNumber = accountNumber,
            amount = BigDecimal.ZERO
        )
        
        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when withdrawing amount is negative`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to withdraw negative amount
        val withdrawRequest = WithdrawRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("-50.00")
        )
        
        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when account number in withdraw path does not match request body`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Withdraw with mismatched account numbers
        val withdrawRequest = WithdrawRequest(
            accountNumber = "ACC9999999999999999", // Different account number
            amount = BigDecimal("50.00")
        )
        
        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw") // Path has correct account number
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest)) // Body has different account number
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when withdraw request has invalid account number format`() {
        // Given
        val withdrawRequest = WithdrawRequest(
            accountNumber = "INVALID", // Invalid format
            amount = BigDecimal("50.00")
        )

        // When & Then
        mockMvc.perform(
            post("/api/accounts/INVALID/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when withdraw amount has too many decimal places`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to withdraw with too many decimal places
        val withdrawRequest = WithdrawRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("50.001") // More than 2 decimal places
        )
        
        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when withdraw amount has too many integer digits`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to withdraw with too many integer digits
        val withdrawRequest = WithdrawRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("1000000000000000000.00") // More than 17 integer digits
        )
        
        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when withdraw amount is too large`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to withdraw with too large amount
        val withdrawRequest = WithdrawRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("1000000000000000000.00") // More than 17 integer digits
        )
        
        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when withdraw amount is too small`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        // When - Try to withdraw with too small amount
        val withdrawRequest = WithdrawRequest(
            accountNumber = accountNumber,
            amount = BigDecimal("0.001") // Less than 0.01
        )
        
        // Then
        mockMvc.perform(
            post("/api/accounts/$accountNumber/withdraw")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(withdrawRequest))
        )
            .andExpect(status().isBadRequest)
    }

    // transfer Tests
    @Test
    fun `should transfer successfully from active account to active account`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createRequest2 = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        val createResult2 = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest2))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber2 = objectMapper.readTree(createResult2.response.contentAsString)["accountNumber"].asText()

        // When - Transfer from the account
        val transferRequest = TransferRequest(
            fromAccountNumber = accountNumber,
            toAccountNumber = accountNumber2,
            amount = BigDecimal("50.00"),
            description = "Transfer to Jane Will"
        )
        
        // Then - Transfer should succeed and balance should be updated
        mockMvc.perform(
            post("/api/accounts/$accountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isOk)
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.fromAccount.accountNumber").value(accountNumber))
            .andExpect(jsonPath("$.fromAccount.accountHolderName").value("Alex Mac"))
            .andExpect(jsonPath("$.fromAccount.balance").value(50.00))
            .andExpect(jsonPath("$.fromAccount.accountType").value("SAVINGS"))
            .andExpect(jsonPath("$.fromAccount.status").value("ACTIVE"))
            .andExpect(jsonPath("$.fromAccount.createdAt").exists())
            .andExpect(jsonPath("$.fromAccount.updatedAt").exists())
            .andExpect(jsonPath("$.toAccount.accountNumber").value(accountNumber2))
            .andExpect(jsonPath("$.toAccount.accountHolderName").value("Jane Will"))
            .andExpect(jsonPath("$.toAccount.balance").value(150.00))
    }

    @Test
    fun `should return 404 when transferring to non-existent account`() {

        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        val transferRequest = TransferRequest(
            fromAccountNumber = accountNumber,
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("50.00")
        )

        mockMvc.perform(
            post("/api/accounts/$accountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should return 404 when transferring from non-existent account`() {
        // Given
        val transferRequest = TransferRequest(
            fromAccountNumber = "ACC1234567890123456",
            toAccountNumber = "ACC1234567890123457",
            amount = BigDecimal("50.00")
        )
        val fromAccountNumber = "ACC1234567890123456"
        
        mockMvc.perform(
            post("/api/accounts/$fromAccountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isNotFound)
    }

    @Test
    fun `should return 400 when transferring amount is zero`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createRequest2 = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        val createResult2 = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest2))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber2 = objectMapper.readTree(createResult2.response.contentAsString)["accountNumber"].asText()

        val transferRequest = TransferRequest(
            fromAccountNumber = accountNumber,
            toAccountNumber = accountNumber2,
            amount = BigDecimal("0.00")
        )

        mockMvc.perform(
            post("/api/accounts/$accountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when transferring amount is negative`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createRequest2 = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        val createResult2 = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest2))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber2 = objectMapper.readTree(createResult2.response.contentAsString)["accountNumber"].asText()

        val transferRequest = TransferRequest(
            fromAccountNumber = accountNumber,
            toAccountNumber = accountNumber2,
            amount = BigDecimal("-50.00")
        )

        mockMvc.perform(
            post("/api/accounts/$accountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when transferring amount is greater than balance`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createRequest2 = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        val createResult2 = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest2))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber2 = objectMapper.readTree(createResult2.response.contentAsString)["accountNumber"].asText()

        val transferRequest = TransferRequest(
            fromAccountNumber = accountNumber,
            toAccountNumber = accountNumber2,
            amount = BigDecimal("150.00")
        )

        mockMvc.perform(
            post("/api/accounts/$accountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when transferring amount has too many decimal places`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createRequest2 = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        val createResult2 = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest2))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber2 = objectMapper.readTree(createResult2.response.contentAsString)["accountNumber"].asText()

        val transferRequest = TransferRequest(
            fromAccountNumber = accountNumber,
            toAccountNumber = accountNumber2,
            amount = BigDecimal("50.001")
        )

        mockMvc.perform(
            post("/api/accounts/$accountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 400 when transferring amount has too many integer digits`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createRequest2 = CreateAccountRequest(
            userId = user2.id,
            accountHolderName = "Jane Will",
            email = "jane.will@example.com",
            initialDeposit = BigDecimal("100.00")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        val createResult2 = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest2))
        )
            .andExpect(status().isCreated)
            .andReturn()

        val accountNumber2 = objectMapper.readTree(createResult2.response.contentAsString)["accountNumber"].asText()

        val transferRequest = TransferRequest(
            fromAccountNumber = accountNumber,
            toAccountNumber = accountNumber2,
            amount = BigDecimal("1000000000000000000.00")
        )

        mockMvc.perform(
            post("/api/accounts/$accountNumber/transfer")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(transferRequest))
        )
            .andExpect(status().isBadRequest)
    }

    // get account balance Tests
    @Test
    fun `should retrieve account balance`() {
        // Given - Create account first
        val createRequest = CreateAccountRequest(
            userId = user.id,
            accountHolderName = "Alex Mac",
            email = "alex.mac@example.com",
            initialDeposit = BigDecimal("100.0")
        )

        val createResult = mockMvc.perform(
            post("/api/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createRequest))
        )
            .andExpect(status().isCreated)
            .andReturn()
            
        val accountNumber = objectMapper.readTree(createResult.response.contentAsString)["accountNumber"].asText()

        mockMvc.perform(get("/api/accounts/$accountNumber/balance"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").value(BigDecimal("100.0")))
    }

    @Test
    fun `should return 404 when account balance not found`() {
        // When & Then
        mockMvc.perform(get("/api/accounts/ACC999999999/balance"))
            .andExpect(status().isNotFound)
    }
}   
