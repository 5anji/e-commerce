# E-commerce

This is a demo app, written in Java Spring Boot.

Development in progress.

## Stack

- Java 17+
- Spring Boot (Web, Data JPA, Security, Validation)
- PostgreSQL
- Redis (optional product search cache)

## Requirements

- JDK 17 or newer
- Docker (for the local PostgreSQL instance) or an existing PostgreSQL 14+ server

## Database

PostgreSQL is used for persistence. The default configuration points at a local
database with these settings:

| Setting  | Default                                          |
| -------- | ------------------------------------------------ |
| URL      | `jdbc:postgresql://localhost:5433/ecommerce`     |
| Username | `postgres`                                       |
| Password | `postgres`                                       |

Start a matching PostgreSQL instance with Docker Compose:

```bash
docker compose up -d postgres
```

To use a different database, override the connection settings with environment
variables:

```bash
DB_URL=jdbc:postgresql://localhost:5433/ecommerce
DB_USERNAME=postgres
DB_PASSWORD=postgres
```

The schema is created and updated by Hibernate (`spring.jpa.hibernate.ddl-auto=update`).
To start from a clean database, remove the container volume:

```bash
docker compose down -v
```

## Running

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

The API is available at `http://localhost:8080`. The OpenAPI description is in
[`openapi.yaml`](openapi.yaml).

Redis is expected at `localhost:6379` for the product search cache. The app keeps
working without it; cache reads and writes are skipped and a warning is logged.

## Tests

```bash
./mvnw test
```

The Spring context test starts a disposable PostgreSQL container with Testcontainers,
so Docker must be running. If Docker is not available, that test is skipped and the
unit tests still run.
