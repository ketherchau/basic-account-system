package com.example.banking.repository

import com.example.banking.domain.Account
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface AccountRepository : JpaRepository<Account, Long> {

    fun findByAccountNumber(accountNumber: String): Optional<Account>

    fun findByEmail(email: String): Optional<Account>

    fun existsByAccountNumber(accountNumber: String): Boolean

    fun existsByEmail(email: String): Boolean

    @Query("SELECT a FROM Account a WHERE a.status = :status")
    fun findByStatus(@Param("status") status: Account.AccountStatus): List<Account>

    @Query("SELECT a FROM Account a WHERE a.accountHolderName LIKE %:name%")
    fun findByAccountHolderNameContaining(@Param("name") name: String): List<Account>

    @Query("SELECT COUNT(a) FROM Account a WHERE a.status = 'ACTIVE'")
    fun countActiveAccounts(): Long
}
