# Volunteer Shift Hub

A Spring Boot REST API for managing volunteer organizer profiles and their volunteer shift listings, backed by a file-based H2 database for persistence across restarts.

## Project Overview & Architecture

The application is built with **Spring Boot 3.4.5** and **Java 21** under the root package `edu.sst.volunteershifthub`, following a clean layered architecture:

```
src/main/java/edu/sst/volunteershifthub/
├── VolunteerShiftHubApplication.java   # Spring Boot entry point
├── entity/                             # JPA entities mapped to H2 tables
│   ├── OrganizerProfile.java
│   └── VolunteerShift.java
├── repository/                         # Spring Data JPA repositories & JPQL queries
│   ├── OrganizerProfileRepository.java
│   └── VolunteerShiftRepository.java
├── dto/                                # Request/Response DTOs with Jakarta Bean Validation
│   ├── OrganizerProfileCreateRequest.java
│   ├── OrganizerProfileReplaceRequest.java
│   ├── OrganizerProfilePatchRequest.java
│   ├── OrganizerProfileResponse.java
│   ├── VolunteerShiftCreateRequest.java
│   ├── VolunteerShiftReplaceRequest.java
│   ├── VolunteerShiftPatchRequest.java
│   └── VolunteerShiftResponse.java
├── service/                            # Transactional business logic & validation
│   ├── OrganizerProfileService.java
│   └── VolunteerShiftService.java
└── controller/                         # REST controllers (/api/profiles, /api/listings)
    ├── OrganizerProfileController.java
    └── VolunteerShiftController.java
```

### Layer Responsibilities

- **Entity (`entity`)**: `OrganizerProfile` (`organizer_profiles`) and `VolunteerShift` (`volunteer_shifts`) with `@ElementCollection` tag tables (`organizer_profile_tags`, `volunteer_shift_tags`) and a `@ManyToOne` relationship from `VolunteerShift.owner` to `OrganizerProfile`.
- **Repository (`repository`)**: Extends `JpaRepository` with case-insensitive email lookup (`findByEmailIgnoreCase`), case-insensitive tag search (`findDistinctByTag` using `LOWER(t) = LOWER(:tag)`), and owner lookup (`findByOwner_Id`).
- **DTO (`dto`)**: Separates API contracts from persistence entities using dedicated Create, Replace (`PUT`), Patch (`PATCH`), and Response classes.
- **Service (`service`)**: `@Service` and `@Transactional` components enforcing uniqueness checks (`409 Conflict`), resource existence checks (`404 Not Found`), and `PATCH` partial-update semantics (`400 Bad Request` for blank non-null strings).
- **Controller (`controller`)**: `@RestController` endpoints validating payloads with `@Valid` and returning DTOs (never raw JPA entities).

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

## DTO Design Decisions & Generated ID Protection

1. **No Entity Exposure**: Controllers accept and return DTOs only, preventing accidental exposure of JPA lazy relationships (`owner`, `shifts`), avoiding Jackson recursion issues, and decoupling the external API schema from internal database tables.
2. **Generated ID Protection**: Entity IDs are database-generated (`@GeneratedValue(strategy = GenerationType.IDENTITY)`). None of the request DTOs (`*CreateRequest`, `*ReplaceRequest`, `*PatchRequest`) include an `id` field, so clients cannot inject or overwrite primary keys on `POST`, `PUT`, or `PATCH`. The generated `id` is returned only in `OrganizerProfileResponse` and `VolunteerShiftResponse`.
3. **Validation**: Create and Replace DTOs enforce `@NotBlank`, `@Email`, `@NotNull`, and `List<@NotBlank String>` via `jakarta.validation.constraints.*`.

## PATCH Null-Handling

`PATCH /api/profiles/{id}` and `PATCH /api/listings/{id}` use `OrganizerProfilePatchRequest` and `VolunteerShiftPatchRequest`, where every field is nullable:

- **Omitted or explicit `null` fields**: Preserve the existing persisted value on the entity.
- **Non-null string fields** (`organizationName`, `email`, `mission`, `title`, `description`): Validated in the service layer to ensure they are non-blank (`!value.isBlank()`). Passing an empty or whitespace-only string (e.g., `""` or `"   "`) returns `400 Bad Request`.
- **Non-null `email`** (on `/api/profiles/{id}`): Validated with `@Email` and checked for case-insensitive uniqueness against other profiles (returns `409 Conflict` if another profile already uses that email).
- **Non-null `ownerId`** (on `/api/listings/{id}`): Looks up the referenced `OrganizerProfile` (returns `404 Not Found` if missing).
- **Non-null `tags`**: Replaces the existing tag list (each element must be `@NotBlank`).

---

## API Endpoints

### Organizer Profiles (`/api/profiles`)

| Method | Path | Description | Success Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/profiles` | Create a new organizer profile | `201 Created` |
| `GET` | `/api/profiles` | List all organizer profiles | `200 OK` |
| `GET` | `/api/profiles/{id}` | Get an organizer profile by ID | `200 OK` |
| `PUT` | `/api/profiles/{id}` | Replace all fields of an organizer profile | `200 OK` |
| `PATCH` | `/api/profiles/{id}` | Partially update an organizer profile | `200 OK` |
| `GET` | `/api/profiles/search?tag={tag}` | Search profiles by tag (case-insensitive) | `200 OK` |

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

#### 2. `GET /api/profiles`
Returns all organizer profiles.

**Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "organizationName": "River Cleanup Collective",
    "email": "river-team@example.test",
    "mission": "Organizes riverside cleanups",
    "tags": ["environment"]
  }
]
```

#### 3. `GET /api/profiles/{id}`
Returns a single organizer profile or `404 Not Found`.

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
Partially updates an organizer profile. Omitted or `null` fields preserve their existing values.

**Request:**
```json
{
  "mission": "Restoring urban rivers, parks, and watersheds year-round.",
  "email": null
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

#### 6. `GET /api/profiles/search?tag=EnViRoNmEnT`
Case-insensitive tag search. Returns an empty array `[]` if `tag` is blank or no profiles match.

**Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "organizationName": "River Cleanup Collective",
    "email": "team@rivercleanup.org",
    "mission": "Restoring urban rivers, parks, and watersheds year-round.",
    "tags": ["environment", "conservation", "rivers"]
  }
]
```

---

### Volunteer Shift Listings (`/api/listings`)

| Method | Path | Description | Success Status |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/listings` | Create a new volunteer shift listing | `201 Created` |
| `GET` | `/api/listings` | List all volunteer shift listings | `200 OK` |
| `GET` | `/api/listings/{id}` | Get a volunteer shift listing by ID | `200 OK` |
| `PUT` | `/api/listings/{id}` | Replace all fields of a volunteer shift listing | `200 OK` |
| `PATCH` | `/api/listings/{id}` | Partially update a volunteer shift listing | `200 OK` |
| `GET` | `/api/listings/search?tag={tag}` | Search listings by tag (case-insensitive) | `200 OK` |
| `GET` | `/api/listings/by-owner/{ownerId}` | List all shifts owned by an organizer profile | `200 OK` |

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

#### 8. `GET /api/listings`
Returns all volunteer shift listings.

**Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "title": "Riverside sorting shift",
    "description": "Saturday 09:00 at the east entrance",
    "tags": ["cleanup"],
    "ownerId": 1
  }
]
```

#### 9. `GET /api/listings/{id}`
Returns a single volunteer shift listing or `404 Not Found`.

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
  "tags": ["riverside", "sorting", "morning"],
  "ownerId": 1
}
```

**Response (`200 OK`):**
```json
{
  "id": 1,
  "title": "Riverside sorting shift - Morning",
  "description": "Sort collected recyclables, weigh bags, and load recycling bins.",
  "tags": ["riverside", "sorting", "morning"],
  "ownerId": 1
}
```

#### 11. `PATCH /api/listings/{id}`
Partially updates a volunteer shift listing. Omitted or `null` fields preserve their existing values.

**Request:**
```json
{
  "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4.",
  "title": null
}
```

**Response (`200 OK`):**
```json
{
  "id": 1,
  "title": "Riverside sorting shift - Morning",
  "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4.",
  "tags": ["riverside", "sorting", "morning"],
  "ownerId": 1
}
```

#### 12. `GET /api/listings/search?tag=rIvErSiDe`
Case-insensitive tag search across volunteer shift listings.

**Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "title": "Riverside sorting shift - Morning",
    "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4.",
    "tags": ["riverside", "sorting", "morning"],
    "ownerId": 1
  }
]
```

#### 13. `GET /api/listings/by-owner/{ownerId}`
Returns all volunteer shift listings belonging to the given organizer profile. Returns `404 Not Found` if `ownerId` does not exist.

**Response (`200 OK`):**
```json
[
  {
    "id": 1,
    "title": "Riverside sorting shift - Morning",
    "description": "Sort collected recyclables and coordinate pickup trucks at Pier 4.",
    "tags": ["riverside", "sorting", "morning"],
    "ownerId": 1
  }
]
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
Import `postman_collection.json` into Postman to test all 13 endpoints along with `400`, `404`, `409`, `PATCH` partial-update, and mixed-case tag search examples.
