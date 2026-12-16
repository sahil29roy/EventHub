# Authentication & Token Lifecycle Flow

## 1. User Registration Flow (`POST /api/auth/register`)

1. Client submits `firstName`, `lastName`, `email`, `password`, `confirmPassword`, optional `phone`, and optional `role`.
2. Jakarta Bean Validation validates field presence, email format, password complexity, and phone format.
3. `AuthService` rejects `role == ADMIN` with `403 Forbidden` and defaults `null` to `Role.CUSTOMER`.
4. `AuthService` verifies `password.equals(confirmPassword)` and checks case-insensitive email uniqueness (`409 Conflict` if duplicate).
5. Password is hashed using `BCryptPasswordEncoder` and persisted with `status = ACTIVE` and `emailVerified = false`.
6. A signed JWT access token and a cryptographically random opaque refresh token are issued.

---

## 2. Login Flow (`POST /api/auth/login`)

1. Client submits `email` and `password`.
2. `AuthenticationManager` delegates to `DaoAuthenticationProvider` + `CustomUserDetailsService` + `BCryptPasswordEncoder`.
3. Non-active accounts (`INACTIVE` or `SUSPENDED`) are rejected (`403 Forbidden`); invalid credentials return `401 Unauthorized` without revealing whether the email exists.
4. On success, `AuthService` issues a new JWT access token and persists a new hashed refresh token.

---

## 3. JWT Access Token Authentication

- **Format:** Signed JWS (`HS256`) using `JWT_SECRET`.
- **Claims:** `sub` (user UUID), `email`, `role`, `iat`, `exp`.
- **Storage:** Stateless—access tokens are **not** stored in PostgreSQL.
- **Filter Processing (`JwtAuthenticationFilter`):**
  1. Extracts `Authorization: Bearer <token>`.
  2. Verifies signature and expiration via `JwtService`.
  3. Loads `UserPrincipal` from `CustomUserDetailsService` and ensures the account is still `ACTIVE`.
  4. Populates `SecurityContextHolder` or attaches an error message for `RestAuthenticationEntryPoint` (`401 Unauthorized`).

---

## 4. Refresh Token Rotation & Reuse Detection (`POST /api/auth/refresh`)

1. Client sends an opaque 64-byte Base64URL refresh token.
2. `RefreshTokenService` computes its SHA-256 hex digest and queries `refresh_tokens.token_hash`.
3. **Reuse detection:** If the matching record already has `revoked_at != null`, `RefreshTokenService` revokes **all active refresh tokens** for that user (`noRollbackFor = InvalidTokenException.class`) and returns `401 Unauthorized`.
4. If the token is expired (`now > expires_at`) or the user is no longer `ACTIVE`, the token is revoked and `401 Unauthorized` is returned.
5. Otherwise, the presented token is marked `revoked_at = now`, a brand-new refresh token is generated and saved, and a fresh JWT access token + new refresh token are returned.

---

## 5. Logout & Token Revocation (`POST /api/auth/logout`)

- Requires a valid Bearer access token.
- If a `refreshToken` is supplied in the body, `RefreshTokenService` verifies it belongs to the authenticated user (`403 Forbidden` otherwise) and revokes it.
- If no body is supplied, all active refresh tokens for the authenticated user are revoked.
- Changing password (`PATCH /api/users/me/password`), self-deactivation (`PATCH /api/users/me/deactivate`), and admin suspension/deactivation (`PATCH /api/users/{id}/status`) also revoke all active refresh tokens for the user.
