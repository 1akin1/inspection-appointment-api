# Inspection Appointment API

A REST API for booking vehicle inspection appointments across a nationwide network of
inspection stations: owners book, cancel and reschedule; station staff record results;
admins manage stations, capacity and time slots.

> **Note:** This is an independent **portfolio project**, not the system of any real company.
> Payments are **simulated** by a fake gateway; no money moves and no real card data is handled.

**Stack:** Java 21 · Spring Boot 4.2 · Spring Security (JWT) · Spring Data JPA / Hibernate 7 ·
PostgreSQL 16 · Flyway · springdoc OpenAPI · JUnit 5 · Testcontainers · Docker Compose · GitHub Actions

---

## Highlights

- **Concurrency-safe booking.** The race condition was reproduced on purpose first (10 parallel
  bookings into a 2-lane slot all succeeded), then fixed with optimistic locking + retry and
  database constraints, and compared with pessimistic locking. A multithreaded test proves both.
- **Business rules in the service layer:** cancellation deadline, one active booking per vehicle,
  reduced-fee re-inspection window after a failed inspection, inspection expiry warnings.
- **Transactions:** a declined payment rolls back the whole booking (no appointment, no lane taken).
- **Role-based security:** stateless JWT; `OWNER`, `STAFF` (bound to one station), `ADMIN`.
- **Schema owned by migrations:** hand-written Flyway scripts, `ddl-auto: validate`.
- **Tested against real PostgreSQL** with Testcontainers, 60 tests, run in CI on every push.

## Architecture

```mermaid
flowchart LR
    Client["Client<br/>(Swagger UI, curl, app)"] -->|HTTPS + Bearer JWT| Sec
    subgraph API["Spring Boot application"]
        Sec["Security filter chain<br/>JWT validation, roles"] --> C["Controllers<br/>HTTP + DTOs + @Valid"]
        C --> S["Services<br/>business rules, @Transactional"]
        S --> R["Repositories<br/>Spring Data JPA"]
        S --> PG["PaymentGateway<br/>(fake)"]
        EH["@RestControllerAdvice<br/>errors as problem+json"] -.-> C
    end
    R --> DB[("PostgreSQL 16<br/>schema by Flyway")]
```

Code is organized **by feature** (`station`, `slot`, `appointment`, `inspection`, `payment`,
`vehicle`, `user`, `auth`), each with its own controller / service / repository / DTOs.
Cross-cutting pieces live in `config` and `common`.

### Data model

```mermaid
erDiagram
    STATION ||--o{ SLOT : offers
    STATION ||--o{ APP_USER : "employs (staff)"
    APP_USER ||--o{ VEHICLE : owns
    VEHICLE ||--o{ APPOINTMENT : has
    SLOT ||--o{ APPOINTMENT : holds
    APPOINTMENT ||--o| INSPECTION : "results in"
    APPOINTMENT ||--o| PAYMENT : "paid by"
    APP_USER ||--o{ INSPECTION : "inspects (staff)"

    STATION { bigint id string name string city int capacity }
    SLOT { bigint id timestamptz start_time int capacity int booked_count bigint version }
    APPOINTMENT { bigint id string status string type numeric fee }
    INSPECTION { bigint id string result date reinspection_deadline }
    PAYMENT { bigint id numeric amount string status }
    VEHICLE { bigint id string plate date inspection_expiry_date }
    APP_USER { bigint id string email string role }
```

A station's `capacity` is its number of inspection lanes; each slot copies it when generated,
so one slot can hold `capacity` vehicles.

## Running it

Requirements: JDK 21 and Docker.

```bash
# Everything in Docker (API on http://localhost:8080)
docker compose up --build

# Or: database in Docker, API from your IDE / Maven
docker compose up -d db
./mvnw spring-boot:run
```

- Swagger UI: <http://localhost:8080/swagger-ui.html> (click **Authorize** and paste a token)
- Health: <http://localhost:8080/actuator/health>
- A first admin is created at startup: `admin@example.com` / `admin12345`
  (override with `ADMIN_EMAIL` / `ADMIN_PASSWORD`; set `JWT_SECRET` to 32+ random bytes outside local use).

**Port clashes:** the Compose database is published on host port **5433** so it does not collide
with a locally installed PostgreSQL. If something else already uses 8080, run
`APP_HOST_PORT=8081 docker compose up` (Docker) or `PORT=8081 ./mvnw spring-boot:run` (local).
In Windows PowerShell set the variable first: `$env:PORT=8081; ./mvnw spring-boot:run`.
Start the database (`docker compose up -d db`) before running the API locally.

### Tests

```bash
./mvnw verify   # needs Docker running: Testcontainers starts PostgreSQL 16 for the tests
```

### Try the main flow with curl

```bash
B=http://localhost:8080; J='Content-Type: application/json'
ADMIN=$(curl -s -X POST $B/auth/login -H "$J" -d '{"email":"admin@example.com","password":"admin12345"}' | jq -r .accessToken)

# Admin: create a station with 2 lanes and slots for a day
curl -s -X POST $B/stations -H "$J" -H "Authorization: Bearer $ADMIN" \
  -d '{"name":"Ankara Sincan","city":"Ankara","address":"Sincan OSB","capacity":2}'
curl -s -X POST $B/stations/1/slots -H "$J" -H "Authorization: Bearer $ADMIN" \
  -d '{"date":"2027-01-15","openingTime":"09:00","closingTime":"12:00","slotMinutes":30}'

# Owner: sign up, add a vehicle, browse free slots, book
OWNER=$(curl -s -X POST $B/auth/register -H "$J" \
  -d '{"email":"ali@example.com","password":"password1","fullName":"Ali Veli"}' | jq -r .accessToken)
curl -s -X POST $B/vehicles -H "$J" -H "Authorization: Bearer $OWNER" \
  -d '{"plate":"06 ABC 123","brand":"Fiat","model":"Egea","modelYear":2020,"inspectionExpiryDate":"2027-01-20"}'
curl -s "$B/stations/1/slots?date=2027-01-15"
curl -s -X POST $B/appointments -H "$J" -H "Authorization: Bearer $OWNER" \
  -d '{"vehicleId":1,"slotId":1,"cardToken":"tok_visa"}'      # "fail_card" simulates a declined card
```

## API overview

| Method | Path | Who | What |
|---|---|---|---|
| POST | `/auth/register` | anyone | Sign up as vehicle owner, returns a JWT |
| POST | `/auth/login` | anyone | Returns a JWT |
| GET | `/me` | logged in | Current user |
| GET | `/stations?city=` · `/stations/{id}` · `/stations/cities` | anyone | Browse stations / provinces |
| POST · PUT · DELETE | `/stations` · `/stations/{id}` | admin | Manage stations and capacity |
| GET | `/stations/{id}/slots?date=` | anyone | Free, future slots of a day |
| POST · DELETE | `/stations/{id}/slots` · `/stations/{id}/slots/{slotId}` | admin | Generate a day's slots, remove an unused one |
| POST · GET · PUT · DELETE | `/vehicles` · `/vehicles/{id}` | owner | Own vehicles, with inspection status and warning |
| POST · GET | `/appointments` · `/appointments/{id}` | owner | Book (and pay) / list own appointments |
| POST | `/appointments/{id}/cancel` | owner | Cancel (refund), until the deadline |
| POST | `/appointments/{id}/reschedule` | owner | Move to another slot, until the deadline |
| GET | `/staff/appointments?date=` | staff, admin | The day's appointments at the staff member's station |
| POST | `/appointments/{id}/inspection` | staff, admin | Record PASSED / FAILED |
| GET | `/staff/brake-bench/scenarios` | staff, admin | What the simulated brake bench can measure |
| POST | `/appointments/{id}/brake-tests` | staff, admin | Run a brake test of one axle and store it |
| POST | `/appointments/{id}/damage-checks` | staff, admin | Analyse a damage photo and store it (assistive) |
| GET | `/appointments/{id}/measurements` · `.../damage-checks/{checkId}/photo` | owner, staff, admin | What was measured |
| GET | `/appointments/{id}/report` | owner, staff, admin | PDF inspection report, once a result exists |
| POST · GET · PUT · DELETE | `/admin/users` · `/admin/users/{id}` | admin | Manage staff and admin accounts |

Errors use RFC 9457 problem details:
`400` validation · `401` not logged in / bad credentials · `402` payment declined ·
`403` wrong role or station · `404` missing or not yours · `409` conflict (full slot, duplicate) ·
`422` business rule (deadline passed, slot in the past...) · `413` photo too large · `503` measuring device offline.

## Business rules

| Rule | Where |
|---|---|
| Changes (cancel / reschedule) only until **2 h** before the slot | `AppointmentService#requireChangeable`, `app.booking.cancellation-deadline` |
| A vehicle can hold **one active booking** | service check + partial unique index (`V4`) |
| Slots in the past or full cannot be booked | `AppointmentService#requireBookable` + `CHECK booked_count <= capacity` |
| **PASSED** renews the inspection for 2 years | `InspectionService`, `app.inspection.validity-years` |
| **FAILED** opens a 30-day **re-inspection** window at a reduced fee (625 instead of 2500) | `Inspection#grantsReinspectionOn`, `app.booking.reinspection-fee` |
| Vehicles show `VALID` / `EXPIRING_SOON` (30 days) / `EXPIRED`, bookings carry warnings | `Vehicle#inspectionStatus` |
| **PASSED** is refused while the latest brake test of an axle is FAIL or INVALID; with `REQUIRE_BRAKE_TEST=true` both axles must be tested | `InspectionService#requireBrakesAllowPassing` |
| Records with history are not deleted: vehicles with appointments, used slots, staff who recorded results (deactivate instead) | services + foreign keys |
| Plate and expiry date are fixed after a vehicle's first booking | `VehicleService#update` |
| Admins cannot delete, demote or deactivate themselves | `UserService` |
| Staff only see and inspect their own station's appointments | `InspectionService`, `AppointmentService#listForStation` |

All numbers are configuration (`application.yaml`), not code.

## Measuring devices (optional)

The brake bench and the damage detector are separate services, set with `BRAKE_BENCH_URL` and
`DAMAGE_DETECTOR_URL`. Without them the measurement endpoints answer `503` and everything else works.
[vehicle-inspection-system](https://github.com/1akin1/vehicle-inspection-system) starts all of them
together with a web panel.

The PDF report (OpenPDF) is created on request and not stored: nothing can be measured after the
result, so there is no second copy that could differ from the data. Its fonts are embedded because
the standard PDF fonts have no Turkish letters.

## The concurrency problem, and how it was fixed

**The bug (step 5a).** Booking reads the slot, checks `booked_count < capacity`, then writes
`booked_count + 1`. When 10 owners book the same 2-lane slot at the same instant, every
transaction reads `0`, passes the check and writes `1`:

```
succeeded=10 appointmentsInSlot=10 bookedCount=1     <- 8 overbooked, and the counter is wrong too
```

`BookingConcurrencyTest` reproduces this reliably: a `CountDownLatch` releases all threads together.

**The fix (step 5b), in layers:**

1. **Optimistic locking**: `@Version` on `Slot`. Hibernate's update becomes
   `UPDATE slot SET booked_count=?, version=? WHERE id=? AND version=?`. Only the first writer
   matches; the others get `OptimisticLockingFailureException` and their transaction rolls back.
2. **Retry in a fresh transaction**: `AppointmentService` runs each attempt with a
   `TransactionTemplate` and retries up to 5 times. The retry re-reads the slot, so it either
   books a remaining lane or sees the slot full and answers `409`. (Retrying inside the same
   transaction would not work: its entities are stale.)
3. **Database constraints** as the final guarantee, whatever the code does:
   `CHECK (booked_count <= capacity)` and a partial unique index
   `ON appointment (vehicle_id) WHERE status = 'BOOKED'`. The index also covers a case
   `@Version` cannot: one vehicle double-clicking into two *different* slots.

```
succeeded=2 appointmentsInSlot=2 bookedCount=2       <- after the fix, both strategies
```

**Optimistic vs pessimistic** (`app.booking.locking=optimistic|pessimistic`):

| | Optimistic (`@Version`) | Pessimistic (`SELECT ... FOR UPDATE`) |
|---|---|---|
| How | detect the conflict at commit, retry | lock the row on read, others wait |
| Good when | conflicts are rare (most slots) | conflicts are frequent (a popular slot right after release) |
| Cost | wasted work + retries under contention | row locks held during the transaction, risk of waits/deadlocks |

Optimistic is the default because most slots are not contended. `PessimisticBookingConcurrencyTest`
runs the same tests with the pessimistic strategy.

## Design decisions ("why?")

**Step 1: Layers, DTOs, validation**
- *Controller → service → repository.* The controller only speaks HTTP; rules live in services so
  they apply to every caller and can be tested without HTTP; repositories only talk to the database.
- *DTOs instead of entities.* The JSON contract stays stable when tables change, lazy JPA relations
  are never serialized by accident, and clients cannot set fields such as `id` or `role`.
- *`@RestControllerAdvice`.* One place maps exceptions to status codes, so every error has the same shape.

**Step 2: Database**
- *Flyway + `ddl-auto: validate`.* The schema is versioned code, reviewed and repeatable on every
  environment; Hibernate only checks that entities match it. `update` can silently produce a
  different schema per machine and never drops or renames safely.
- *Indexes on foreign keys.* PostgreSQL does not create them automatically; "my vehicles" and
  "this slot's appointments" queries need them.
- *Constraints in the database* (`CHECK`, `UNIQUE`, FKs): the application can have bugs or run
  concurrently; the database is the single place that can guarantee consistency.

**Step 3: Security**
- *Authentication vs authorization.* Login proves who you are (password checked against a BCrypt
  hash, then a signed JWT). Authorization decides what you may do: URL rules plus `@PreAuthorize`.
- *Stateless JWT.* No server session, so any instance can serve any request: it scales horizontally.
  Trade-off: a token cannot be revoked before it expires (kept short: 1 h).
- *Spring's own resource server (Nimbus)* signs and validates tokens; no extra JWT library.
- *404 for other people's records* rather than 403, so ids cannot be probed.

**Step 4: Appointment flow**
- *Business logic in services, not controllers*, so it is reusable and each use case is one transaction.
- *Injected `Clock`.* Time-based rules (deadline, expiry) are testable by moving a test clock.
- *`BigDecimal` for money*, never `double`.
- *Payment behind an interface* (`PaymentGateway`), so the fake can be swapped for a real provider.

**Step 5: Concurrency**: see the section above.

**Step 6: Testing**
- *Testcontainers instead of H2*: locking, partial indexes and `CHECK` constraints behave exactly
  as in production. Tests share one Spring context and one container to stay fast.

## Known limitations (honest notes)

- **Payment inside the database transaction.** Calling a real provider inside a DB transaction is a
  bad idea: the transaction stays open during a network call, and a charge that succeeded cannot be
  rolled back if the commit fails afterwards. A production design would reserve the lane, charge,
  then confirm (with an outbox or idempotency keys). The simulated gateway makes this acceptable here.
- Changing a station's capacity does not resize slots that already exist.
- No refresh tokens or token revocation: a deactivated or moved staff member keeps the old rights until
  the token expires (up to 1 h); no rate limiting on login.
- Slot generation is manual (per day); there are no opening-hours calendars or holidays.
- All stations are assumed to be in one time zone (`Europe/Istanbul`, configurable).

## Project history

The commit history follows the learning steps: `Step 1` (Station CRUD) → `Step 2` (schema and
relations) → `Step 3` (JWT and roles) → `Step 4` (appointment flow, naive) → `Step 5a`
(failing race test) → `Step 5b` (fix) → `Step 6` (tests, Swagger, CI, docs).
