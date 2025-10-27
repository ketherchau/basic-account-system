package com.example.banking.config

import com.example.banking.domain.User
import com.example.banking.repository.UserRepository
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.CommandLineRunner
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
class DataInitializer @Autowired constructor(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder
) : CommandLineRunner {

    override fun run(vararg args: String?) {
        if (userRepository.count() == 0L) {
            createDefaultUsers()
        }
    }

    private fun createDefaultUsers() {
        // Create admin user
        val admin = User(
            username = "admin",
            email = "admin@bank.com",
            passwordHash = passwordEncoder.encode("Admin123!"),
            firstName = "System",
            lastName = "Administrator",
            phoneNumber = "+1234567890",
            role = User.UserRole.ADMIN,
            status = User.UserStatus.ACTIVE
        )

        // Create manager user
        val manager = User(
            username = "manager",
            email = "manager@bank.com",
            passwordHash = passwordEncoder.encode("Manager123!"),
            firstName = "Branch",
            lastName = "Manager",
            phoneNumber = "+1234567891",
            role = User.UserRole.MANAGER,
            status = User.UserStatus.ACTIVE
        )

        // Create employee user
        val employee = User(
            username = "employee",
            email = "employee@bank.com",
            passwordHash = passwordEncoder.encode("Employee123!"),
            firstName = "Bank",
            lastName = "Employee",
            phoneNumber = "+1234567892",
            role = User.UserRole.EMPLOYEE,
            status = User.UserStatus.ACTIVE
        )

        // Create customer user
        val customer = User(
            username = "customer",
            email = "alex.mac@example.com",
            passwordHash = passwordEncoder.encode("Customer123!"),
            firstName = "Alex",
            lastName = "Mac",
            phoneNumber = "+1234567893",
            role = User.UserRole.CUSTOMER,
            status = User.UserStatus.ACTIVE
        )

        userRepository.saveAll(listOf(admin, manager, employee, customer))
        println("Default users created successfully!")
    }
}
