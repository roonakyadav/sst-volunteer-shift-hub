# Volunteer Shift Hub

SST Spring Boot Lab 03 extends the Lab 02 directory of organizer profiles and volunteer shifts with validated writes, paginated searches and structured errors.

## Setup

Install Java 17 or later and PostgreSQL. Use the included Maven wrapper to build and run the application.

Create a dedicated database using an administrative PostgreSQL account, for example with `psql -U postgres`.

```sql
CREATE ROLE volunteer_hub LOGIN;
\password volunteer_hub
CREATE DATABASE volunteer_shift_hub OWNER volunteer_hub;
```

Set the connection details in the shell and enter the password you set above.

```bash
export DB_URL=jdbc:postgresql://localhost:5432/volunteer_shift_hub
export DB_USERNAME=volunteer_hub
read -rs -p "Database password: " DB_PASSWORD; echo
export DB_PASSWORD
./mvnw spring-boot:run
```

The application listens on port 8080. To upgrade a Lab 02 database, use its existing connection details. Hibernate updates the existing tables, then the startup SQL creates a unique index on `lower(email)`. The database role needs permission to create the index. If a previous direct database writer inserted case-only duplicates, resolve those records before starting the upgrade.

## Data model and DTO decisions

- `OrganizerProfile`: generated Long ID, organizationName, email, mission, causes.
- `VolunteerShift`: generated Long ID, title, description (including meeting details), tags, ownerId.
- A listing has a required JPA many-to-one relationship to an existing organizer. Causes and tags are persisted in separate element collection tables.
- Each module has independent CreateRequest, ReplaceRequest, PatchRequest and Response DTOs. Responses contain only the documented fields, never nested JPA entities.
- POST and PUT require every editable field. PUT preserves the generated ID. PATCH validates supplied fields, rejects explicit null, and preserves omitted fields. `{}` is a valid no-op, and `[]` clears a tag collection.
- Organization names and titles must contain 2–100 characters after trimming. Missions and descriptions require 5–1000. Contact email must be valid and at most 254 characters. Listing owners must have a positive integer ID and an existing profile.
- Causes and tags are arrays of 0–10 entries, counted before deduplication. Each trimmed entry must contain 1–40 characters. Emails and tags are stored in lowercase. Returned tags are distinct and sorted.

## API endpoints

| HTTP | Path | Success |
|---|---|---|
| POST | /api/profiles | 201 |
| GET | /api/profiles | 200 |
| GET | /api/profiles/{id} | 200 |
| PUT | /api/profiles/{id} | 200 |
| PATCH | /api/profiles/{id} | 200 |
| GET | /api/profiles/search?tag=environment | 200 |
| POST | /api/listings | 201 |
| GET | /api/listings | 200 |
| GET | /api/listings/{id} | 200 |
| PUT | /api/listings/{id} | 200 |
| PATCH | /api/listings/{id} | 200 |
| GET | /api/listings/search?tag=cleanup | 200 |
| GET | /api/listings/by-owner/{ownerId} | 200 |

All five collection routes return records in ascending ID order. They accept zero-based `page` (default 0) and `size` (default 10, range 1–100). Searches require a trimmed, nonblank tag of up to 40 characters and match a full tag case-insensitively. For example, a search on page 3 with no matches returns HTTP 200 and this body.

```json
{"content":[],"page":3,"size":10,"totalElements":0,"totalPages":0,"first":true,"last":true}
```

A page beyond the last match has empty content and retains the matching totals. An existing owner with no listings gets an empty page. An unknown owner returns 404 on both reads and writes.

Errors include `status`, `message`, `path` and an `errors` object keyed by field or parameter. Invalid input returns 400, missing records return 404 and duplicate profile emails return 409. Unsupported methods and media types return 405 and 415. Unexpected failures are logged and return 500 with the message `Internal server error` and empty field errors.

## Example walkthrough

```bash
curl -i -X POST http://localhost:8080/api/profiles \
  -H 'Content-Type: application/json' \
  -d '{"organizationName":"River Cleanup Collective","email":"river-team@example.test","mission":"Organizes riverside cleanups","causes":["environment"]}'
```

Use the returned profile ID as ownerId below (1 is an example for a fresh database).

```bash
curl -i -X POST http://localhost:8080/api/listings \
  -H 'Content-Type: application/json' \
  -d '{"title":"Riverside sorting shift","description":"Saturday 09:00 at the east entrance","tags":["cleanup"],"ownerId":1}'
curl 'http://localhost:8080/api/profiles/search?tag=ENVIRONMENT'
curl 'http://localhost:8080/api/listings/search?tag=CLEANUP'
curl http://localhost:8080/api/listings/by-owner/1
curl -X PATCH http://localhost:8080/api/listings/1 \
  -H 'Content-Type: application/json' -d '{"description":"Sunday 10:00 at the east entrance"}'
```

## Verification

Run the tests and build the executable JAR. The JUnit suite covers direct service validation, database conflict translation and an unexpected exception injected into the real controller with MockMvc. It checks both the safe 500 response and the logged cause.

```bash
./mvnw -B verify
python3 scripts/verify_api.py
```

The Python suite requires Python 3 and the PostgreSQL server tools `initdb`, `pg_ctl` and `psql` on PATH. Run it as a regular user on Linux or macOS. It starts a password-protected temporary PostgreSQL cluster and the packaged application on loopback ports, runs the HTTP checks, restarts the application to verify persistence, then removes the cluster. It supplies its own database settings.

To also exercise an in-place upgrade, build the repository’s final Lab 02 revision under `target/` and pass its JAR to the same verifier.

```bash
mkdir -p target/lab02-baseline
git archive 7705f407a014b599f69b3e2ca6146de5ec311773 | tar -x -C target/lab02-baseline
./mvnw -B -f target/lab02-baseline/pom.xml package
python3 scripts/verify_api.py --lab02-jar target/lab02-baseline/target/volunteer-shift-hub-0.0.1-SNAPSHOT.jar
```

For a manual walkthrough, import `postman/Volunteer-Shift-Hub.postman_collection.json` and run its requests in order against a fresh disposable application database. The collection records generated IDs for subsequent requests.

Verified on Java 21, Spring Boot 4.1.2 and PostgreSQL 19. The Maven build passed all 5 JUnit tests. The Python suite passed 325 HTTP checks on Lab 03 and 10 additional HTTP checks across the Lab 02 upgrade. Direct SQL inserts also confirmed case-insensitive email uniqueness on both fresh and upgraded schemas.
