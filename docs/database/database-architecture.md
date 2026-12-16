# Database Architecture

## 1. PostgreSQL Setup

EventHub runs PostgreSQL using the official `postgres:17-alpine` Docker image defined in the root [docker-compose.yml](../../docker-compose.yml).

- **Container Name:** `eventhub-postgres`
- **Restart Policy:** `unless-stopped`
- **Persistent Volume:** `eventhub_postgres_data` mounted to `/var/lib/postgresql/data`
- **Health Check:** `pg_isready -U ${POSTGRES_USER} -d ${POSTGRES_DB:-postgres}` running every `10s` (5 retries, `5s` timeout, `10s` start period)
- **Initialization Script:** [init-databases.sql](../../infrastructure/docker/init-databases.sql) mounted read-only to `/docker-entrypoint-initdb.d/init-databases.sql`

Data persists across container stops, restarts, and recreations as long as the `eventhub_postgres_data` volume is retained.

---

## 2. Database-per-Service Approach

A single local PostgreSQL instance hosts five logically isolated databases—one per microservice:

| Microservice | Database Name |
|---|---|
| `user-service` | `eventhub_users` |
| `event-service` | `eventhub_events` |
| `booking-service` | `eventhub_bookings` |
| `payment-service` | `eventhub_payments` |
| `notification-service` | `eventhub_notifications` |

[init-databases.sql](../../infrastructure/docker/init-databases.sql) uses `psql`'s `\gexec` with `WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = '...')`, making it safe on fresh volumes and idempotent if re-executed manually against an existing instance.

No domain tables or JPA entities are defined in this foundational phase.

---

## 3. Database Naming Conventions

- Logical databases use lowercase `snake_case` prefixed with `eventhub_` and pluralized domain nouns (`eventhub_users`, `eventhub_events`, `eventhub_bookings`, `eventhub_payments`, `eventhub_notifications`).
- Future tables and columns within each database should consistently follow lowercase `snake_case`.

---

## 4. Connection Configuration

Each service configures its datasource in `src/main/resources/application.yml` using environment variable placeholders with no hardcoded credentials:

```yaml
spring:
  datasource:
    url: ${USER_DB_URL:${DB_URL:jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${USER_DB_NAME:eventhub_users}}}
    username: ${USER_DB_USERNAME:${DB_USERNAME}}
    password: ${USER_DB_PASSWORD:${DB_PASSWORD}}
    driver-class-name: org.postgresql.Driver

  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
```

- `ddl-auto: validate` prevents Hibernate from auto-creating or mutating schemas.
- `open-in-view: false` prevents database connections from being held open during web view rendering.
- Each service supports either shared connection variables (`DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD`, `<SERVICE>_DB_NAME`) or an explicit override (`<SERVICE>_DB_URL` or `DB_URL`).

---

## 5. Environment Variables

All database credentials and connection parameters are defined in `.env` (copied from `.env.example` and excluded from Git):

| Variable | Used By | Description |
|---|---|---|
| `POSTGRES_USER` | Docker Compose | PostgreSQL superuser username |
| `POSTGRES_PASSWORD` | Docker Compose | PostgreSQL superuser password |
| `POSTGRES_DB` | Docker Compose | Default maintenance database (`postgres`) |
| `POSTGRES_PORT` | Docker Compose | Host port mapped to container port `5432` |
| `DB_HOST` | All services | Database hostname (`localhost`) |
| `DB_PORT` | All services | Database port (matches `POSTGRES_PORT`) |
| `DB_USERNAME` | All services | Default JDBC username |
| `DB_PASSWORD` | All services | Default JDBC password |
| `USER_DB_NAME` | `user-service` | Target database (`eventhub_users`) |
| `EVENT_DB_NAME` | `event-service` | Target database (`eventhub_events`) |
| `BOOKING_DB_NAME` | `booking-service` | Target database (`eventhub_bookings`) |
| `PAYMENT_DB_NAME` | `payment-service` | Target database (`eventhub_payments`) |
| `NOTIFICATION_DB_NAME` | `notification-service` | Target database (`eventhub_notifications`) |
