# User Service Database Schema

`user-service` owns the `eventhub_users` PostgreSQL database exclusively. Schema migrations are managed by **Flyway** (`classpath:db/migration`) while Hibernate runs with `spring.jpa.hibernate.ddl-auto: validate`.

Migration file: [V1__create_users_and_refresh_tokens_tables.sql](../../services/user-service/src/main/resources/db/migration/V1__create_users_and_refresh_tokens_tables.sql)

---

## 1. `users` Table

| Column | PostgreSQL Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY` | Unique user identifier |
| `first_name` | `VARCHAR(100)` | `NOT NULL` | User first name |
| `last_name` | `VARCHAR(100)` | `NOT NULL` | User last name |
| `email` | `VARCHAR(255)` | `NOT NULL`, `UNIQUE (uk_users_email)` | Normalized lowercase email |
| `password` | `VARCHAR(255)` | `NOT NULL` | BCrypt hashed password |
| `phone` | `VARCHAR(20)` | Nullable | Optional phone number |
| `role` | `VARCHAR(20)` | `NOT NULL`, `CHECK (role IN ('CUSTOMER', 'ORGANIZER', 'ADMIN'))` | Authorization role |
| `status` | `VARCHAR(20)` | `NOT NULL`, `CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED'))` | Account lifecycle status |
| `email_verified` | `BOOLEAN` | `NOT NULL DEFAULT FALSE` | Email verification flag |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Creation timestamp |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Last update timestamp |

Indexes:
- `uk_users_email` (unique index on `email`)
- `idx_users_role` (`role`)
- `idx_users_status` (`status`)

---

## 2. `refresh_tokens` Table

| Column | PostgreSQL Type | Constraints | Description |
|---|---|---|---|
| `id` | `UUID` | `PRIMARY KEY` | Refresh token record ID |
| `user_id` | `UUID` | `NOT NULL`, `FOREIGN KEY -> users(id) ON DELETE CASCADE` | Owning user ID |
| `token_hash` | `VARCHAR(64)` | `NOT NULL`, `UNIQUE (uk_refresh_tokens_token_hash)` | SHA-256 hex digest of token |
| `expires_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Token expiration time |
| `revoked_at` | `TIMESTAMP WITH TIME ZONE` | Nullable | Revocation timestamp (`NULL` if active) |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Issuance timestamp |

Indexes:
- `uk_refresh_tokens_token_hash` (unique index on `token_hash`)
- `idx_refresh_tokens_user_id` (`user_id`)
- `idx_refresh_tokens_expires_at` (`expires_at`)

Plaintext JWT access tokens and plaintext refresh tokens are never stored in the database.
