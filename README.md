# Booking API
 
[![CI](https://github.com/YOUR_GITHUB_USER/booking-api/actions/workflows/ci.yml/badge.svg)](https://github.com/YOUR_GITHUB_USER/booking-api/actions/workflows/ci.yml)
 
A REST API for appointment booking, for salons, tutors, clinics or any business that sells time slots.
Providers publish services and weekly working hours. Customers see free slots and book them.
**The database itself guarantees a provider can never be double-booked**, even when two requests arrive at the same moment.
 
## Live demo
 
**https://YOUR-SERVICE.onrender.com/swagger-ui.html**
 
Log in with `POST /api/auth/login`, copy the token, click **Authorize**, and try the endpoints.
 
| Email | Password | Role |
|---|---|---|
| `customer@example.com` | `demo1234` | customer |
| `anna@example.com` | `demo1234` | provider (hair salon) |
| `max@example.com` | `demo1234` | provider (math tutoring) |
 
> Runs on free hosting: the first request after a quiet period can take a minute while the server wakes up.
 
## Tech stack
 
Java 21 · Spring Boot 4 · Spring Security (JWT) · Spring Data JPA · PostgreSQL · Flyway · springdoc (Swagger UI) · JUnit 5 · Testcontainers
 
## Features
 
- Register and log in as a customer or provider, with stateless JWT auth and role-based access
- Providers manage services (name, duration, price) and weekly working hours
- Public availability endpoint: free slots for a service on a given day
- Bookings with business rules:
  - must be in the future and fully inside working hours
  - no overlapping bookings per provider (PostgreSQL exclusion constraint)
  - customers can cancel up to 24 hours before; providers and admins at any time
  - optimistic locking against concurrent status changes
- Consistent JSON errors (RFC 9457 problem details)
 
## How double-booking is prevented
 
1. The service layer checks for overlaps first, so the user gets a clear error message.
2. If two requests pass that check at the same moment, PostgreSQL rejects the second one:
 
```sql
CONSTRAINT no_overlapping_bookings EXCLUDE USING gist (
    provider_id WITH =,
    tstzrange(start_time, end_time, '[)') WITH &&
) WHERE (status <> 'CANCELLED')
```
 
The API turns that violation into `409 Conflict`.
 
## Run with Docker (easiest)
 
```bash
docker compose up --build
```
 
This starts PostgreSQL and the API together. Open http://localhost:8080/swagger-ui.html.
To use your own secrets, copy `.env.example` to `.env` and edit it.
 
## Run locally (without Docker for the app)
 
```bash
docker run -d --name booking-db -p 5432:5432 \
  -e POSTGRES_USER=booking -e POSTGRES_PASSWORD=booking -e POSTGRES_DB=booking postgres:16
mvn spring-boot:run
```
 
Swagger UI: http://localhost:8080/swagger-ui.html. Log in, then click **Authorize** and paste the token.
 
Configuration (environment variables): `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET` (at least 32 characters).
 
## Try it with curl
 
```bash
# 1. Register a provider and keep the token
PROVIDER_TOKEN=$(curl -s -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"email":"anna@salon.de","password":"secret123","fullName":"Anna Salon","role":"PROVIDER"}' | jq -r .accessToken)
 
# 2. Set working hours
curl -X PUT localhost:8080/api/working-hours -H "Authorization: Bearer $PROVIDER_TOKEN" -H 'Content-Type: application/json' \
  -d '[{"dayOfWeek":"FRIDAY","startTime":"09:00","endTime":"13:00"},
       {"dayOfWeek":"FRIDAY","startTime":"14:00","endTime":"18:00"}]'
 
# 3. Create a service
curl -X POST localhost:8080/api/services -H "Authorization: Bearer $PROVIDER_TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"Haircut","durationMinutes":30,"price":25.00}'
 
# 4. Register a customer
CUSTOMER_TOKEN=$(curl -s -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \
  -d '{"email":"bob@mail.de","password":"secret123","fullName":"Bob","role":"CUSTOMER"}' | jq -r .accessToken)
 
# 5. See free slots (public), then book one
curl "localhost:8080/api/providers/1/availability?serviceId=1&date=2027-01-15"
curl -X POST localhost:8080/api/bookings -H "Authorization: Bearer $CUSTOMER_TOKEN" -H 'Content-Type: application/json' \
  -d '{"serviceId":1,"startTime":"2027-01-15T08:00:00Z"}'
```
 
## Tests
 
```bash
mvn test   # Docker must be running for the integration tests
```
 
- **Unit tests** (`BookingTest`, `BookingServiceTest`, `AvailabilityServiceTest`, `ScheduleServiceTest`): booking rules, permissions, the 24-hour cancellation rule, slot calculation and schedule validation, with JUnit 5, Mockito and a fixed `Clock`.
- **Concurrency test** (`BookingConcurrencyIntegrationTest`): two customers try to book overlapping slots at the same instant against a real PostgreSQL (Testcontainers). Exactly one succeeds, and the database constraint is also tested directly.
- **API flow test** (`ApiFlowIntegrationTest`): register, set hours, create a service, check availability, book, get a 409 on a double booking, confirm. Also covers 401, 403, 409, 400 and 422 responses.
 
## CI/CD
 
GitHub Actions (`.github/workflows/ci.yml`) runs on every push and pull request:
 
1. **Build and test:** `mvn verify` with all unit tests and the Testcontainers integration tests.
2. **Publish:** on `main`, builds the Docker image and pushes it to GitHub Container Registry as `ghcr.io/<owner>/booking-api:latest` (plus a tag per commit).
 
Dependabot opens weekly pull requests for Maven, GitHub Actions and Docker base-image updates, and CI tests each one.
 
The Docker image uses a multi-stage build, layered jar extraction for fast rebuilds, a non-root user, container-aware memory settings and a health check.
 
## Deploy (free: Render + Neon)
 
The app runs as a Docker web service on [Render](https://render.com) with a free PostgreSQL database on [Neon](https://neon.com).
Neon is used instead of Render's own free database because Render deletes free databases after 30 days.
 
**1. Create the database on Neon**
 
- Sign up and create a project. Choose region **AWS Europe Central (Frankfurt)**, close to Render's Frankfurt region.
- In **Connect**, turn **Connection pooling off** (Flyway migrations work best with a direct connection) and copy the connection string. It looks like
  `postgresql://USER:PASSWORD@ep-xxx.eu-central-1.aws.neon.tech/neondb?sslmode=require`
- Turn it into the three values the app needs:
  - `DB_URL` = `jdbc:postgresql://ep-xxx.eu-central-1.aws.neon.tech/neondb?sslmode=require`
  - `DB_USER` = the user part
  - `DB_PASSWORD` = the password part
 
**2. Deploy on Render**
 
- Push this repository to GitHub.
- In Render: **New → Blueprint**, select the repository. Render reads `render.yaml`.
- Enter `DB_URL`, `DB_USER` and `DB_PASSWORD` when asked, then **Apply**.
- The first build takes a few minutes. Flyway creates the tables, and the `demo` profile adds the demo accounts.
- Open `https://<your-service>.onrender.com/swagger-ui.html`.
 
**What the Blueprint sets up**
 
- Free web service in Frankfurt, built from the `Dockerfile`
- Deploys automatically, but only after the GitHub Actions tests pass
- A random `JWT_SECRET` generated by Render
- `prod` profile: HTTPS-aware URLs behind Render's proxy, a small connection pool that lets Neon scale to zero, fewer threads
- Health checks on `/actuator/health/liveness`, which doesn't query the database, so checks don't keep Neon awake
 
**Free tier limits to know**
 
- The Render free service sleeps after 15 minutes without traffic, and waking up takes about a minute.
- Neon's free plan has a monthly compute allowance. With scale-to-zero, a demo stays well within it.
- For an always-on service, switch the Render plan to a paid instance. Nothing else changes.
 
## Endpoints
 
| Method | Path | Who |
|---|---|---|
| POST | `/api/auth/register`, `/api/auth/login` | public |
| GET | `/api/providers` | public |
| GET | `/api/providers/{id}/services` | public |
| GET | `/api/providers/{id}/working-hours` | public |
| GET | `/api/providers/{id}/availability?serviceId=&date=` | public |
| GET | `/api/users/me` | logged in |
| POST / PUT / DELETE | `/api/services`, `/api/services/{id}` | provider |
| PUT | `/api/working-hours` | provider |
| POST | `/api/bookings` | customer |
| GET | `/api/bookings/me` | logged in |
| GET | `/api/bookings/provider` | provider |
| GET | `/api/bookings/{id}` | customer, provider or admin of that booking |
| PATCH | `/api/bookings/{id}/confirm` | provider, admin |
| PATCH | `/api/bookings/{id}/cancel` | customer (24 h rule), provider, admin |
 
## Project structure
 
Organized by feature: `auth`, `user`, `service`, `schedule`, `booking`, `common`.
