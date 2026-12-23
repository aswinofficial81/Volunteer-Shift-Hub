# Volunteer Shift Hub

A Spring Boot REST API for managing volunteer organizer profiles and their volunteer shift listings, backed by a file-based H2 database for persistence across restarts, with Jakarta Bean Validation, pagination, custom domain exceptions, and centralized `ErrorResponse` handling.

## Project Overview & Architecture

The application is built with **Spring Boot 3.4.5** and **Java 21** under the root package `edu.sst.volunteershifthub`, following a clean layered architecture:

```
src/main/java/edu/sst/volunteershifthub/
├── VolunteerShiftHubApplication.java   # Spring Boot entry point
├── entity/                             # JPA entities mapped to H2 tables
│   ├── OrganizerProfile.java
│   └── VolunteerShift.java
├── repository/                         # Spring Data JPA repositories & paginated JPQL queries
│   ├── OrganizerProfileRepository.java
│   └── VolunteerShiftRepository.java
├── dto/                                # Request/Response, PageResponse, and ErrorResponse DTOs
│   ├── OrganizerProfileCreateRequest.java
│   ├── OrganizerProfileReplaceRequest.java
│   ├── OrganizerProfilePatchRequest.java
│   ├── OrganizerProfileResponse.java
│   ├── OrganizerProfilePageResponse.java
│   ├── VolunteerShiftCreateRequest.java
│   ├── VolunteerShiftReplaceRequest.java
│   ├── VolunteerShiftPatchRequest.java
│   ├── VolunteerShiftResponse.java
│   ├── VolunteerShiftPageResponse.java
│   └── ErrorResponse.java
├── exception/                          # Custom domain exceptions & @RestControllerAdvice
│   ├── OrganizerProfileNotFoundException.java
│   ├── VolunteerShiftNotFoundException.java
│   ├── DuplicateOrganizerProfileEmailException.java
│   ├── InvalidRequestException.java
│   └── GlobalExceptionHandler.java
├── service/                            # Transactional business logic, trimming & validation
│   ├── OrganizerProfileService.java
│   └── VolunteerShiftService.java
└── controller/                         # @Validated REST controllers (/api/profiles, /api/listings)
    ├── OrganizerProfileController.java
    └── VolunteerShiftController.java
```

### Layer Responsibilities

- **Entity (`entity`)**: `OrganizerProfile` (`organizer_profiles`) and `VolunteerShift` (`volunteer_shifts`) with `@ElementCollection` tag tables (`organizer_profile_tags`, `volunteer_shift_tags`) and a `@ManyToOne` relationship from `VolunteerShift.owner` to `OrganizerProfile`.
- **Repository (`repository`)**: Extends `JpaRepository` with case-insensitive email lookup (`findByEmailIgnoreCase`), paginated case-insensitive tag search (`findDistinctByTag(String tag, Pageable pageable)` with explicit `countQuery`), and paginated owner lookup (`findByOwner_Id(Long ownerId, Pageable pageable)`).
- **DTO (`dto`)**: Separates API contracts from persistence entities using Create, Replace (`PUT`), Patch (`PATCH`), single-item Response, `PageResponse`, and `ErrorResponse` classes.
- **Exception (`exception`)**: Custom runtime exceptions and `GlobalExceptionHandler` (`@RestControllerAdvice`) returning standardized `ErrorResponse` payloads for domain errors, validation failures, malformed requests, framework HTTP errors (`404`, `405`, `415`), and unexpected `500` errors.
- **Service (`service`)**: `@Service` and `@Transactional` components enforcing uniqueness checks (`409 Conflict`, including `DataIntegrityViolationException` translation), resource existence checks (`404 Not Found`), trimmed length validation (`400 Bad Request`), `PATCH` explicit-null rejection, and deterministic `PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"))` pagination.
- **Controller (`controller`)**: `@RestController` and `@Validated` endpoints validating `@PathVariable @Positive` IDs, `@RequestParam` pagination/search constraints, and `@Valid` request bodies, returning DTOs (never raw JPA entities).

## Database Setup

The application uses an **H2 file-based database** configured in `src/main/resources/application.properties`:

```properties
spring.application.name=Volunteer Shift Hub
spring.datasource.url=jdbc:h2:file:./data/volunteershifthub;DB_CLOSE_ON_EXIT=FALSE;AUTO_RECONNECT=TRUE
spring.jpa.hibernate.ddl-auto=update
spring.jpa.open-in-view=false
```

- **Location**: `./data/volunteershifthub` (created automatically on first startup).
- **Persistence across restarts**: Because the JDBC URL uses `jdbc:h2:file:./data/volunteershifthub` with `spring.jpa.hibernate.ddl-auto=update`, all organizer profiles, volunteer shifts, and tags are persisted on disk and survive application restarts.
- **Git hygiene**: The `./data/` directory is excluded in `.gitignore`.

## Validation Rules, DTO Design & Generated ID Protection

1. **No Entity Exposure**: Controllers accept and return DTOs only, preventing accidental exposure of JPA lazy relationships (`owner`, `shifts`), avoiding Jackson recursion issues, and decoupling the external API schema from internal database tables.
2. **Generated ID Protection**: Entity IDs are database-generated (`@GeneratedValue(strategy = GenerationType.IDENTITY)`). None of the request DTOs (`*CreateRequest`, `*ReplaceRequest`, `*PatchRequest`) include an `id` field, so clients cannot inject or overwrite primary keys on `POST`, `PUT`, or `PATCH`.
3. **Jakarta Bean Validation & Trimmed Length Rules**:
   - **Organizer Profile (`Create` / `Replace`)**:
     - `organizationName`: `@NotBlank`, `2–100` characters after trimming
     - `email`: `@NotBlank`, `@Email`, `@Size(max = 254)`
     - `mission`: `@NotBlank`, `5–1000` characters after trimming
     - `tags`: `@NotNull`, `@Size(max = 10)` (`0–10` tags), each tag `@NotBlank` and `1–40` characters after trimming
   - **Volunteer Shift (`Create` / `Replace`)**:
     - `title`: `@NotBlank`, `2–100` characters after trimming
     - `description`: `@NotBlank`, `5–1000` characters after trimming
     - `tags`: `@NotNull`, `@Size(max = 10)` (`0–10` tags), each tag `@NotBlank` and `1–40` characters after trimming
     - `ownerId`: `@NotNull`, `@Positive`
   - **Path & Query Parameters**:
     - `id` and `ownerId` path variables: `@Positive` (`>= 1`)
     - `tag` search query parameter: `@NotBlank`, `@Size(min = 1, max = 40)` (also validated trimmed `1–40` chars in service)
     - `page`: `@Min(0)` (default `0`)
     - `size`: `@Min(1) @Max(100)` (default `10`)

## PATCH Null-Handling

`PATCH /api/profiles/{id}` and `PATCH /api/listings/{id}` use `OrganizerProfilePatchRequest` and `VolunteerShiftPatchRequest`, which track JSON field presence via `<field>Set` flags inside setters:

- **Omitted fields (`<field>Set == false`)**: Preserve the existing persisted value on the entity. Sending an empty JSON object `{}` is a valid no-op and returns `200 OK` with the unchanged resource.
- **Explicit `null` fields (`<field>Set == true` and value is `null`)**: Rejected with `400 Bad Request` (`InvalidRequestException`). Explicit `null` is not allowed for any field in `PATCH`, including `tags: null`.
- **Clearing tags (`tags: []`)**: Passing an empty array `[]` for `tags` clears the existing tag list (`200 OK`).
- **Non-null provided fields**: Trimmed and validated against the same length, email, tag count/length, and positive-ID constraints as `POST`/`PUT`. Updating `email` also checks case-insensitive uniqueness against other profiles (`409 Conflict`), and updating `ownerId` verifies the target profile exists (`404 Not Found`).

## Pagination

All collection endpoints return a `PageResponse` wrapper (`OrganizerProfilePageResponse` or `VolunteerShiftPageResponse`) sorted deterministically by `id` ascending:

- Query parameters: `?page=0&size=10` (defaults: `page=0`, `size=10`; valid ranges: `page >= 0`, `1 <= size <= 100`).
- Response fields:
  - `content`: array of `OrganizerProfileResponse` or `VolunteerShiftResponse`
  - `page`: current zero-based page index
  - `size`: requested page size
  - `totalElements`: total matching records
  - `totalPages`: total pages (`0` when `totalElements == 0`)
  - `first`: `true` on the first page
  - `last`: `true` on the last page (also `true` when empty or out-of-range)

## Exception & Error Handling (`GlobalExceptionHandler`)

All errors return a uniform `ErrorResponse` JSON payload:

```json
{
  "status": 400,
  "message": "Validation failed",
  "path": "/api/profiles",
  "errors": {
    "email": "must be a well-formed email address"
  }
}
```

| Exception / Condition | HTTP Status | `message` | `errors` |
| :--- | :--- | :--- | :--- |
| `OrganizerProfileNotFoundException` | `404 Not Found` | Exception message | `{}` |
| `VolunteerShiftNotFoundException` | `404 Not Found` | Exception message | `{}` |
| `DuplicateOrganizerProfileEmailException` | `409 Conflict` | Exception message | `{}` |
| `InvalidRequestException` | `400 Bad Request` | Exception message | `{}` |
| `MethodArgumentNotValidException` (body `@Valid`) | `400 Bad Request` | `"Validation failed"` | Field/global error map |
| `ConstraintViolationException` / `HandlerMethodValidationException` (path/query params) | `400 Bad Request` | `"Validation failed"` | Parameter error map |
| `HttpMessageNotReadableException` / `MethodArgumentTypeMismatchException` / `MissingServletRequestParameterException` | `400 Bad Request` | Descriptive error message | `{}` |
| `HttpRequestMethodNotSupportedException` | `405 Method Not Allowed` | Framework message | `{}` |
| `HttpMediaTypeNotSupportedException` | `415 Unsupported Media Type` | Framework message | `{}` |
| `NoResourceFoundException` | `404 Not Found` | Framework message | `{}` |
| `Exception` (`catchAll` fallback) | `500 Internal Server Error` | `"Internal server error"` | `{}` (cause logged server-side via SLF4J; never leaked to client) |

---

## API Endpoints

### Organizer Profiles (`/api/profiles`)

| Method | Path | Description | Success Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/profiles` | Create a new organizer profile | `201 Created` |
| `GET` | `/api/profiles?page=0&size=10` | List organizer profiles (paginated) | `200 OK` |
| `GET` | `/api/profiles/{id}` | Get an organizer profile by ID | `200 OK` |
| `PUT` | `/api/profiles/{id}` | Replace all fields of an organizer profile | `200 OK` |
| `PATCH` | `/api/profiles/{id}` | Partially update an organizer profile | `200 OK` |
| `GET` | `/api/profiles/search?tag={tag}&page=0&size=10` | Search profiles by tag (case-insensitive, paginated) | `200 OK` |

#### 1. `POST /api/profiles`
Creates a new organizer profile. Returns `409 Conflict` if `email` already exists (case-insensitive) or `400 Bad Request` on validation failure.

**Request:**
```json
{
  "organizationName": "River Cleanup Collective",
  "email": "river-team@example.test",
  "mission": "Organizes riverside cleanups",
  "tags": ["environment"]
}
```

**Response (`201 Created`):**
```json
{
  "id": 1,
  "organizationName": "River Cleanup Collective",
  "email": "river-team@example.test",
  "mission": "Organizes riverside cleanups",
  "tags": ["environment"]
}
```

#### 2. `GET /api/profiles?page=0&size=10`
Returns a paginated list of organizer profiles.

**Response (`200 OK`):**
```json
{
  "content": [
    {
      "id": 1,
      "organizationName": "River Cleanup Collective",
      "email": "river-team@example.test",
      "mission": "Organizes riverside cleanups",
      "tags": ["environment"]
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

#### 3. `GET /api/profiles/{id}`
Returns a single organizer profile or `404 Not Found` (`400 Bad Request` if `id <= 0` or non-numeric).

**Response (`200 OK`):**
```json
{
  "id": 1,
  "organizationName": "River Cleanup Collective",
  "email": "river-team@example.test",
  "mission": "Organizes riverside cleanups",
  "tags": ["environment"]
}
```

#### 4. `PUT /api/profiles/{id}`
Replaces all editable fields of an existing organizer profile while preserving `id`. Returns `404 Not Found` if missing, or `409 Conflict` if the email belongs to another profile.

**Request:**
```json
{
  "organizationName": "River Cleanup Collective",
  "email": "team@rivercleanup.org",
  "mission": "Restoring urban rivers and educating local volunteers.",
  "tags": ["environment", "conservation", "rivers"]
}
```

**Response (`200 OK`):**
```json
{
  "id": 1,
  "organizationName": "River Cleanup Collective",
  "email": "team@rivercleanup.org",
  "mission": "Restoring urban rivers and educating local volunteers.",
  "tags": ["environment", "conservation", "rivers"]
}
```

#### 5. `PATCH /api/profiles/{id}`
Partially updates an organizer profile. Omitted fields preserve their existing values; explicit `null` values are rejected with `400 Bad Request`; `tags: []` clears tags; `{}` is a valid no-op.

**Request:**
```json
{
  "mission": "Restoring urban rivers, parks, and watersheds year-round."
}
```

**Response (`200 OK`):**
```json
{
  "id": 1,
  "organizationName": "River Cleanup Collective",
  "email": "team@rivercleanup.org",
  "mission": "Restoring urban rivers, parks, and watersheds year-round.",
  "tags": ["environment", "conservation", "rivers"]
}
```

#### 6. `GET /api/profiles/search?tag=EnViRoNmEnT&page=0&size=10`
Case-insensitive, paginated tag search. `tag` must be non-blank and `1–40` characters after trimming (`400 Bad Request` otherwise).

**Response (`200 OK`):**
```json
{
  "content": [
    {
      "id": 1,
      "organizationName": "River Cleanup Collective",
      "email": "team@rivercleanup.org",
      "mission": "Restoring urban rivers, parks, and watersheds year-round.",
      "tags": ["environment", "conservation", "rivers"]
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

---

### Volunteer Shift Listings (`/api/listings`)

| Method | Path | Description | Success Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/listings` | Create a new volunteer shift listing | `201 Created` |
| `GET` | `/api/listings?page=0&size=10` | List volunteer shift listings (paginated) | `200 OK` |
| `GET` | `/api/listings/{id}` | Get a volunteer shift listing by ID | `200 OK` |
| `PUT` | `/api/listings/{id}` | Replace all fields of a volunteer shift listing | `200 OK` |
| `PATCH` | `/api/listings/{id}` | Partially update a volunteer shift listing | `200 OK` |
| `GET` | `/api/listings/search?tag={tag}&page=0&size=10` | Search listings by tag (case-insensitive, paginated) | `200 OK` |
| `GET` | `/api/listings/by-owner/{ownerId}?page=0&size=10` | List shifts owned by an organizer profile (paginated) | `200 OK` |

#### 7. `POST /api/listings`
Creates a new volunteer shift listing. Returns `404 Not Found` if `ownerId` does not reference an existing `OrganizerProfile`.

**Request:**
```json
{
  "title": "Riverside sorting shift",
  "description": "Saturday 09:00 at the east entrance",
  "tags": ["cleanup"],
  "ownerId": 1
}
```

**Response (`201 Created`):**
```json
{
  "id": 1,
  "title": "Riverside sorting shift",
  "description": "Saturday 09:00 at the east entrance",
  "tags": ["cleanup"],
  "ownerId": 1
}
```

#### 8. `GET /api/listings?page=0&size=10`
Returns a paginated list of volunteer shift listings.

**Response (`200 OK`):**
```json
{
  "content": [
    {
      "id": 1,
      "title": "Riverside sorting shift",
      "description": "Saturday 09:00 at the east entrance",
      "tags": ["cleanup"],
      "ownerId": 1
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

#### 9. `GET /api/listings/{id}`
Returns a single volunteer shift listing or `404 Not Found` (`400 Bad Request` if `id <= 0` or non-numeric).

**Response (`200 OK`):**
```json
{
  "id": 1,
  "title": "Riverside sorting shift",
  "description": "Saturday 09:00 at the east entrance",
  "tags": ["cleanup"],
  "ownerId": 1
}
```

#### 10. `PUT /api/listings/{id}`
Replaces all editable fields of a volunteer shift listing while preserving `id`. Returns `404 Not Found` if the shift or `ownerId` does not exist.

**Request:**
```json
{
  "title": "Riverside sorting shift - Morning",
  "description": "Sort collected recyclables, weigh bags, and load recycling bins.",
  "tags": ["cleanup", "sorting", "morning"],
  "ownerId": 1
}
```

**Response (`200 OK`):**
```json
{
  "id": 1,
  "title": "Riverside sorting shift - Morning",
  "description": "Sort collected recyclables, weigh bags, and load recycling bins.",
  "tags": ["cleanup", "sorting", "morning"],
  "ownerId": 1
}
```

#### 11. `PATCH /api/listings/{id}`
Partially updates a volunteer shift listing. Omitted fields preserve their existing values; explicit `null` values are rejected with `400 Bad Request`; `tags: []` clears tags; `{}` is a valid no-op.

**Request:**
```json
{
  "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4."
}
```

**Response (`200 OK`):**
```json
{
  "id": 1,
  "title": "Riverside sorting shift - Morning",
  "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4.",
  "tags": ["cleanup", "sorting", "morning"],
  "ownerId": 1
}
```

#### 12. `GET /api/listings/search?tag=ClEaNuP&page=0&size=10`
Case-insensitive, paginated tag search across volunteer shift listings.

**Response (`200 OK`):**
```json
{
  "content": [
    {
      "id": 1,
      "title": "Riverside sorting shift - Morning",
      "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4.",
      "tags": ["cleanup", "sorting", "morning"],
      "ownerId": 1
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

#### 13. `GET /api/listings/by-owner/{ownerId}?page=0&size=10`
Returns a paginated list of volunteer shift listings belonging to the given organizer profile. Returns `404 Not Found` if `ownerId` does not exist.

**Response (`200 OK`):**
```json
{
  "content": [
    {
      "id": 1,
      "title": "Riverside sorting shift - Morning",
      "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4.",
      "tags": ["cleanup", "sorting", "morning"],
      "ownerId": 1
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 1,
  "totalPages": 1,
  "first": true,
  "last": true
}
```

---

## Running & Testing

### Run the Application
```powershell
.\mvnw.cmd spring-boot:run
```
The server starts on `http://localhost:8080`.

### Run the Test Suite
```powershell
.\mvnw.cmd test
```

### Postman Collection
Import `postman_collection.json` into Postman to test all 13 paginated/CRUD endpoints along with Lab 03 validation, pagination bounds, explicit `null` PATCH rejection, `tags: []` clearing, `{}` no-op, `400`, `404`, `405`, and `409` examples.
