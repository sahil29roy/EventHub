# User Service Architecture

## 1. Service Responsibilities

`user-service` (port `8081`, database `eventhub_users`) is the identity, authentication, authorization, and profile management microservice for EventHub.

Key responsibilities:
- Public registration (`CUSTOMER` and `ORGANIZER` roles; `ADMIN` self-registration is strictly forbidden).
- Credential authentication with BCrypt password hashing.
- Stateless JWT access token generation and validation.
- Cryptographically random refresh token issuance, SHA-256 hash storage, rotation, reuse detection, and logout revocation.
- Role-based access control (`CUSTOMER`, `ORGANIZER`, `ADMIN`) and ownership checks.
- Self-service profile retrieval, profile update, password change, and account deactivation.
- Administrative user listing, status management, and role management.
- Idempotent initial administrator provisioning from environment variables.
- OpenAPI 3 / Swagger UI documentation.

---

## 2. Layered Package Structure

```text
com.eventhub.user/
├── UserServiceApplication.java
├── config/
│   ├── AdminInitProperties.java
│   ├── AdminInitializationConfig.java
│   ├── JwtProperties.java
│   └── OpenApiConfig.java
├── controller/
│   ├── AuthController.java
│   └── UserController.java
├── dto/
│   ├── request/
│   │   ├── ChangePasswordRequest.java
│   │   ├── LoginRequest.java
│   │   ├── RefreshTokenRequest.java
│   │   ├── RegisterRequest.java
│   │   ├── UpdateProfileRequest.java
│   │   ├── UpdateUserRoleRequest.java
│   │   └── UpdateUserStatusRequest.java
│   └── response/
│       ├── AuthResponse.java
│       ├── ErrorResponse.java
│       ├── MessageResponse.java
│       ├── PagedUserResponse.java
│       └── UserResponse.java
├── entity/
│   ├── RefreshToken.java
│   ├── Role.java
│   ├── User.java
│   └── UserStatus.java
├── exception/
│   ├── DuplicateEmailException.java
│   ├── ForbiddenOperationException.java
│   ├── GlobalExceptionHandler.java
│   ├── InvalidPasswordException.java
│   ├── InvalidTokenException.java
│   └── UserNotFoundException.java
├── mapper/
│   └── UserMapper.java
├── repository/
│   ├── RefreshTokenRepository.java
│   └── UserRepository.java
├── security/
│   ├── CustomUserDetailsService.java
│   ├── JwtAuthenticationFilter.java
│   ├── RestAccessDeniedHandler.java
│   ├── RestAuthenticationEntryPoint.java
│   ├── SecurityConfig.java
│   └── UserPrincipal.java
└── service/
    ├── AuthService.java
    ├── JwtService.java
    ├── RefreshTokenService.java
    └── UserService.java
```

---

## 3. Authorization & Security Rules

- **Stateless Sessions:** `SessionCreationPolicy.STATELESS`, CSRF disabled for token-based REST APIs.
- **Public Endpoints:**
  - `POST /api/auth/register`
  - `POST /api/auth/login`
  - `POST /api/auth/refresh`
  - `GET /actuator/health`, `GET /actuator/info`
  - `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html`
- **Authenticated Endpoints (`CUSTOMER`, `ORGANIZER`, `ADMIN`):**
  - `POST /api/auth/logout`, `GET /api/auth/me`
  - `GET /api/users/me`, `PUT /api/users/me`, `PATCH /api/users/me/password`, `PATCH /api/users/me/deactivate`
  - `GET /api/users/{id}` (enforces `requester.id == id || requester.role == ADMIN`)
- **ADMIN-Only Endpoints (`hasRole('ADMIN')`):**
  - `GET /api/users`
  - `PATCH /api/users/{id}/status`
  - `PATCH /api/users/{id}/role`

---

## 4. Initial Administrator Provisioning

`AdminInitializationConfig` runs on startup:
1. Reads `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_FIRST_NAME`, and `ADMIN_LAST_NAME`.
2. Skips safely if `ADMIN_EMAIL` or `ADMIN_PASSWORD` is blank.
3. Skips if any `ADMIN` user already exists or the email is already registered (never overwrites existing users).
4. Creates the first `ADMIN` user with BCrypt-hashed password, `ACTIVE` status, and `emailVerified = true`.

For production deployments, supply strong credentials via secret management and rotate or disable bootstrap variables once provisioned.

---

## 5. Environment Variables & Local Startup

Required environment variables (configured in `.env`, templated in `.env.example`):

| Variable | Description | Default |
|---|---|---|
| `USER_SERVICE_PORT` | HTTP port for `user-service` | `8081` |
| `DB_HOST` / `DB_PORT` / `USER_DB_NAME` | PostgreSQL connection target | `localhost` / `5432` / `eventhub_users` |
| `DB_USERNAME` / `DB_PASSWORD` | PostgreSQL credentials | *(required)* |
| `JWT_SECRET` | HS256 signing secret (>= 32 bytes) | *(required)* |
| `JWT_ACCESS_EXPIRATION_MS` | Access token lifetime in ms | `900000` (15 min) |
| `JWT_REFRESH_EXPIRATION_MS` | Refresh token lifetime in ms | `604800000` (7 days) |
| `ADMIN_EMAIL` | Initial admin email | `""` (skipped if blank) |
| `ADMIN_PASSWORD` | Initial admin password | `""` (skipped if blank) |
| `ADMIN_FIRST_NAME` / `ADMIN_LAST_NAME` | Initial admin name | `System` / `Administrator` |

Start PostgreSQL (`docker compose up -d`), load `.env`, and run from `services/user-service`:

```bash
./mvnw spring-boot:run
```
