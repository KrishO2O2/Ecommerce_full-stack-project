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
