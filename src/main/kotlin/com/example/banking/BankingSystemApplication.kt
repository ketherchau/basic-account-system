package com.example.banking

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
open class BankingSystemApplication

fun main(args: Array<String>) {
    runApplication<BankingSystemApplication>(*args)
}
