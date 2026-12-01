# Restaurante Avenida Rivera

[![CI](https://github.com/jmvr24/proyecto_final_web/actions/workflows/ci.yml/badge.svg)](https://github.com/jmvr24/proyecto_final_web/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot 4.1.3](https://img.shields.io/badge/Spring%20Boot-4.1.3-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)
![Flyway 12](https://img.shields.io/badge/Flyway-12.4-CC0200?logo=flyway&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)

Full-stack restaurant e-commerce and operations platform built with **Spring Boot 4**, **Spring Security 7**, **Thymeleaf**, **PostgreSQL 18**, **Flyway**, **JasperReports 7**, and **Testcontainers 2**. Customers browse a categorized menu, manage a shopping cart, and complete transactional sandbox checkouts; administrators manage catalog items, inventory stock, orders, users, OpenAPI documentation, and PDF user reports.

> **Resumen en español:** Plataforma web full-stack para el **Restaurante Avenida Rivera** (tienda pública con menú por categorías, carrito y checkout transaccional + panel administrativo para productos, inventario, pedidos, usuarios y reportes PDF con JasperReports). Incluye migraciones versionadas con Flyway, pruebas de integración autónomas con Testcontainers, despliegue en 1 comando con Docker Compose e integración continua en GitHub Actions.

---

## Quick Start (Docker Compose)

Run the complete stack (PostgreSQL 18 + Spring Boot app + 6 demo dishes across all menu categories) in 3 steps:

```bash
# 1. Create your local .env from the template and set DB_PASSWORD (plus optional APP_ADMIN_* credentials)
cp .env.example .env

# 2. Build and start the stack (activates the "demo" profile by default)
docker compose up --build
```

3. Open **`http://localhost:8080`** in your browser.
   - **Storefront menu:** `http://localhost:8080/producto`
   - **Admin panel:** `http://localhost:8080/login` (using the `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` values configured in `.env`)
   - **Swagger UI (`ADMIN` only):** `http://localhost:8080/swagger-ui/index.html`

> [!NOTE]
> `docker-compose.yml` does not publish PostgreSQL port `5432` to the host so it never conflicts with an existing local PostgreSQL instance. Uploaded product images persist in the named `uploads` volume.

---

## Screenshots

| Storefront Landing | Categorized Menu (6 Categories) |
|---|---|
| ![Storefront Landing](docs/images/home.png) | ![Categorized Menu](docs/images/menu.png) |

| Transactional Checkout | Admin Product & Inventory Panel |
|---|---|
| ![Transactional Checkout](docs/images/checkout.png) | ![Admin Product Panel](docs/images/admin-products.png) |

---

## Architecture

```mermaid
flowchart LR
    Client["Browser (Thymeleaf + Bootstrap 5.3)"] --> Security["Spring Security 7<br/>(RBAC · CSRF · BCrypt)"]
    RestClient["Admin REST / Swagger UI"] --> Security
    Security --> Controllers["MVC & REST Controllers<br/>(+ @RestControllerAdvice)"]
    Controllers --> Services["Domain Services<br/>(Checkout · Product · Order · User · Image · PDF)"]
    Services --> Repos["Spring Data JPA / Hibernate 7<br/>(LAZY + @EntityGraph · ddl-auto=validate)"]
    Services --> Uploads["Local Filesystem / Docker Volume<br/>(/uploads/**)"]
    Services --> Jasper["JasperReports 7<br/>(Classpath JRXML -> PDF)"]
    Repos --> DB["PostgreSQL 18"]
    Flyway["Flyway 12<br/>(V1 + V2 + demo R__)"] -.-> DB
```

---

## Tech Stack

| Layer | Technology |
|---|---|
| **Language & Runtime** | Java 21 (Eclipse Temurin) |
| **Framework** | Spring Boot `4.1.3` (Spring Framework 7, Jakarta EE 11) |
| **Security** | Spring Security 7 (`RBAC`, `CSRF`, `BCrypt`, method security) |
| **Persistence & Migrations** | Spring Data JPA, Hibernate 7 (`ddl-auto=validate`), PostgreSQL 18, Flyway `12.4.0` |
| **Frontend** | Thymeleaf, Bootstrap `5.3.8` + Bootstrap Icons `1.13.1` (SRI pinned), WCAG 2.1 AA custom design tokens |
| **Reporting & API Docs** | JasperReports `7.0.8` (headless PDF export), SpringDoc OpenAPI `3.1.1` |
| **Testing** | JUnit 5, MockMvc (`@WebMvcTest`), Mockito, Testcontainers `2.0.5` (`postgres:18-alpine`) |
| **Delivery & CI** | Multi-stage layered `Dockerfile` (`jarmode=tools`), Docker Compose, GitHub Actions |

---

## Configuration & Profiles

### Environment Variables

All runtime secrets and environment-specific settings are externalized (see [`.env.example`](.env.example)):

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/db_restauranteavenida` | PostgreSQL JDBC URL (overridden to `db:5432` in Compose) |
| `DB_USERNAME` | `postgres` | PostgreSQL username |
| `DB_PASSWORD` | *(empty)* | PostgreSQL password (**required** in `.env` for Docker Compose and local runs) |
| `SERVER_PORT` | `8080` | HTTP port exposed by Tomcat / Docker Compose |
| `APP_UPLOAD_DIR` | `uploads/images` | Directory for uploaded dish images (`/app/uploads/images` in Docker) |
| `SPRING_PROFILES_ACTIVE` | *(none; `demo` in Compose)* | Set `demo` to seed 6 showcase dishes (`R__demo_catalog.sql`), or `dev` for verbose SQL/security logs |
| `APP_ADMIN_EMAIL` | *(empty)* | Opt-in email for `AdminBootstrapInitializer` (creates an initial `ADMIN` only if absent) |
| `APP_ADMIN_PASSWORD` | *(empty)* | Opt-in password for the bootstrapped `ADMIN` user (BCrypt-encoded on startup) |
| `APP_ADMIN_FULLNAME` | `Administrador` | Display name for the bootstrapped `ADMIN` user |
| `FLYWAY_BASELINE_ON_MIGRATE` | `false` | Set to `true` **once** only when migrating an existing pre-Flyway local database |

### Running Locally Without Docker

```bash
# Configure DB_PASSWORD (and optional APP_ADMIN_* / SPRING_PROFILES_ACTIVE=demo) in your shell
./mvnw spring-boot:run
```

> [!TIP]
> **Upgrading a pre-Flyway local database:** Start the application **once** with `FLYWAY_BASELINE_ON_MIGRATE=true`. Flyway will baseline `V1` on the existing tables, apply `V2__harden_schema.sql` (`users.role NOT NULL`, `uk_orders_transaction_id`, and foreign-key indexes), and preserve existing rows. Unset the flag afterwards.

---

## Testing & API Documentation

Tests are split between **Surefire** (fast unit and web-slice suites with zero database or Docker dependency) and **Failsafe** (`*IT` integration tests running on ephemeral PostgreSQL 18 containers via Testcontainers 2):

```bash
# Fast unit & @WebMvcTest suites (96 tests — no Docker or PostgreSQL required)
./mvnw -B test

# Full verification: unit + Testcontainers integration, Flyway V1/V2, demo seed & PDF export (105 tests)
./mvnw -B verify
```

- **OpenAPI JSON:** `/v3/api-docs` (`ROLE_ADMIN` required)
- **Swagger UI:** `/swagger-ui/index.html` (`ROLE_ADMIN` required)

---

## Security & Engineering Highlights

- **Access Control & CSRF:** Strict URL and method-level RBAC separating public storefront routes, authenticated customer routes (`/pago`, `/confirmacion`, `/user`), and `ADMIN` routes (`/admin*`, `/api/admin_user/**`, `/api/products/**`, `/swagger-ui/**`), with CSRF enabled across all state-changing forms and REST actions.
- **IDOR Prevention & Transactional Checkout:** Order confirmation (`/confirmacion/{id}`) verifies authenticated ownership (`403` on mismatch). `CheckoutService` runs inside `@Transactional`, recalculates prices exclusively from database records using `BigDecimal`, and decrements stock atomically in SQL (`quantity >= :qty`) to prevent overselling.
- **Hardened File Uploads:** `LocalImageService` validates real image magic bytes (`JPEG`/`PNG`/`WebP`), enforces bounded size limits, sanitizes paths against traversal, and serves files via `/uploads/**`.
- **Container Hardening:** Multi-stage `Dockerfile` extracts Spring Boot 4.1 `jarmode=tools` layers, installs `fontconfig`/`libfreetype6`/`fonts-dejavu-core` for headless JasperReports PDF rendering, and runs as a dedicated non-root `app` user.
