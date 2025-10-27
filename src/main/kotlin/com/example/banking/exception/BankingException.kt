package com.example.banking.exception

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ResponseStatus

open class BankingException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

@ResponseStatus(HttpStatus.BAD_REQUEST)
class InvalidAccountCreationException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.BAD_REQUEST)
class InsufficientInitialDepositException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.CONFLICT)
class AccountAlreadyExistsException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.NOT_FOUND)
class AccountNotFoundException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.BAD_REQUEST)
class InvalidAccountOperationException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.BAD_REQUEST)
class InvalidAmountException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.BAD_REQUEST)
class InsufficientFundsException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.CONFLICT)
class UserAlreadyExistsException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.NOT_FOUND)
class UserNotFoundException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.UNAUTHORIZED)
class InvalidCredentialsException(message: String) : BankingException(message)

@ResponseStatus(HttpStatus.BAD_REQUEST)
class InvalidUserOperationException(message: String) : BankingException(message)