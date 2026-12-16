# User Service API Documentation

Interactive OpenAPI / Swagger UI is served when `user-service` is running:

- **Swagger UI:** `http://localhost:8081/swagger-ui.html`
- **OpenAPI JSON:** `http://localhost:8081/v3/api-docs`

All protected endpoints use HTTP Bearer JWT authentication (`Authorization: Bearer <accessToken>`).

---

## Authentication Endpoints (`/api/auth`)

| Method | Path | Access | Request Body | Success Response |
|---|---|---|---|---|
| `POST` | `/api/auth/register` | Public | `RegisterRequest` | `201 Created` (`AuthResponse`) |
| `POST` | `/api/auth/login` | Public | `LoginRequest` | `200 OK` (`AuthResponse`) |
| `POST` | `/api/auth/refresh` | Public (with refresh token) | `RefreshTokenRequest` | `200 OK` (`AuthResponse`) |
| `POST` | `/api/auth/logout` | Authenticated | Optional `RefreshTokenRequest` | `200 OK` (`MessageResponse`) |
| `GET` | `/api/auth/me` | Authenticated | — | `200 OK` (`UserResponse`) |

---

## User Management Endpoints (`/api/users`)

| Method | Path | Access | Request Body / Params | Success Response |
|---|---|---|---|---|
| `GET` | `/api/users/me` | Authenticated | — | `200 OK` (`UserResponse`) |
| `PUT` | `/api/users/me` | Authenticated | `UpdateProfileRequest` | `200 OK` (`UserResponse`) |
| `PATCH` | `/api/users/me/password` | Authenticated | `ChangePasswordRequest` | `200 OK` (`MessageResponse`) |
| `PATCH` | `/api/users/me/deactivate` | Authenticated | — | `200 OK` (`MessageResponse`) |
| `GET` | `/api/users/{id}` | Authenticated (Owner or `ADMIN`) | Path `id` (`UUID`) | `200 OK` (`UserResponse`) |
| `GET` | `/api/users` | `ADMIN` | Query `role`, `status`, `page`, `size`, `sort` | `200 OK` (`PagedUserResponse`) |
| `PATCH` | `/api/users/{id}/status` | `ADMIN` | `UpdateUserStatusRequest` | `200 OK` (`UserResponse`) |
| `PATCH` | `/api/users/{id}/role` | `ADMIN` | `UpdateUserRoleRequest` | `200 OK` (`UserResponse`) |

---

## Standardized Error Responses

All validation, authentication, authorization, and domain errors return `ErrorResponse`:

```json
{
  "timestamp": "2026-12-16T08:30:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/auth/register",
  "fieldErrors": {
    "email": "Email must be a valid email address"
  }
}
```

Status codes:
- `400 Bad Request` — Bean Validation errors, password mismatch, invalid parameters
- `401 Unauthorized` — Missing/invalid/expired JWT, invalid credentials, invalid/expired/revoked refresh token
- `403 Forbidden` — Insufficient role, non-owner profile access, ADMIN self-registration, inactive/suspended account, self-demotion
- `404 Not Found` — Requested user ID does not exist
- `409 Conflict` — Duplicate email registration
- `500 Internal Server Error` — Safe generic error without stack traces or SQL details
