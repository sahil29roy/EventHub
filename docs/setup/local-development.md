# Local Development Guide

## 1. Initial Setup

1. **Verify prerequisites:**
   - Java 21+ (`java -version`)
   - Docker & Docker Compose (`docker --version`, `docker compose version`)
   - Git (`git --version`)

2. **Create your local environment file:**

   ```bash
   cp .env.example .env
   ```

   On Windows PowerShell:

   ```powershell
   Copy-Item .env.example .env
   ```

   Edit `.env` to set `POSTGRES_PASSWORD` and `DB_PASSWORD` to matching local values.

   > **Note:** If another PostgreSQL service is already running locally on port `5432`, change both `POSTGRES_PORT` and `DB_PORT` in `.env` (for example, to `5433`).

---

## 2. Docker Compose Commands

Run all Docker Compose commands from the repository root (`eventhub/`):

- **Validate configuration:**
  ```bash
  docker compose config
  ```
- **Start PostgreSQL in the background:**
  ```bash
  docker compose up -d
  ```
- **Check container status and health:**
  ```bash
  docker compose ps
  ```
- **View PostgreSQL logs:**
  ```bash
  docker compose logs -f postgres
  ```
- **Verify all five databases exist:**
  ```bash
  docker exec -it eventhub-postgres psql -U eventhub -d postgres -c "\l"
  ```
- **Stop PostgreSQL (preserving data volume):**
  ```bash
  docker compose down
  ```
- **Stop PostgreSQL and delete data volume (fresh reset):**
  ```bash
  docker compose down -v
  ```

---

## 3. Maven Wrapper Commands

Each microservice contains its own `mvnw` (Unix/WSL/macOS) and `mvnw.cmd` (Windows) wrapper scripts. Always execute them from inside the specific service directory (e.g., `services/user-service`).

- **Compile:**
  ```bash
  ./mvnw clean compile        # Linux / macOS / WSL
  .\mvnw.cmd clean compile    # Windows PowerShell
  ```
- **Package JAR (skipping tests if PostgreSQL is not running):**
  ```bash
  ./mvnw clean package -DskipTests
  ```
- **Run tests (requires `.env` exported and PostgreSQL running):**
  ```bash
  ./mvnw test
  ```
- **Run service:**
  ```bash
  ./mvnw spring-boot:run      # Linux / macOS / WSL
  .\mvnw.cmd spring-boot:run  # Windows PowerShell
  ```

---

## 4. Starting and Stopping Services

### Loading `.env` and Starting a Service

Spring Boot does not automatically parse `.env` files. Load `.env` into your shell environment before starting a service:

**Windows PowerShell:**
```powershell
Get-Content .env | Where-Object { $_ -and $_ -notmatch '^\s*#' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), 'Process')
}

cd services\user-service
.\mvnw.cmd spring-boot:run
```

**Linux / macOS / WSL Bash:**
```bash
set -a && source .env && set +a
cd services/user-service
./mvnw spring-boot:run
```

**IntelliJ IDEA:**
- Open each service's `pom.xml` (or import the modules into IntelliJ IDEA).
- Ensure Project SDK is Java 21+.
- In each Spring Boot Run Configuration, either set `DB_USERNAME`, `DB_PASSWORD` (and `DB_PORT` if non-default) under **Environment variables**, or point an EnvFile plugin configuration to the root `.env` file.

### Stopping Services

Press `Ctrl+C` in the terminal running `spring-boot:run` (or stop the Run Configuration in IntelliJ IDEA), and run `docker compose down` from the repository root when finished.

### Health Verification URLs

- User Service: `http://localhost:8081/actuator/health`
- Event Service: `http://localhost:8082/actuator/health`
- Booking Service: `http://localhost:8083/actuator/health`
- Payment Service: `http://localhost:8084/actuator/health`
- Notification Service: `http://localhost:8085/actuator/health`

---

## 5. Troubleshooting Common Startup Issues

1. **Missing `DB_USERNAME` or `DB_PASSWORD` placeholder error on startup**
   - **Cause:** `.env` variables were not exported into the terminal or IDE Run Configuration.
   - **Fix:** Load `.env` into the active shell or configure the environment variables in IntelliJ IDEA.

2. **Port `5432` already in use / authentication failed against wrong PostgreSQL instance**
   - **Cause:** A host-installed PostgreSQL service is already listening on port `5432`.
   - **Fix:** Set `POSTGRES_PORT=5433` and `DB_PORT=5433` in `.env`, then recreate the container with `docker compose up -d`.

3. **Database `"eventhub_*"` does not exist**
   - **Cause:** `init-databases.sql` only runs automatically when the `eventhub_postgres_data` volume is initialized for the first time.
   - **Fix:** Either reset the volume (`docker compose down -v && docker compose up -d`) or run the idempotent script manually:
     ```bash
     docker exec -i eventhub-postgres psql -U eventhub -d postgres < infrastructure/docker/init-databases.sql
     ```

4. **Port `8081`–`8085` already in use**
   - **Cause:** Another process or a previous instance of the microservice is already bound to that port.
   - **Fix:** Stop the conflicting process or override `SERVER_PORT` in the environment.
