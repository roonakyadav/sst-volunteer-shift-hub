# Volunteer Shift Hub

SST Spring Boot Lab 02: a persisted directory of organizer profiles and volunteer shift listings.

## Setup

Requirements: Java 17+, PostgreSQL, and Python 3 for the optional HTTP verification script. Maven is provided by the wrapper.

Create a dedicated database using an administrative PostgreSQL account (for example, `psql -U postgres`):

```sql
CREATE ROLE volunteer_hub LOGIN;
\password volunteer_hub
CREATE DATABASE volunteer_shift_hub OWNER volunteer_hub;
```

Set your connection details in the shell; use the password you set above:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/volunteer_shift_hub
export DB_USERNAME=volunteer_hub
read -rs -p "Database password: " DB_PASSWORD; echo
export DB_PASSWORD
./mvnw spring-boot:run
```

The application listens on port 8080. Hibernate updates the schema on startup, retaining records across restarts. No database credentials are committed.

## Data model and DTO decisions

- `OrganizerProfile`: generated Long ID, organizationName, email, mission, causes.
- `VolunteerShift`: generated Long ID, title, description (including meeting details), tags, ownerId.
- A listing has a required JPA many-to-one relationship to an existing organizer. Causes and tags are persisted in separate element collection tables.
- Each module has independent CreateRequest, ReplaceRequest, PatchRequest and Response DTOs. Responses contain only the documented fields, never nested JPA entities.
- POST and PUT require all editable fields. PUT preserves the generated ID and replaces all editable values.
- PATCH updates provided non-null fields; omitted fields and explicit JSON null leave the previous values unchanged. An empty array clears causes or tags. An empty string is invalid.
- Names, descriptions and tags are trimmed. Emails and tags are normalized to lowercase. Duplicate tags are removed and response tags are sorted. Search matches entire tags, ignoring case.
- Emails are unique at the database level and checked case-insensitively by the service. An unknown owner returns 404, including for owner-filtered listings. An existing owner with no listings returns an empty array.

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

Invalid inputs return 400, missing records or owners return 404, and conflicting emails return 409. No matches return HTTP 200 with an empty JSON array.

## Example walkthrough

```bash
curl -i -X POST http://localhost:8080/api/profiles \
  -H 'Content-Type: application/json' \
  -d '{"organizationName":"River Cleanup Collective","email":"river-team@example.test","mission":"Organizes riverside cleanups","causes":["environment"]}'
```

Use the returned profile ID as ownerId below (1 is an example for a fresh database):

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

Import `postman/Volunteer-Shift-Hub.postman_collection.json` into Postman. Run the collection sequentially against a fresh database; create requests store the returned IDs in collection variables.

For automated checks, point the DB variables at a **fresh disposable PostgreSQL database** (the script inserts sample records and expects an empty database):

```bash
export DB_DDL_AUTO=update
./mvnw -B -DskipTests package
python3 scripts/verify_api.py
```

The script starts the built application on an available local port, runs the HTTP checks, restarts it against the same database, and verifies persisted records. It stops the application at completion.

Verified locally with Java 21 (target Java 17), Spring Boot 4.1.2 and PostgreSQL 19: build succeeded; **43 HTTP checks passed**, including all 13 routes, DTO-only response fields, PUT/PATCH semantics, exact mixed-case tag searches, empty results, invalid input, duplicate email, unknown record/owner, owner reassignment, and persistence across restart.

## Scope

Lab 02 only. Event publishing, capacity enforcement, volunteer sign-ups, cancellations, authentication, pagination and a global error handler are intentionally deferred.
