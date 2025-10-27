package com.example.banking.controller

import com.example.banking.domain.Account
import com.example.banking.dto.AccountResponse
import com.example.banking.dto.AccountSummaryResponse
import com.example.banking.dto.CreateAccountRequest
import com.example.banking.dto.DepositRequest
import com.example.banking.dto.WithdrawRequest
import com.example.banking.dto.TransferRequest
import com.example.banking.service.BankingService
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.*
import java.math.BigDecimal

@RestController
@RequestMapping("/api/accounts")
open class AccountController @Autowired constructor(
    private val bankingService: BankingService
) {

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('EMPLOYEE') or hasRole('MANAGER') or hasRole('ADMIN')")
    fun createAccount(@Valid @RequestBody request: CreateAccountRequest): ResponseEntity<AccountResponse> {
        val account = bankingService.createAccount(request)
        println("account: $account")
        val response = AccountResponse.from(account)
        println("response: $response")
        return ResponseEntity.status(HttpStatus.CREATED).body(response)
    }

    @PostMapping("/{accountNumber}/deposit")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('EMPLOYEE') or hasRole('MANAGER') or hasRole('ADMIN')")
    fun deposit(@PathVariable accountNumber: String, @Valid @RequestBody request: DepositRequest): ResponseEntity<AccountResponse> {
        // Ensure the account number in the path matches the request body
        if (accountNumber != request.accountNumber) {
            return ResponseEntity.badRequest().build()
        }

        val account = bankingService.deposit(request)
        val response = AccountResponse.from(account)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/{accountNumber}/withdraw")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('EMPLOYEE') or hasRole('MANAGER') or hasRole('ADMIN')")
    fun withdraw(@PathVariable accountNumber: String, @Valid @RequestBody request: WithdrawRequest): ResponseEntity<AccountResponse> {
        // Ensure the account number in the path matches the request body
        if (accountNumber != request.accountNumber) {
            return ResponseEntity.badRequest().build()
        }

        val account = bankingService.withdraw(request)
        val response = AccountResponse.from(account)
        return ResponseEntity.ok(response)
    }

    @PostMapping("/{fromAccountNumber}/transfer")
    @PreAuthorize("hasRole('CUSTOMER') or hasRole('EMPLOYEE') or hasRole('MANAGER') or hasRole('ADMIN')")
    fun transfer(@Valid @RequestBody request: TransferRequest): ResponseEntity<Map<String, AccountResponse>> {
        // Ensure the account number in the path matches the request body
        if (request.fromAccountNumber != request.fromAccountNumber) {
            return ResponseEntity.badRequest().build()
        }

        val (fromAccount, toAccount) = bankingService.transfer(request)
        val fromAccountResponse = AccountResponse.from(fromAccount)
        val toAccountResponse = AccountResponse.from(toAccount)
        val response = mapOf(
            "fromAccount" to fromAccountResponse,
            "toAccount" to toAccountResponse
        )
        return ResponseEntity.ok(response)
    }

    @GetMapping("/{accountNumber}/balance")
    fun getAccountBalance(@PathVariable accountNumber: String): ResponseEntity<BigDecimal> {
        val account = bankingService.getAccount(accountNumber)
            ?: return ResponseEntity.notFound().build()

        return ResponseEntity.ok(account.balance)
    }

    @GetMapping("/{accountNumber}")
    fun getAccount(@PathVariable accountNumber: String): ResponseEntity<AccountResponse> {
        val account = bankingService.getAccount(accountNumber)
            ?: return ResponseEntity.notFound().build()

        val response = AccountResponse.from(account)
        return ResponseEntity.ok(response)
    }

    @GetMapping("/id/{id}")
    fun getAccountById(@PathVariable id: Long): ResponseEntity<AccountResponse> {
        val account = bankingService.getAccountById(id)
            ?: return ResponseEntity.notFound().build()

        val response = AccountResponse.from(account)
        return ResponseEntity.ok(response)
    }

    @GetMapping
    fun getAllAccounts(
        @RequestParam(required = false) status: Account.AccountStatus?
    ): ResponseEntity<List<AccountSummaryResponse>> {
        val accounts = when (status) {
            null -> bankingService.getAllAccounts()
            Account.AccountStatus.ACTIVE -> bankingService.getActiveAccounts()
            else -> bankingService.getAllAccounts().filter { it.status == status }
        }

        val responses = accounts.map { AccountSummaryResponse.from(it) }
        return ResponseEntity.ok(responses)
    }

    @GetMapping("/search")
    fun searchAccounts(@RequestParam name: String): ResponseEntity<List<AccountSummaryResponse>> {
        val accounts = bankingService.searchAccountsByName(name)
        val responses = accounts.map { AccountSummaryResponse.from(it) }
        return ResponseEntity.ok(responses)
    }

    @GetMapping("/health")
    fun health(): ResponseEntity<Map<String, String>> {
        return ResponseEntity.ok(mapOf("status" to "OK", "timestamp" to java.time.Instant.now().toString()))
    }
}
