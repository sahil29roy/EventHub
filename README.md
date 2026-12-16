# EventHub

EventHub is a microservices-based event management and ticket booking platform built with **Java 21** and **Spring Boot**.

This repository contains the monorepo foundation for five Spring Boot microservices, Docker-based PostgreSQL database-per-service infrastructure, and the complete **User Service** (`user-service`) implementation providing identity, JWT authentication, refresh token rotation, RBAC authorization, and user profile management. Other microservices (`event-service`, `booking-service`, `payment-service`, `notification-service`), API Gateway routing, and Service Discovery remain at their foundational setup stage.

---

## Technology Stack

| Component | Technology / Version |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 4.2.0 (`spring-boot-starter-parent`) |
| Starters | Spring Web MVC, Spring Security, Spring Boot Actuator, Spring Data JPA, Validation, Flyway |
| Security & Docs | JJWT (`0.13.0`), BCrypt, Springdoc OpenAPI / Swagger UI (`3.3.0`) |
| Build Tool | Maven Wrapper (`mvnw` / `mvnw.cmd`) |
| Database | PostgreSQL (`postgres:17-alpine`) |
| Database Driver | PostgreSQL JDBC Driver (`org.postgresql:postgresql`) |
| Containerization | Docker & Docker Compose |
| IDE Compatibility | IntelliJ IDEA |
| Version Control | Git |

---

## Monorepo Architecture

EventHub follows a monorepo layout where each microservice is an isolated Maven project with its own `pom.xml`, Maven Wrapper, configuration (`application.yml`), and dedicated PostgreSQL database:

- **No shared business modules** or shared domain models.
- **No shared database access layer** across services.
- **Reserved directories** (`api-gateway/`, `service-discovery/`, `scripts/`, `.github/workflows/`) exist for future phases and currently contain no implemented functionality.

---

## Microservices Overview

| Service | Artifact ID | Base Package | Default Port | Assigned Database |
|---|---|---|---|---|
| User Service | `user-service` | `com.eventhub.user` | `8081` | `eventhub_users` |
| Event Service | `event-service` | `com.eventhub.event` | `8082` | `eventhub_events` |
| Booking Service | `booking-service` | `com.eventhub.booking` | `8083` | `eventhub_bookings` |
| Payment Service | `payment-service` | `com.eventhub.payment` | `8084` | `eventhub_payments` |
| Notification Service | `notification-service` | `com.eventhub.notification` | `8085` | `eventhub_notifications` |

---

## Directory Structure

```text
eventhub/
├── services/
│   ├── user-service/
│   ├── event-service/
│   ├── booking-service/
│   ├── payment-service/
│   └── notification-service/
├── api-gateway/                  # Reserved for future API Gateway implementation
├── service-discovery/            # Reserved for future Service Discovery implementation
├── infrastructure/
│   └── docker/
│       └── init-databases.sql    # Idempotent PostgreSQL database initialization script
├── docs/
│   ├── architecture/
│   │   └── system-architecture.md
│   ├── database/
│   │   └── database-architecture.md
│   └── setup/
│       └── local-development.md
├── scripts/                      # Reserved for future utility scripts
├── .github/
│   └── workflows/                # Reserved for future CI/CD workflows
├── docker-compose.yml
├── .env.example
├── .gitignore
├── README.md
└── LICENSE
```

---

## Prerequisites

- **JDK 21+** (configured to compile targeting Java 21)
- **Docker** and **Docker Compose** (for PostgreSQL)
- **Git**
- No global Maven installation is required (each service provides `mvnw` and `mvnw.cmd`).
- No local PostgreSQL installation is required.

---

## Environment Variable Setup

Copy the template file to create your local `.env` file (ignored by Git):

```bash
cp .env.example .env
```

On Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

Review `.env` and update `POSTGRES_PASSWORD` and `DB_PASSWORD` to a local development password. If port `5432` is already occupied on your machine, update both `POSTGRES_PORT` and `DB_PORT` (for example, to `5433`).

Key environment variables:

| Variable | Purpose | Default / Example |
|---|---|---|
| `POSTGRES_USER` | PostgreSQL container superuser | `eventhub` |
| `POSTGRES_PASSWORD` | PostgreSQL container password | *(required)* |
| `POSTGRES_DB` | Default bootstrap database | `postgres` |
| `POSTGRES_PORT` | Host port mapped to container `5432` | `5432` |
| `DB_HOST` | Database host used by Spring Boot | `localhost` |
| `DB_PORT` | Database port used by Spring Boot | `5432` |
| `DB_USERNAME` | JDBC username used by Spring Boot | `eventhub` |
| `DB_PASSWORD` | JDBC password used by Spring Boot | *(required)* |
| `JWT_SECRET` | HS256 signing secret for `user-service` (>= 32 bytes) | *(required)* |
| `JWT_ACCESS_EXPIRATION_MS` | Access token lifetime in ms | `900000` |
| `JWT_REFRESH_EXPIRATION_MS` | Refresh token lifetime in ms | `604800000` |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | Initial administrator bootstrap credentials | *(optional)* |

---

## Local Setup & PostgreSQL Startup

1. **Start PostgreSQL via Docker Compose:**

   ```bash
   docker compose up -d
   ```

2. **Verify the container is healthy and all five databases exist:**

   ```bash
   docker compose ps
   docker exec -it eventhub-postgres psql -U eventhub -d postgres -c "\l"
   ```

---

## Running Each Spring Boot Application

Load the `.env` variables into your shell session (or configure them in your IntelliJ Run Configuration), then start any service independently using its Maven Wrapper.

### Windows PowerShell

```powershell
# Load .env into current PowerShell session
Get-Content .env | Where-Object { $_ -and $_ -notmatch '^\s*#' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), 'Process')
}

# Start a service (example: user-service)
cd services\user-service
.\mvnw.cmd spring-boot:run
```

### Linux / macOS / WSL Bash

```bash
set -a && source .env && set +a

cd services/user-service
./mvnw spring-boot:run
```

Run the remaining services in separate terminals using the same pattern from:

- `services/user-service`
- `services/event-service`
- `services/booking-service`
- `services/payment-service`
- `services/notification-service`

---

## Health Endpoint URLs

Once running, verify each service through its Spring Boot Actuator health endpoint:

| Service | Health Endpoint |
|---|---|
| User Service | http://localhost:8081/actuator/health |
| Event Service | http://localhost:8082/actuator/health |
| Booking Service | http://localhost:8083/actuator/health |
| Payment Service | http://localhost:8084/actuator/health |
| Notification Service | http://localhost:8085/actuator/health |

---

## Further Documentation

- [System Architecture](docs/architecture/system-architecture.md)
- [Database Architecture](docs/database/database-architecture.md)
- [Local Development Guide](docs/setup/local-development.md)
- [User Service Architecture](docs/user-service/user-service-architecture.md)
- [User Service Authentication Flow](docs/user-service/authentication-flow.md)
- [User Service API Documentation](docs/user-service/api-documentation.md)
- [User Service Database Schema](docs/user-service/database-schema.md)
