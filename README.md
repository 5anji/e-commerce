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
- Docker (to run the app, PostgreSQL, and Redis containers) or existing PostgreSQL 14+ and Redis servers

## Run everything with Docker Compose

Build the Spring Boot image and start it together with PostgreSQL and Redis:

```bash
docker compose up --build
```

The API is available at `http://localhost:8080`. If that host port is taken, set
`APP_PORT` or add it to a `.env` file:

```bash
APP_PORT=8081 docker compose up --build
```

In PowerShell:

```powershell
$env:APP_PORT = '8081'
docker compose up --build
```

To run in the background:

```bash
docker compose up -d --build
```

The app waits for Postgres and Redis to become healthy before starting. It uses
the Compose service names (`postgres` and `redis`) for networking; the `DB_*` and
`REDIS_*` environment variables in `compose.yaml` can be changed if needed.

To stop everything and remove the database/cache volumes:

```bash
docker compose down -v
```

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
To start from a clean database, remove the container volumes:

```bash
docker compose down -v
```

## Cache

Redis is used as an optional cache for the product search endpoint. The default
configuration points at the container published on the host:

| Setting  | Default     |
| -------- | ----------- |
| Host     | `localhost` |
| Port     | `6379`      |
| Password | _(none)_    |

Start the Redis container with Docker Compose:

```bash
docker compose up -d redis
```

Or start both containers together:

```bash
docker compose up -d
```

The container enables keyspace notifications (needed to log cache expirations)
and stores data in the `redis-data` volume. To use a different Redis server,
override the connection settings with environment variables:

```bash
REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=
```

The app keeps working without Redis; cache reads and writes are skipped and a
warning is logged.

## Running locally

With PostgreSQL and Redis running (for example via `docker compose up -d postgres redis`),
start the app directly from Maven:

```bash
./mvnw spring-boot:run
```

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

The API is available at `http://localhost:8080`. A small page for calling every
endpoint is the home page at `http://localhost:8080/`. The OpenAPI description
is in [`openapi.yaml`](openapi.yaml).

## Tests

Unit tests:

```bash
./mvnw test
```

The HTTP API tests (`src/test/java/com/ecommerce/server/api`) boot the application
on a random port with the `test` profile and drive it over real HTTP, asserting
status codes and response bodies. They cover:

- registration and login (success, validation errors, duplicates, bad credentials)
- protected endpoints and JWT handling (missing, malformed, stale tokens)
- brand and category CRUD, including duplicate and "still linked" conflicts
- product CRUD, including category/brand linking and validation errors
- `POST /api/products/search` filters (category, brand, price, stock, combined), invalid ranges and caching behaviour

They run against a dedicated `ecommerce_test` database (configured in
`src/test/resources/application-test.properties`), so development data is never
touched. Create that database once if you run the tests against the Compose
PostgreSQL:

```bash
docker compose exec postgres psql -U postgres -c "CREATE DATABASE ecommerce_test"
```

Then run:

```bash
./mvnw test
```

### Run the tests in Docker Compose

The `tests` Compose service builds a Maven image and runs the whole suite against
disposable `postgres-test` and `redis-test` containers. It is only part of the
`test` profile, so `docker compose up` never starts it:

```bash
docker compose --profile test run --rm --build tests
```

The command exits with the Maven result code (0 when every test passes), which
makes it usable in CI. The two helper containers stay up between runs; stop them
when you are done:

```bash
docker compose --profile test down --remove-orphans
```

The existing context test (`ServerApplicationTests`) still uses Testcontainers.
Inside the `tests` container there is no Docker socket, so it is reported as
skipped there; locally it runs (and needs Docker).
