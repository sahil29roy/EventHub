# System Architecture

## 1. High-Level Monorepo Architecture

EventHub uses a **monorepo** structure that houses all microservices, infrastructure definitions, and documentation under a single Git repository while preserving strict service autonomy at build and runtime boundaries.

```text
+-------------------------------------------------------------------+
|                        EventHub Monorepo                          |
+-------------------------------------------------------------------+
|  services/                                                        |
|   ├── user-service          (Port 8081) ──▶ eventhub_users        |
|   ├── event-service         (Port 8082) ──▶ eventhub_events       |
|   ├── booking-service       (Port 8083) ──▶ eventhub_bookings     |
|   ├── payment-service       (Port 8084) ──▶ eventhub_payments     |
|   └── notification-service  (Port 8085) ──▶ eventhub_notifications|
+-------------------------------------------------------------------+
|  infrastructure/docker/     PostgreSQL Docker initialization       |
|  api-gateway/               Reserved for future implementation    |
|  service-discovery/         Reserved for future implementation    |
+-------------------------------------------------------------------+
```

No root parent POM aggregates the microservices. Each microservice builds, configures, and runs independently.

---

## 2. Independent Microservice Structure

Every service under `services/<service-name>/` is a standalone Spring Boot 4.2.0 Maven project targeting Java 21:

```text
services/<service-name>/
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw
├── mvnw.cmd
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/eventhub/<domain>/
    │   │   └── <Domain>ServiceApplication.java
    │   └── resources/
    │       └── application.yml
    └── test/
        └── java/com/eventhub/<domain>/
            └── <Domain>ServiceApplicationTests.java
```

Current starter dependencies per service are intentionally minimal:

- `spring-boot-starter-webmvc`: Embedded Tomcat and Spring MVC web layer.
- `spring-boot-starter-actuator`: Operational health and info endpoints (`/actuator/health`, `/actuator/info`).
- `spring-boot-starter-data-jpa`: JPA/Hibernate integration configured with `ddl-auto: validate`.
- `org.postgresql:postgresql`: Runtime JDBC driver for PostgreSQL connectivity.

---

## 3. Database Ownership

EventHub applies the **database-per-service** pattern:

| Microservice | Owned Database | Port |
|---|---|---|
| `user-service` | `eventhub_users` | `8081` |
| `event-service` | `eventhub_events` | `8082` |
| `booking-service` | `eventhub_bookings` | `8083` |
| `payment-service` | `eventhub_payments` | `8084` |
| `notification-service` | `eventhub_notifications` | `8085` |

- Each microservice holds credentials and JDBC URLs only for its own logical database.
- Services must never query or write directly to another microservice's database.
- There is no shared JPA entity library or common persistence module.

---

## 4. Infrastructure Responsibilities

In the current foundation stage:

- **Docker Compose (`docker-compose.yml`)** manages the local PostgreSQL 17 Alpine instance (`eventhub-postgres`), persistent named volume (`eventhub_postgres_data`), health checks (`pg_isready`), and database initialization (`infrastructure/docker/init-databases.sql`).
- **Spring Boot applications** are executed directly on the host via their Maven Wrappers (`./mvnw spring-boot:run` or `.\mvnw.cmd spring-boot:run`) or IntelliJ IDEA, rather than inside application containers.
- **Configuration & Secrets** are injected via environment variables defined locally in `.env` (excluded from version control via `.gitignore`), with `.env.example` serving as the committed template.

---

## 5. Future Integration Boundaries (Not Yet Implemented)

The following directories and architectural boundaries are reserved for future phases and contain **no implementation or dependencies** today:

- `api-gateway/`: Future single entry point for external clients, request routing, and cross-cutting edge concerns.
- `service-discovery/`: Future service registry for dynamic service lookup.
- Inter-service synchronous/asynchronous communication, distributed caching, security/authentication, and observability stacks will be introduced incrementally in dedicated phases without breaking service isolation.
