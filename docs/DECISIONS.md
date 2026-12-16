# Architectural Decisions Log

This document records non-obvious technical and architectural decisions made while upgrading `Ecommerce_full-stack-project`, including rationale and rejected alternatives, for interview preparation.

---

## ADR-001: Target Spring Boot 4.2.0 via 3.5.16 While Maintaining Java 21 Target
- **Phase:** Phase 1 (Hygiene + Upgrades)
- **Decision:** Upgrade `spring-boot-starter-parent` in two steps (`3.3.3` -> `3.5.16` -> `4.2.0`) while keeping `<java.version>21</java.version>`.
- **Why:** Stepping through `3.5.16` surfaces Spring Boot 3.x deprecations cleanly before crossing into Spring Boot 4 / Spring Framework 7 / Jakarta EE 11 / Jackson 3. Targeting `4.2.0` provides active OSS support through December 31, 2027 (avoiding `4.0.x` whose OSS support ends December 31, 2026) while keeping Java 21 LTS compatibility.
- **Alternatives Rejected:**
  - *Direct jump `3.3.3` -> `4.2.0`:* Harder to isolate deprecation vs breaking-change failures.
  - *Upgrade to `4.0.x`:* Short OSS support window (ends Dec 2026).
  - *Bump bytecode target to Java 25/26:* Java 21 LTS remains the standard enterprise baseline requested for the project.

## ADR-002: Remove Unused `org.jetbrains:annotations:RELEASE` and Broken Duplicate Getters in `Product`
- **Phase:** Phase 1 (Hygiene + Upgrades)
- **Decision:** Remove the unpinned `org.jetbrains:annotations:RELEASE` dependency and remove the redundant manual getters/setters in `Product` that shadowed Lombok `@Data` (specifically fixing `getImageType(String contentType)`), while preserving the exact JSON contract (`imageType`, `imageName`, `imageDate`, etc.).
- **Why:** Unpinned `RELEASE` versions violate reproducible builds, and `Product` mixed Lombok `@Data` with hand-written getters/setters including an unused-parameter `getImageType(String)` method that caused `ProductService.updateProduct` to invoke a no-op getter instead of a setter.
- **Alternatives Rejected:**
  - *Keep manual getters/setters and drop Lombok:* Requires maintaining boilerplate across upcoming DTOs and entities (or can be revisited if plain Java records/classes are preferred later).

## ADR-003: Standardize Frontend Build on React 19.3.1 + Vite 8.4.3 + ESLint Flat Config
- **Phase:** Phase 1 (Hygiene + Upgrades)
- **Decision:** Upgrade `react`/`react-dom` to `19.3.1`, `vite` to `8.4.3`, `@vitejs/plugin-react-swc` to `4.3.3`, `react-router-dom` conservatively to `7.18.7`, `react-bootstrap` to `3.0.0-beta.7`, and introduce an explicit `eslint.config.js` flat config (ESLint `9.39.5` + `eslint-plugin-react` `7.37.5` + `eslint-plugin-react-hooks` `7.1.1`).
- **Why:** Keeps Bootstrap, Axios, React Router, and Context API intact without rewriting the UI while eliminating React 18 peer conflicts and restoring a working `npm run lint` check.
- **Alternatives Rejected:**
  - *Migrate from `react-router-dom` to `react-router` v8:* Requires rewriting router imports across components immediately; conservative `7.x` keeps existing imports working cleanly.
  - *Stay on `react-bootstrap` 2.x with `--legacy-peer-deps`:* Masks peer dependency incompatibilities with React 19 ref/element internals.

---

## ADR-004: PostgreSQL + Flyway (`ddl-auto=validate`) with `pg_trgm` GIN Indexes
- **Phase:** Phase 2 (Backend Foundation)
- **Decision:** Replace embedded H2 and `ddl-auto=update` with PostgreSQL 17 (via `docker-compose.dev.yml`) and Flyway versioned migrations (`V1`, `V2`), setting `spring.jpa.hibernate.ddl-auto=validate` and adding B-tree indexes (`category`, `brand`, `price`, `(product_available, created_at DESC)`) plus `pg_trgm` GIN indexes on `LOWER(name|description|brand|category)`.
- **Why:** Standard B-tree indexes do not accelerate leading-wildcard `LIKE '%keyword%'` substring queries; PostgreSQL `pg_trgm` trigram GIN indexes optimize case-insensitive keyword search without needing a separate search engine yet. `ddl-auto=validate` guarantees JPA entities never drift from Flyway schemas.
- **Alternatives Rejected:**
  - *Keep `ddl-auto=update`:* Unsafe for production; silently mutates schemas without rollback/audit history.
  - *Full-text `tsvector` only:* Misses partial substring matches (e.g., `"Book"` matching `"MacBook"`).
  - *Elasticsearch / OpenSearch now:* Operational overhead unnecessary at portfolio catalog scale.

## ADR-005: Move Product Images Out of DB `@Lob` Behind `StorageService` (Local + S3)
- **Phase:** Phase 2 (Backend Foundation)
- **Decision:** Replace `@Lob byte[] imageDate` in `products` with `image_key`, `image_name`, `image_type` metadata and a `StorageService` interface implemented by `LocalStorageService` (dev default) and `S3StorageService` (AWS S3 / MinIO via AWS SDK v2), paired with magic-byte file validation (`ImageValidator`).
- **Why:** Storing binary images in SQL rows bloats backups, RAM, and list JSON payloads. Magic-byte validation prevents stored XSS via disguised `text/html` or `image/svg+xml` uploads even if the client spoofs the `Content-Type` header.
- **Alternatives Rejected:**
  - *Keep `@Lob byte[]` in PostgreSQL:* Couples database scaling to static media size and hurts query I/O.
  - *Trust `MultipartFile.getContentType()` or file extension:* Trivially bypassed by attackers.

## ADR-006: DTO Boundaries, RFC 9457 `ProblemDetail`, and `PageResponse<T>`
- **Phase:** Phase 2 (Backend Foundation)
- **Decision:** Introduce Java `record` DTOs (`ProductRequest`, `ProductResponse`, `PageResponse<T>`) with Jakarta Bean Validation, a `@RestControllerAdvice` returning RFC 9457 `ProblemDetail`, and `JpaSpecificationExecutor` with a `sortBy` field whitelist and `size` capped at `50`.
- **Why:** Never exposes JPA entities, prevents mass-assignment or unbounded `findAll()` OOM queries, avoids Spring's unstable `PageImpl` JSON structure warning, and gives clients standardized structured error responses without leaking stack traces or `e.getMessage()`.
- **Alternatives Rejected:**
  - *MapStruct code generator:* Adds compile-time dependency/processor complexity where a direct helper mapping 13 fields is clearer and zero-overhead.
  - *Expose Spring `Page<Product>` directly:* Leaks Spring internals and triggers Spring Data serialization stability warnings.

## ADR-007: Eliminate Frontend `1+N` Image Fetch via `imageUrl` and Normalize Category/Currency
- **Phase:** Phase 2 (Backend Foundation)
- **Decision:** Include `imageUrl` in `ProductResponse` (pointing to `/api/v1/products/{id}/image` with `Cache-Control: max-age=86400`), switch `Home`/`Product`/`Cart`/`UpdateProduct` to render `<img src={product.imageUrl} />` directly, unify frontend API calls on `src/axios.jsx` (`/api/v1`), standardize currency on INR (`en-IN`, `₹`) across all views and seed prices (`V4`), fix `UpdateProduct` lowercase categories, and make `imageFile` optional on `PUT`.
- **Why:** Eliminates `N` redundant Axios blob fetches and `URL.createObjectURL` memory leaks on every catalog load, restores consistent category filtering/editing, and fixes the Phase 0 bug where `PUT /api/product/{id}` ignored `{id}` and broke `imageType`.
- **Alternatives Rejected:**
  - *Continue fetching blobs via Axios:* Necessary only if images required `Authorization` headers; public catalog images benefit from native browser caching and `loading="lazy"`.

## ADR-008: Stateless JWT Authentication via Spring Security OAuth2 Resource Server (Nimbus HS256)
- **Phase:** Phase 3 (Auth)
- **Decision:** Use `spring-boot-starter-oauth2-resource-server` with `NimbusJwtEncoder` and `NimbusJwtDecoder` configured with a symmetric HS256 `SecretKey` (validated to be at least 32 bytes) and stateless `SecurityFilterChain` (`SessionCreationPolicy.STATELESS`).
- **Why:** `spring-boot-starter-oauth2-resource-server` is BOM-managed in Spring Boot 4.2.0 and delegates JWT parsing/signing to Nimbus JOSE + JWT, avoiding Jackson 2 vs Jackson 3 incompatibility issues introduced by libraries such as `jjwt-jackson` on Boot 4. It also integrates natively with Spring Security's `BearerTokenAuthenticationFilter` and `@WebMvcTest` `jwt()` post-processors.
- **Alternatives Rejected:**
  - *`jjwt-jackson`:* Introduces Jackson 2 serialization conflicts or extra exclusion wiring in a Boot 4 / Jackson 3 stack.
  - *Database-backed opaque access tokens:* Requires a database lookup on every authenticated API call instead of cryptographic signature validation.

## ADR-009: In-Memory Access JWT + HttpOnly Rotating Refresh Token Cookie with Reuse Detection
- **Phase:** Phase 3 (Auth)
- **Decision:** Keep the short-lived access JWT solely in module-scoped JavaScript memory (`Ecommerce-Frontend/src/utils/authTokenStore.js`), store the opaque refresh token in an `HttpOnly`, path-scoped (`/api/v1/auth`), configurable `SameSite` (`Lax` by default) cookie, persist only its SHA-256 hash (`token_hash`) and `family_id` in PostgreSQL (`refresh_tokens`), rotate the refresh token on every `POST /api/v1/auth/refresh` call, and revoke the entire `family_id` inside `RefreshTokenService.revokeFamilyInNewTx` (`Propagation.REQUIRES_NEW`) if a previously revoked token is replayed.
- **Why:** Avoiding `localStorage`/`sessionStorage` for access tokens limits XSS token exfiltration, while persisting SHA-256 hashes of rotating opaque refresh tokens gives revocable sessions on logout and automatic blast-radius containment when a stolen refresh token is reused.
- **Alternatives Rejected:**
  - *Storing JWTs in `localStorage`:* Exposed directly to any injected third-party script or XSS vector.
  - *Stateless non-rotated refresh JWTs:* Cannot be revoked individually or per-family on logout or suspected compromise.

## ADR-010: Delegate Security Rejections to `HandlerExceptionResolver` for Uniform RFC 9457 `ProblemDetail`
- **Phase:** Phase 3 (Auth)
- **Decision:** Wire `AuthenticationEntryPoint`, `AccessDeniedHandler`, and `LoginRateLimitFilter` to `@Qualifier("handlerExceptionResolver")` `HandlerExceptionResolver` so security errors are handled centrally by `GlobalExceptionHandler` (`401 Unauthorized`, `403 Forbidden`, `429 Too Many Requests`).
- **Why:** Reuses Spring MVC's `ProblemDetail` serialization, content negotiation, and exception logging instead of duplicating response-writing logic inside servlet filters.
- **Alternatives Rejected:**
  - *Manual `ObjectMapper` response serialization inside filters/handlers:* Splits error formatting across multiple places and risks drifting from the controller exception schema.

## ADR-011: Bucket4j Token-Bucket Rate Limiting on Login and Stateless CSRF Handling
- **Phase:** Phase 3 (Auth)
- **Decision:** Apply an in-memory Bucket4j (`bucket4j_jdk17-core` `8.23.0`) token bucket keyed by `request.getRemoteAddr()` inside `LoginRateLimitFilter` for `POST /api/v1/auth/login` (returning `429` + `Retry-After`), and disable CSRF for the stateless API (`csrf(AbstractHttpConfigurer::disable)`) while scoping the `refresh_token` cookie to `/api/v1/auth` with `SameSite=Lax` and CORS restricted to `app.cors.allowed-origins`.
- **Why:** Prevents unbounded brute-force login attempts on the single-instance backend without requiring external Redis infrastructure in Phase 3, while `Bearer` header auth for resource endpoints is immune to browser-attached cookie CSRF.
- **Alternatives Rejected:**
  - *Redis-backed distributed rate limiting in Phase 3:* Deferred to multi-instance deployment in `docs/BACKLOG.md` to keep local dev topology minimal (`PostgreSQL` + backend + frontend).
  - *Username-only account lockout:* Allows distributed password spraying across many accounts and enables denial-of-service lockouts of legitimate users.
