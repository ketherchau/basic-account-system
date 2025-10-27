# Banking System - Kotlin Spring Boot

A comprehensive banking system built with Kotlin and Spring Boot that simulates basic banking operations using Test-Driven Development (TDD) principles. The system reflects real-world banking constraints and provides a REST API for account management.

## Features

### Authentication & Authorization
- ✅ JWT-based authentication
- ✅ Role-based access control (ADMIN, MANAGER, EMPLOYEE, CUSTOMER)
- ✅ Secure password hashing with bcrypt
- ✅ User registration and login
- ✅ Password change functionality
- ✅ Profile management
- ✅ Method-level security annotations

### Account Creation
- ✅ Create accounts with initial deposits
- ✅ Automatic account number generation
- ✅ Email uniqueness validation
- ✅ Minimum deposit requirements:
  - Savings: $100 minimum
  - Checking: $50 minimum
  - Business: $500 minimum
- ✅ Account types: SAVINGS, CHECKING, BUSINESS
- ✅ Account status management (ACTIVE, INACTIVE, CLOSED, FROZEN)

### Account Management
- ✅ Retrieve account by account number or ID
- ✅ List all accounts with filtering by status
- ✅ Search accounts by account holder name
- ✅ Get account statistics

### Banking Constraints
- ✅ Unique account numbers and emails
- ✅ Balance validation (cannot be negative)
- ✅ Account type-specific minimum deposits
- ✅ Proper database relationships and constraints

## Technology Stack

- **Language**: Kotlin 1.8.22
- **Framework**: Spring Boot 3.1.5
- **Database**: PostgreSQL
- **Migration**: Flyway
- **Testing**: JUnit 5, Mockito, TestContainers
- **Build Tool**: Maven

## Project Structure

```
src/
├── main/
│   ├── kotlin/com/example/banking/
│   │   ├── BankingSystemApplication.kt          # Main application class
│   │   ├── config/                               # Configuration classes
│   │   │   ├── DataInitializer.kt                # Database initialization
│   │   │   ├── SecurityConfig.kt                 # Spring Security configuration
│   │   ├── controller/                           # REST API controllers
│   │   │   ├── AccountController.kt              # Account management endpoints
│   │   │   ├── AuthController.kt                 # Authentication endpoints
│   │   ├── domain/                               # Domain entities
│   │   │   ├── Account.kt                        # Account entity
│   │   │   ├── User.kt                           # User entity for authentication
│   │   ├── dto/                                  # Data Transfer Objects
│   │   │   ├── AccountDto.kt                     # Account-related DTOs
│   │   │   ├── AuthDto.kt                        # Authentication DTOs
│   │   ├── exception/BankingException.kt         # Custom exceptions
│   │   ├── repository/                           # Data access layer
│   │   │   ├── AccountRepository.kt              # Account data access
│   │   │   ├── UserRepository.kt                 # User data access
│   │   └── service/                              # Business logic services
│   │       ├── AuthService.kt                    # Authentication service
│   │       ├── BankingService.kt                 # Account operations
│   │       ├── JwtAuthenticationEntryPoint.kt   # JWT authentication error handling
│   │       ├── JwtAuthenticationFilter.kt       # JWT token validation filter
│   │       ├── JwtService.kt                     # JWT token management
│   │       └── UserDetailsServiceImpl.kt         # User details service
│   └── resources/
│       ├── application.properties                # Application configuration
│       └── db/migration/V1__Create_accounts_table.sql  # Database schema
└── test/
    ├── kotlin/com/example/banking/
    │   ├── controller/
    │   │   ├── AccountControllerIntegrationTest.kt    # Account endpoint tests
    │   │   └── AuthControllerIntegrationTest.kt       # Authentication endpoint tests
    │   └── service/
    │       ├── AuthServiceTest.kt                      # Authentication service tests
    │       ├── BankingServiceTest.kt                  # Banking service tests
    │       └── JwtServiceTest.kt                      # JWT service tests
    └── resources/
        └── application-test.properties           # Test configuration
```

## Default Users

The application creates default users on startup for testing purposes:

| Username | Password | Role | Description |
|----------|----------|------|-------------|
| admin | Admin123! | ADMIN | System administrator with full access |
| manager | Manager123! | MANAGER | Branch manager with user and account management |
| employee | Employee123! | EMPLOYEE | Bank employee for account operations |
| customer | Customer123! | CUSTOMER | Regular customer user |

## Prerequisites

- **Java 17** (Java 25 has compatibility issues with Kotlin compiler)
- **Maven 3.6+**
- **PostgreSQL** (for production)
- **H2 Database** (for testing)

## Installation & Setup

### 1. Clone the Repository
```bash
git clone <repository-url>
cd banking-system
```

### 2. Set up PostgreSQL Database
```sql
CREATE DATABASE banking_db;
CREATE USER banking_user WITH PASSWORD 'banking_password';
GRANT ALL PRIVILEGES ON DATABASE banking_db TO banking_user;
```

### 3. Configure Database Connection
Update `src/main/resources/application.properties` with your database credentials:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/banking_db
spring.datasource.username=banking_user
spring.datasource.password=banking_password
```

### 4. Run the Application
```bash
# Force Java 19 (workaround for Java 25 compatibility)
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-19.jdk/Contents/Home

# Run unit tests
mvn test clean

# Run with H2 database
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Test health endpoint
curl http://localhost:8080/api/accounts/health
# Returns: {"status":"OK","timestamp":"..."}
```

The application will start on `http://localhost:8080`


### 5. Create New Component (TDD)
```
1. Create new unit test case under /test/service
2. Create new data class under /dto
3. Create new service under /service
4. Create new integration test case under /test/controller
5. Create new controller under /controller
```

## API Endpoints

### Authentication

#### Register User
```http
POST /api/auth/register
Content-Type: application/json
Authorization: Bearer {token}

{
  "username": "alexMac",
  "email": "alex.mac@example.com",
  "password": "SecurePass123!",
  "firstName": "Alex",
  "lastName": "Mac",
  "phoneNumber": "+1234567890",
  "role": "CUSTOMER"
}
```

#### Login
```http
POST /api/auth/login
Content-Type: application/json

{
  "username": "alexMac",
  "password": "SecurePass123!"
}
```

Response:
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "type": "Bearer",
  "user": {
    "id": 1,
    "username": "alexMac",
    "email": "alex.mac@example.com",
    "firstName": "Alex",
    "lastName": "Mac",
    "phoneNumber": "+1234567890",
    "role": "CUSTOMER",
    "status": "ACTIVE",
    "createdAt": "2024-01-15T10:30:00Z",
    "updatedAt": "2024-01-15T10:30:00Z"
  }
}
```

#### Get Current User Profile
```http
GET /api/auth/me
Authorization: Bearer {token}
```

#### Change Password
```http
POST /api/auth/change-password
Content-Type: application/json
Authorization: Bearer {token}

{
  "currentPassword": "OldPass123!",
  "newPassword": "NewPass123!"
}
```

#### Update Profile
```http
PUT /api/auth/profile
Content-Type: application/json
Authorization: Bearer {token}

{
  "firstName": "Alex",
  "lastName": "Smith",
  "phoneNumber": "+1987654321"
}
```

#### Get All Users (Admin/Manager only)
```http
GET /api/auth/users
Authorization: Bearer {token}
GET /api/auth/users?role=CUSTOMER&status=ACTIVE
```

#### Get User by ID (Admin/Manager only)
```http
GET /api/auth/users/{id}
Authorization: Bearer {token}
```

#### Get User Statistics (Admin/Manager only)
```http
GET /api/auth/users/count
Authorization: Bearer {token}
```

### Account Management

#### Create Account
```http
POST /api/accounts
Content-Type: application/json

{
  "accountHolderName": "Alex Mac",
  "email": "alex.mac@example.com",
  "phoneNumber": "+1234567890",
  "initialDeposit": 150.00,
  "accountType": "SAVINGS"
}
```

### Get Account by Number
```http
GET /api/accounts/{accountNumber}
```

### Get Account by ID
```http
GET /api/accounts/id/{id}
```

### List All Accounts
```http
GET /api/accounts
GET /api/accounts?status=ACTIVE
```

### Search Accounts by Name
```http
GET /api/accounts/search?name=Alex
```

## Testing

### Run All Tests
```bash
mvn clean test
```

### Test Coverage
- **Unit Tests**: Business logic testing with Mockito
- **Integration Tests**: Full API testing with TestContainers
- **Database Tests**: H2 in-memory database for fast testing

### Test Structure
- `BankingServiceTest`: Unit tests for service layer
- `AccountControllerIntegrationTest`: Integration tests for REST API

## Banking Constraints Implemented

### Account Creation Rules
1. **Email Uniqueness**: Each email can only be associated with one account
2. **Minimum Deposits**:
   - Savings accounts: $100 minimum
   - Checking accounts: $50 minimum
   - Business accounts: $500 minimum
3. **Account Number Generation**: Automatic generation with collision detection
4. **Validation**: Comprehensive input validation using Bean Validation

### Account States
- **ACTIVE**: Normal operational state
- **INACTIVE**: Temporarily disabled
- **CLOSED**: Permanently closed
- **FROZEN**: Suspended due to security concerns

## Database Schema

```sql
CREATE TABLE accounts (
    id BIGSERIAL PRIMARY KEY,
    account_number VARCHAR(20) UNIQUE NOT NULL,
    account_holder_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) UNIQUE NOT NULL,
    phone_number VARCHAR(20),
    balance DECIMAL(19,2) NOT NULL DEFAULT 0.00 CHECK (balance >= 0),
    account_type VARCHAR(20) NOT NULL DEFAULT 'SAVINGS',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);
```

## TDD Approach

This project was developed using Test-Driven Development principles:

1. **Write Tests First**: Tests were written before implementation
2. **Red-Green-Refactor**: Follow the TDD cycle
3. **Comprehensive Coverage**: Both unit and integration tests
4. **Real-World Scenarios**: Tests cover edge cases and banking constraints

## Future Enhancements

- [ ] Account transfers between accounts
- [ ] Transaction history
- [ ] Deposit and withdrawal operations
- [ ] Interest calculation for savings accounts
- [ ] Account statements
- [ ] Multi-currency support
- [ ] User authentication and authorization
- [ ] Audit logging

## Contributing

1. Follow TDD principles
2. Write comprehensive tests
3. Maintain code quality standards
4. Update documentation

## License

This project is licensed under the MIT License.
