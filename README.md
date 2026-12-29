![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-green)
![Build](https://img.shields.io/github/actions/workflow/status/CamiloLVZ/falcon-booking-api/backend-ci-cd.yml?branch=main)
![Sonar Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=CamiloLVZ_falcon-booking-api&metric=alert_status)
![Coverage](https://sonarcloud.io/api/project_badges/measure?project=CamiloLVZ_falcon-booking-api&metric=coverage)

# Falcon Airlines - Flight Reservation System (Backend)

Backend application for the flight management system of Falcon Airlines, a fictional airline company. The system manages routes, flights, seat availability, reservations, and admin operations. It is designed as a portfolio-ready backend focused on maintainability, modularity, and real-world operational flows.

> 🌐 **Frontend Application**: You can test and interact with this API using the live Web Application deployed at [falconbooking.org](https://falconbooking.org) or explore the frontend source code repository at [github.com/CamiloLVZ/FalconFrontend](https://github.com/CamiloLVZ/FalconFrontend).

---

## Project Overview

The Flight Reservation System handles:

- Country and airport management
- Route and schedule definition
- Automatic and manual flight generation up to a configurable horizon
- Aircraft type and seat capacity management
- Seat availability and reservation logic
- Passenger information management
- Flight seat reservations
- Automated Check-in with Boarding Pass generation and email delivery
- Authentication and authorization for admin operations
- Password reset using expiring six-digit codes sent via email

This project is built as a modular monolith utilizing a **Package by Feature** organization combined with a **Layered Architecture** approach for cross-cutting concerns. This structure emphasizes high cohesion, clarity, extensibility, and realistic airline business rules.

---

## Highlights

- JWT-based authentication and role-based authorization for protected admin operations
- Automatic flight generation workflows with configurable planning horizon
- Reservation flow with passenger management and seat assignment rules
- **Seat Selection Engine**: Interactive seat assignment where passengers select their specific seats during the reservation flow
- **Dynamic Pricing**: Configurable base prices for routes that calculate specific ticket costs per class (Economy, First Class) for each flight
- **Simulated Atomic Payments**: An atomic "pay-to-reserve" flow utilizing a simulated payment gateway to ensure reservations are only persisted upon successful payment confirmation
- **Automated Check-In & Boarding Passes**: Seamless check-in flow that asynchronously generates PDF boarding passes with embedded QR codes for validation and automatically emails them to passengers using Spring Mail and Thymeleaf templates.
- Hybrid backend architecture separating functional features (controllers, services, DTOs) from persistence, config, and security concerns
- Flyway-driven database versioning for reproducible schema evolution
- Dockerized packaging with a multi-stage build for reproducible deployment
- REST API documented with OpenAPI / Swagger UI
- Automated tests covering business logic, controller behavior, and application context bootstrapping
- CI/CD (GitHub Actions): unified workflow (`.github/workflows/backend-ci-cd.yml`) running tests and SonarCloud on PRs/pushes; builds the Docker image once and publishes it to both GitHub Container Registry (GHCR) and AWS ECR from `main`, then deploys to AWS EC2 (via SSM) and Render (backup via `RENDER_DEPLOY_HOOK`).

---

## Architecture

The application implements a Package by Feature architecture combined with a Layered approach for cross-cutting concerns. This structure provides high cohesion by grouping components related to a single functionality together.

- **Feature Modules** (`feature/`) - Contains isolated business capabilities such as `flight`, `route`, `passenger`, and `reservation`. Each feature encapsulates its own web endpoints (Controllers) and business logic (Services, DTOs, Mappers).
- **Persistence Layer** (`persistence/`) - Centralized data access using Spring Data JPA (Entities, Repositories, and Specifications).
- **Security Layer** (`security/`) - Authentication and authorization using Spring Security and JWT, decoupled from the core business logic.
- **Common & Config** (`common/`, `config/`) - Shared utilities, enumerations, global exceptions, and cross-cutting configurations (Async, OpenAPI).

Key business entities:

- **Route:** Represents a flight path between two airports
- **RouteSchedule:** Days and times when a route is operated
- **Flight:** A specific instance of a route on a given date
- **AirplaneType:** Defines aircraft configuration and seat capacity
- **Reservation:** Represents a booking for a specific flight and its passengers

---

## Tech Stack

- Java 21
- Maven
- Spring Boot 3
- Spring Data JPA
- Spring Security + JWT
- PostgreSQL
- Flyway
- Docker
- OpenAPI / Swagger UI
- JUnit 5
- Mockito
- Testcontainers
- JaCoCo
- SonarCloud
- GitHub Actions

---

## Database

- Database schema is managed using Flyway versioned migrations
- No automatic schema generation is intended for production environments
- Entities are aligned with migration scripts

## Entity Relationship Diagram

The following diagram represents the core data model of the Falcon Booking System.

![ER Diagram](docs/erd.png)

---

## Quality Assurance

The project includes an automated quality pipeline focused on code correctness, maintainability, and long-term reliability.

- **Unit Tests** using JUnit 5 and Mockito
- **Integration Tests** using Testcontainers with PostgreSQL to validate production-like behavior
- **JaCoCo** for code coverage reporting
- **SonarCloud** for static analysis of bugs, vulnerabilities, code smells, and maintainability

---

## CI/CD

The project uses **GitHub Actions** in a single unified workflow (`.github/workflows/backend-ci-cd.yml`) to automate the delivery pipeline:

- Executes unit and integration tests (`./mvnw clean verify`) on pushes to `main` and pull requests to `main` / `develop`
- Generates JaCoCo coverage reports and runs SonarCloud static analysis
- Builds the Docker image once and publishes it to both **GitHub Container Registry (GHCR)** and **AWS ECR** (authenticated via OIDC) on pushes to `main`
- Deploys the exact commit image to **AWS EC2** via AWS SSM (verifying container state and HTTP readiness) and triggers a backup deployment on **Render** via `RENDER_DEPLOY_HOOK`

---

## Cloud Infrastructure (AWS)

The production platform runs on **AWS (`us-east-2`)**, with core networking, DNS, and edge delivery managed as Infrastructure as Code in [**falcon-infra**](https://github.com/CamiloLVZ/falcon-infra) (Terraform `>= 1.10`, AWS Provider `~> 6.0`, S3 native state locking):

- **Compute & Reverse Proxy:** **Amazon EC2 (`t3.micro`)** running the Dockerized Spring Boot container behind **Caddy** for automatic TLS termination (HTTP/2 & HTTP/3).
- **Private Database:** **Amazon RDS PostgreSQL 17.7** isolated in a private security group (`falcon-rds-sg`) that accepts port `5432` exclusively from the EC2 security group (`falcon-ec2-sg`).
- **DNS & Routing:** Cloudflare NS delegation to an **Amazon Route 53** Public Hosted Zone (`api.falconbooking.org` `A` record), while the frontend is delivered via **Amazon CloudFront** (OAC + ACM TLS) backed by a private **S3** bucket.
- **Zero-Secret Deployments:** GitHub Actions authenticates to AWS via **OIDC** (no static IAM access keys), pushing images to **Amazon ECR** and executing zero-SSH deployments through **AWS Systems Manager (SSM)**.
- **Observability:** **Amazon CloudWatch Logs** (14-day retention), **CloudWatch Agent** (`mem_used_percent`, `disk_used_percent`), and **Amazon SNS** email alarms.

---
## How to Run

### Prerequisites

- Docker
- PostgreSQL running locally or remotely

### Environment Variables

Set the following variables before starting the application or container (see [`.env.example`](.env.example) for a documented template):

```bash
# Database (required)
DB_URL=jdbc:postgresql://localhost:5432/falcon_booking
DB_USER=your_db_user
DB_PASSWORD=your_db_password

# Security / JWT & Admin Bootstrap
JWT_SECRET_KEY=changeme-generate-a-secure-secret-at-least-32-chars
ADMIN_EMAIL=admin@falcon.com
ADMIN_PASSWORD=admin123

# Base URL & CORS
APP_BASE_URL=http://localhost:8080
CORS_ALLOWED_ORIGINS=http://localhost:3000

# Email provider: smtp (default) | resend
MAIL_PROVIDER=smtp
MAIL_FROM_NAME=Falcon Booking

# Email - SMTP (used when MAIL_PROVIDER=smtp)
MAIL_USERNAME=your_email@gmail.com
MAIL_PASSWORD=your_gmail_app_password

# Email - Resend API (used when MAIL_PROVIDER=resend)
RESEND_API_KEY=your_resend_api_key
MAIL_FROM_ADDRESS=noreply@falconbooking.org
```

### Business Configuration

Part of the business behavior is intentionally configured through
[`application.properties`](/src/main/resources/application.properties)
instead of being hardcoded. This makes the system easier to adapt to different operational rules without changing source code.

#### Base URL

- `app.base-url`
  Base URL used to build absolute links (boarding pass validation, email links). Set to the public API domain in production.

#### Authentication and Admin Bootstrap

- `app.admin.email`
  Default admin email used during application bootstrap.
- `app.admin.password`
  Default admin password used during application bootstrap.
- `app.jwt.secret-key`
  Secret key used to sign and validate JWT tokens.
- `app.jwt.issuer`
  Logical issuer name embedded in generated JWT tokens.
- `app.jwt.expiration-ms`
  Token lifetime in milliseconds.
- `app.password-reset.token-expiration-minutes`
  Time until password reset tokens expire

#### Flight Generation Rules

- `app.generation.horizon-days`
  Maximum number of days ahead for which flights can be generated automatically.
- `app.generation.batch-size`
  Number of flight records processed per batch during generation workflows.
- `app.generation.minimum-hours-before-departure`
  Minimum time window required before departure for operational generation rules to allow creating flights.

#### Operational Flight Status Rules

- `app.flight.status.update-rate-ms`
  Frequency, in milliseconds, used by the status update process for checking whether flights should transition between operational states.
- `app.flight.check-in.hours-before-to-start`
  Number of hours before departure when check-in becomes available.
- `app.flight.check-in.hours-before-to-close`
  Number of hours before departure when check-in closes.
- `app.flight.boarding.minutes-before-to-start`
  Number of minutes before departure when boarding starts.
- `app.flight.boarding.minutes-before-to-close`
  Number of minutes before departure when boarding closes.
- `app.reservation.cancellation.minimum-hours-before-departure`
  Minimum number of hours before departure when reservation cancellation is permitted.

These properties are useful to show recruiters that core business rules were designed to be configurable and environment-driven, rather than hidden inside service implementations.

### Run with Docker

Build the image:

```bash
docker build -t falcon-booking-api .
```

Run the container:

```bash
docker run --rm -p 8080:8080 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/falcon_booking \
  -e DB_USER=your_db_user \
  -e DB_PASSWORD=your_db_password \
  -e JWT_SECRET_KEY=changeme-generate-a-secure-secret-at-least-32-chars \
  -e APP_BASE_URL=http://localhost:8080 \
  -e CORS_ALLOWED_ORIGINS=http://localhost:3000 \
  -e MAIL_PROVIDER=smtp \
  -e MAIL_FROM_NAME="Falcon Booking" \
  -e MAIL_USERNAME=your_email@gmail.com \
  -e MAIL_PASSWORD=your_gmail_app_password \
  falcon-booking-api
```

The project uses a multi-stage Docker build:

- the build stage packages the application with Maven
- the runtime stage runs the generated JAR on a Java 21 JRE image

This is the most convenient way to demo the project because it avoids requiring a local Java or Maven installation beyond Docker itself.

### Run Locally Without Docker

If you want to run it directly on your machine instead:

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux / macOS:

```bash
./mvnw spring-boot:run
```

By default, the application runs with the `dev` profile.

### Local API Documentation

Once the application is running, Swagger UI should be available at:

```text
http://localhost:8080/api/swagger-ui/index.html
```

OpenAPI JSON should be available at:

```text
http://localhost:8080/api/v3/api-docs
```

### Run All Tests

```bash
./mvnw verify
```

On Windows:

```powershell
.\mvnw.cmd verify
```

This command executes:

- Unit tests
- Integration tests (Testcontainers)
- JaCoCo coverage report generation


The coverage report is generated at:
```md
target/site/jacoco/index.html
```
---

## API Documentation

Interactive API documentation is available through Swagger UI.

### Live Demo & Related Repositories

The complete system is deployed and publicly accessible. You can test the API functionality visually through the Web Frontend application, inspect the API endpoints via Swagger UI, or explore the companion repositories:

| Resource | Description | Link |
|---|---|---|
| **Web Frontend App** | Live application to test booking, flights, and reservations | [falconbooking.org](https://falconbooking.org) / [www.falconbooking.org](https://www.falconbooking.org) |
| **Backend API** | Base URL for the production REST API | [api.falconbooking.org](https://api.falconbooking.org) |
| **Swagger UI** | Interactive OpenAPI console to test API endpoints | [api.falconbooking.org/api/swagger-ui/index.html](https://api.falconbooking.org/api/swagger-ui/index.html) |
| **Frontend Repository** | Source code repository for the React/TypeScript Web Frontend | [github.com/CamiloLVZ/FalconFrontend](https://github.com/CamiloLVZ/FalconFrontend) |
| **Infrastructure (IaC)** | Terraform definitions for AWS networking, DNS, Security Groups, and CloudFront/S3 | [github.com/CamiloLVZ/falcon-infra](https://github.com/CamiloLVZ/falcon-infra) |

### Preview
![Swagger UI Preview](docs/swagger-preview.png)


This project is for educational and portfolio purposes.

---

## Author

Juan Camilo Londoño  
Backend Developer (Java / Spring Boot)
