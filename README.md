# Personal Document Organizer

Spring Boot REST service extended from the midterm project with database-backed Spring Security and OpenAPI documentation. Users create **folders**, store **documents** in them (invoices, contracts, IDs, ...),
organize documents with **tags** and upload the actual **file** for each document.

**Tech:** Java 21, Spring Boot 4.1.2 (Web MVC, Data JPA, Validation, Security), BCrypt, H2 database, springdoc-openapi 3.3.0.

## Running

```bash
./mvnw spring-boot:run
```

The app runs on `http://localhost:8080`. On Windows, use `./mvnw.cmd spring-boot:run`.

## Authentication and Swagger

1. Open `http://localhost:8080/swagger-ui.html`.
2. Execute `POST /api/auth/register` with `{"username":"student","password":"ExamPassword123!"}`. Choose your own credentials; there is no default account.
3. Click **Authorize**, enter the registered username and password, then test protected endpoints.
4. Execute `GET /api/profile` to verify authentication.

Registration stores a BCrypt hash in the `app_users` table in the existing persistent H2 database. Passwords and hashes are never returned by the API. Usernames have 3?50 lowercase letters, digits, dots, underscores or hyphens. Passwords need at least 8 characters and cannot exceed 72 UTF-8 bytes. Duplicate usernames return `409 Conflict`.

| Access | Endpoints |
|--------|-----------|
| Public | GET folder/document/tag endpoints, POST `/api/auth/register`, Swagger UI/OpenAPI, `/upload.html` |
| Authenticated | `/api/profile` and all other `/api/**` operations, including POST, PUT and DELETE |
| Denied | Other routes, including the H2 web console |

`SecurityConfig` overrides the defaults with stateless HTTP Basic authentication, database-backed `DatabaseUserDetailsService`, a BCrypt encoder, and disabled CSRF and form login. Credentials must accompany every protected request. No session is created, so no session logout endpoint is needed: clients log out by removing their Authorization header (Swagger's **Logout** clears its credentials). Use HTTPS when deploying HTTP Basic outside localhost.

All users share the same document collection; the assignment's access policy permits public reads and requires authentication for writes. Per-user document ownership is not implemented. The database console is disabled to prevent bypassing API access controls.

`OpenApiConfig` defines the Basic authentication scheme and marks protected operations. Public operations remain usable without Authorize. Springdoc automatically documents controller methods, request validation and response schemas. See the [springdoc integration documentation](https://springdoc.org/) and [Spring Security HTTP Basic documentation](https://docs.spring.io/spring-security/reference/7.0/servlet/authentication/passwords/basic.html).

| What               | Where                                                                       |
|--------------------|-----------------------------------------------------------------------------|
| Swagger UI | `http://localhost:8080/swagger-ui.html` (public) |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` (public) |
| HTML upload form   | `http://localhost:8080/upload.html`                                         |
| Uploaded files     | `./uploads` folder                                                          |

## Project structure

```
com.documentorganizer
├── config        FileStorageConfig        (@Configuration – creates the upload folder)
├── controller    Folder/Document/TagController (@RestController)
├── service       Folder/Document/Tag/FileStorageService (@Service, @Transactional)
├── repository    Folder/Document/TagRepository (@Repository, extend JpaRepository)
├── entity        Folder, Document, Tag, DocumentType (@Entity)
├── dto           request/response records with validation annotations
└── exception     custom exceptions + GlobalExceptionHandler (@RestControllerAdvice)
```

## Data model

| Entity   | Fields                                                              |
|----------|---------------------------------------------------------------------|
| Folder   | id, name, description, createdAt                                    |
| Document | id, title, description, type, expiryDate, filePath, folder          |
| Tag      | id, name, color                                                     |

Document types: `INVOICE`, `RECEIPT`, `CONTRACT`, `CERTIFICATE`, `IDENTITY`, `OTHER`.

- `Folder` **@OneToMany** `Document` — deleting a folder deletes its documents
- `Document` **@ManyToOne** `Folder`
- `Document` **@ManyToMany** `Tag` (join table `document_tags`)

## API

### Folders

| Method | URL                                          | Description                                    |
|--------|----------------------------------------------|------------------------------------------------|
| POST   | `/api/folders`                               | Create a folder                                |
| GET    | `/api/folders?page=0&size=10&sort=name,asc`  | List folders (paged, newest first by default)  |
| GET    | `/api/folders/{id}`                          | Get one folder                                 |
| PUT    | `/api/folders/{id}`                          | Update a folder                                |
| DELETE | `/api/folders/{id}`                          | Delete a folder and its documents              |
| POST   | `/api/folders/{folderId}/documents`          | Create a document inside a folder              |
| GET    | `/api/folders/{folderId}/documents?type=INVOICE` | Documents of a folder (type is optional)   |

### Documents

| Method | URL                                                | Description                                   |
|--------|----------------------------------------------------|-----------------------------------------------|
| GET    | `/api/documents?page=0&size=10&sort=expiryDate,asc` | List documents (paged and sorted)            |
| GET    | `/api/documents/{id}`                              | Get one document                              |
| PUT    | `/api/documents/{id}`                              | Update a document                             |
| DELETE | `/api/documents/{id}`                              | Delete a document                             |
| GET    | `/api/documents/search?title=passport&type=IDENTITY` | Search by title, optionally by type (paged) |
| GET    | `/api/documents/expiring?days=30`                  | Documents expiring within the next N days (default 30) |
| GET    | `/api/documents/by-tag?name=important`             | Documents that have the given tag             |
| PUT    | `/api/documents/{id}/tags`                         | Assign tags, body `{ "tagIds": [1, 2] }`      |
| POST   | `/api/documents/{id}/file`                         | Upload JSON: `{"filename":"sample.txt","contentBase64":"SGVsbG8="}` |

### Tags

| Method | URL         | Description                |
|--------|-------------|----------------------------|
| POST   | `/api/tags` | Create a tag               |
| GET    | `/api/tags` | List all tags (by name)    |
| GET | `/api/tags/{id}` | Get a tag |
| PUT | `/api/tags/{id}` | Update a tag |
| DELETE | `/api/tags/{id}` | Delete a tag and remove its document associations |

### Example requests

```bash
# Create a folder
curl -u student:ExamPassword123! -X POST localhost:8080/api/folders -H "Content-Type: application/json" \
     -d '{"name": "Personal", "description": "Private papers"}'

# Create a document inside folder 1
curl -u student:ExamPassword123! -X POST localhost:8080/api/folders/1/documents -H "Content-Type: application/json" \
     -d '{"title": "Passport", "description": "Scan of my passport", "type": "IDENTITY", "expiryDate": "2027-06-30"}'

# Create a tag and assign it to document 1
curl -u student:ExamPassword123! -X POST localhost:8080/api/tags -H "Content-Type: application/json" \
     -d '{"name": "important", "color": "#FF5733"}'
curl -u student:ExamPassword123! -X PUT localhost:8080/api/documents/1/tags -H "Content-Type: application/json" -d '{"tagIds": [1]}'

# Upload the file for document 1
curl -u student:ExamPassword123! -X POST localhost:8080/api/documents/1/file \
     -H "Content-Type: application/json" -d '{"filename":"sample.txt","contentBase64":"SGVsbG8="}'

# Documents that expire within the next 365 days
curl "localhost:8080/api/documents/expiring?days=365"
```

### Postman

`postman/Personal-Document-Organizer.postman_collection.json` has 43 requests covering authentication, CRUD, validation, JSON uploads and cleanup. Run the collection in order. It registers a unique database user per run and uses collection-level HTTP Basic credentials. Document/folder/tag records are cleaned up; the registered test user and uploaded file remain in the local database/uploads directory.

- **Postman app:** Import the collection and select **Run**. No file selection is needed for JSON uploads.
- **Postman CLI:** `postman collection run postman/Personal-Document-Organizer.postman_collection.json`

## JSON errors and uploads

Successful API responses use `application/json` (deletions return an empty `204`). Error responses use structured `application/problem+json` with `status`, `title` and `detail`. `GlobalExceptionHandler` handles missing ids, validation, malformed JSON, invalid parameters, unsupported media types and unexpected failures. Validation errors include a field-level `errors` object. Security filters use `RestSecurityHandler` for JSON `401`/`403` responses, and `401` includes the Basic challenge header.

To meet the JSON-only API requirement, file uploads now accept `filename` and Base64 `contentBase64` in JSON instead of multipart form data. The decoded file limit is 10 MiB (`413` for larger files). Empty files, missing fields and invalid Base64 are rejected. The upload page and Postman collection use this same JSON contract.

Invalid input returns `400` with the failing fields:

```json
{ "status": 400, "detail": "Validation failed", "errors": { "name": "Folder name is required" } }
```

## Assignment requirements → implementation

| Requirement                         | Where                                                                 |
|-------------------------------------|-----------------------------------------------------------------------|
| Layered packages + stereotypes      | `controller`, `service`, `repository`, `entity`, `config` packages    |
| Constructor injection only          | Every controller/service receives dependencies through its constructor |
| 3+ entities, 2 relationship types   | `Folder`, `Document`, `Tag` — `@OneToMany`/`@ManyToOne` and `@ManyToMany` |
| 2+ method-name queries              | `DocumentRepository`: `findByTitleContainingIgnoreCase`, `findByTitleContainingIgnoreCaseAndType`, `findByFolderId`, `findByFolderIdAndType` |
| 2+ `@Query` queries                 | `DocumentRepository`: `findExpiringBetween`, `findByTagName`          |
| `@Transactional`                    | All service methods that change data (read methods use `readOnly = true`) |
| HTTP method annotations             | `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping` in controllers |
| `@PathVariable` / `@RequestParam` / `@RequestBody` | e.g. `DocumentController.uploadFile`, `searchDocuments`, `updateDocument` |
| Validation + `@Valid`               | `dto` records (`@NotBlank`, `@NotNull`, `@Size`, `@Pattern`, `@NotEmpty`) and `@Min` on `days` in `DocumentController.getExpiringDocuments` |
| File upload (JSON)       | `DocumentController.uploadFile` → `FileStorageService`; path saved in `Document.filePath`; `upload.html` sends Base64 content as JSON |
| Pagination & sorting                | `Pageable` + `@PageableDefault` on list/search endpoints, `Sort` in `TagService` and `findExpiringBetween` |

## Final assignment requirements

| Requirement | Implementation |
|-------------|----------------|
| JSON REST CRUD | `FolderController`, `DocumentController`, `TagController`; explicit JSON media types |
| Endpoint protection | `SecurityConfig`; public reads/registration/Swagger, authenticated writes/profile |
| REST authentication | Stateless HTTP Basic, no HTML login; CSRF disabled |
| Database credentials | `AppUser`, `UserRepository`, `DatabaseUserDetailsService`, `UserService` |
| Password hashing | `BCryptPasswordEncoder` bean; hashes stored in `app_users.password_hash` |
| Centralized JSON errors | `GlobalExceptionHandler` (`@RestControllerAdvice`) and security filter error handlers |
| Interactive documentation | springdoc starter, `OpenApiConfig`, Swagger **Authorize** for protected calls |

## Tests

Run `./mvnw test` (Windows: `./mvnw.cmd test`) or `mvn test` with Java 21 or newer. Tests use in-memory H2 databases and upload directories under `target`, separate from your local data. The suite covers existing CRUD/search, database authentication, BCrypt hashing, public/protected endpoints, stateless requests without CSRF tokens, JSON errors, tag association cleanup, JSON uploads and the generated OpenAPI document.
