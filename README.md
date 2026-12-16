# 🛒 ByteBazaar — Full-Stack E-Commerce Platform

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2.0-brightgreen)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-336791)
![React](https://img.shields.io/badge/React-19.3.1-blue)
![Vite](https://img.shields.io/badge/Vite-8.4.3-646CFF)

**ByteBazaar** is a production-style full-stack **E-Commerce web application** built with **Java 21 / Spring Boot 4.2.0**, **PostgreSQL 17 + Flyway**, and **React 19 + Vite 8**. It features stateless JWT + rotating `HttpOnly` refresh-token authentication, role-based access control, externalized disk/S3 product image storage, persistent cart merging, idempotent transactional checkout, and concurrency-safe inventory updates.

---

## 📑 Table of Contents

- [Project Structure](#-project-structure)
- [Features](#-features)
- [Backend — Spring Boot](#-backend--spring-boot)
- [Frontend — React + Vite](#-frontend--react--vite)
- [Running Locally](#️-running-locally)
- [Architecture Decisions & Docs](#-architecture-decisions--docs)
- [Roadmap](#️-roadmap)
- [License](#-license)

---

## 📁 Project Structure

```
Ecommerce_full-stack-project/
├── Ecommerce-Backend/                 # Spring Boot 4.2 REST API (Java 21)
├── Ecommerce-Frontend/                # React 19 + Vite 8 storefront & admin UI
├── docs/
│   ├── DECISIONS.md                   # Architecture Decision Records (ADR-001 to ADR-015)
│   └── BACKLOG.md                     # Scoped phase backlog & completed milestones
├── docker-compose.dev.yml             # Local PostgreSQL 17 (+ optional MinIO S3 profile)
└── .env.example                       # Environment variable template
```

---

## ✨ Features

- **Product Catalog & Search:** Paginated, sorted, and filtered catalog (`GET /api/v1/products`) with INR (`₹`) pricing, `pg_trgm` GIN substring search, in-stock filter, category pills, and debounced navbar search.
- **Image Storage Abstraction:** Uploaded images validated by magic bytes (JPEG, PNG, WebP up to 5 MB) behind `StorageService` (local disk by default or S3/MinIO-compatible object storage).
- **Authentication & Security:**
  - Registration and login with `BCrypt` (`strength=12`).
  - Short-lived HS256 access JWTs kept **only in React memory** (never `localStorage`), paired with rotating `HttpOnly` `refresh_token` cookies hashed with SHA-256 in PostgreSQL and automatic token-family revocation on reuse detection.
  - Role-based authorization (`USER`, `ADMIN`) via Spring Security + Bucket4j token-bucket rate limiting on `POST /api/v1/auth/login`.
- **Persistent Cart & Guest Merge:** Guest carts stored in `localStorage` automatically merge into the user's PostgreSQL-backed `/api/v1/cart` on login (clamped to available stock).
- **Idempotent Checkout & Atomic Inventory:**
  - `POST /api/v1/orders/checkout` requires an `Idempotency-Key` header with SHA-256 `request_hash` verification to prevent duplicate orders on retries.
  - Lock-ordered (`productId ASC`) atomic conditional SQL `UPDATE` (`stock_quantity >= :qty`) ensures stock never goes negative under concurrent checkouts.
  - Stores itemized name/brand/unit-price snapshots in `order_items` and supports status transitions (`PENDING -> PAID -> SHIPPED -> DELIVERED / CANCELLED`) with atomic stock restoration on cancellation.
- **API Standards & Observability:** Versioned `/api/v1` DTO boundaries, Jakarta Bean Validation, RFC 9457 `ProblemDetail` global error responses, OpenAPI/Swagger UI, and Spring Boot Actuator health probes.
- **Admin & Customer Dashboards:** Protected `/orders` history for customers, `/admin/products` catalog CRUD, and `/admin/orders` status management for admins, plus light/dark theme switching.

---

## 🧩 Backend — Spring Boot

### Tech stack

- **Java 21** & **Spring Boot 4.2.0** (`webmvc`, `data-jpa`, `validation`, `actuator`, `security`, `oauth2-resource-server`, `flyway`)
- **PostgreSQL 17** (`org.postgresql:postgresql`) + **Flyway** migrations (`V1`–`V6`)
- **AWS SDK v2 S3 (`2.60.4`)** for S3 / MinIO storage profile
- **Bucket4j (`8.23.0`)** for login rate limiting
- **SpringDoc OpenAPI (`3.1.1`)** Swagger UI
- **Testcontainers (`2.0.5`)**, **JUnit 5**, **Mockito**, **Spring MockMvc**

### Directory structure

```
Ecommerce-Backend/src/main/
├── java/com/cart/ecom_proj/
│   ├── config/          # Security, JWT, CORS, S3, and OpenAPI configuration
│   ├── controller/      # AuthController, ProductController, CartController, OrderController, AdminOrderController
│   ├── dto/             # Java record request/response & PageResponse DTOs
│   ├── exception/       # GlobalExceptionHandler returning RFC 9457 ProblemDetail
│   ├── model/           # Product, User, Role, RefreshToken, Cart, CartItem, Order, OrderItem
│   ├── repo/            # Spring Data JPA repositories, Specifications & atomic stock queries
│   ├── security/        # JwtService, RefreshTokenService, Bucket4j rate limiter, BootstrapAdminInitializer
│   ├── service/         # AuthService, ProductService, CartService, OrderService
│   └── storage/         # StorageService, LocalStorageService, S3StorageService, ImageValidator
└── resources/
    ├── application.yml
    ├── seed-images/
    └── db/migration/    # Flyway V1–V6 SQL migrations & pg_trgm indexes
```

### API Reference

Interactive Swagger documentation is available at `http://localhost:8080/swagger-ui.html` (`GET /v3/api-docs`).

| Domain | Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- | :--- |
| **Auth** | `POST` | `/api/v1/auth/register` | Public | Register a `USER` account and set `HttpOnly` refresh cookie |
| **Auth** | `POST` | `/api/v1/auth/login` | Rate-limited | Authenticate and issue access JWT + refresh cookie |
| **Auth** | `POST` | `/api/v1/auth/refresh` | Cookie | Rotate refresh cookie and issue a fresh access JWT |
| **Auth** | `POST` | `/api/v1/auth/logout` | Cookie | Revoke refresh token family and clear cookie |
| **Auth** | `GET` | `/api/v1/auth/me` | Authenticated | Return current authenticated user profile |
| **Products** | `GET` | `/api/v1/products` | Public | Paginated, sorted, filtered catalog (`category`, `keyword`, `minPrice`, `maxPrice`, `available`) |
| **Products** | `GET` | `/api/v1/products/{id}` | Public | Get product details by ID |
| **Products** | `GET` | `/api/v1/products/{id}/image` | Public | Stream product image with cache headers |
| **Products** | `POST` | `/api/v1/products` | `ADMIN` | Create product (`multipart/form-data`: `product` JSON + `imageFile`) |
| **Products** | `PUT` | `/api/v1/products/{id}` | `ADMIN` | Update product and optionally replace image |
| **Products** | `DELETE` | `/api/v1/products/{id}` | `ADMIN` | Delete product and non-seed image object |
| **Cart** | `GET` | `/api/v1/cart` | Authenticated | Fetch persistent cart with server-computed totals |
| **Cart** | `POST` | `/api/v1/cart/items` | Authenticated | Add item to cart |
| **Cart** | `PATCH` | `/api/v1/cart/items/{productId}` | Authenticated | Update cart item quantity |
| **Cart** | `DELETE` | `/api/v1/cart/items/{productId}` | Authenticated | Remove item from cart |
| **Cart** | `DELETE` | `/api/v1/cart` | Authenticated | Clear entire cart |
| **Cart** | `POST` | `/api/v1/cart/merge` | Authenticated | Merge guest `localStorage` cart into server cart on login |
| **Orders** | `POST` | `/api/v1/orders/checkout` | Authenticated | Idempotent checkout (`Idempotency-Key` header) with atomic stock decrement |
| **Orders** | `GET` | `/api/v1/orders` | Authenticated | Paginated customer order history |
| **Orders** | `GET` | `/api/v1/orders/{id}` | Authenticated | Get customer order by ID |
| **Orders** | `POST` | `/api/v1/orders/{id}/cancel` | Authenticated | Cancel `PENDING` order and restore product stock |
| **Admin** | `GET` | `/api/v1/admin/orders` | `ADMIN` | List all orders with optional `status` filter |
| **Admin** | `PATCH` | `/api/v1/admin/orders/{id}/status` | `ADMIN` | Transition order status (`CANCELLED` restores stock) |
| **Ops** | `GET` | `/actuator/health` | Public | Liveness & readiness health probes |

---

## 💻 Frontend — React + Vite

### Tech stack

- **React `19.3.1`** & **Vite `8.4.3`** (`@vitejs/plugin-react-swc: 4.3.3`)
- **React Router `7.18.7`**
- **Axios `1.22.0`** (Bearer interceptor + single-flight `401` token refresh retry)
- **Bootstrap `5.3.9`**, **Bootstrap Icons `1.13.2`**, **React-Bootstrap `3.0.0-beta.7`**

### Directory structure

```
Ecommerce-Frontend/src/
├── Context/             # AuthContext.jsx (in-memory JWT/refresh) & Context.jsx (catalog + server/guest cart)
├── components/          # Navbar, Home, Product, Cart, CheckoutPopup, Orders, Login, Register, AdminProducts, AdminOrders, AddProduct, UpdateProduct, ProtectedRoute, AdminRoute
├── hooks/               # useAuth.js
├── utils/               # authTokenStore.js, currency.js, orderStatus.js, problemDetail.js
├── App.jsx
├── App.css
├── axios.jsx
├── index.css
└── main.jsx
```

---

## ▶️ Running Locally

### Prerequisites

- **JDK 21**
- **Node.js >= 20.19**
- **Docker** (for PostgreSQL 17 & Testcontainers)

### 1. Configure environment variables

Copy `.env.example` to `.env` at the repository root and set a random 32+ character `JWT_SECRET` (and optional dev `APP_BOOTSTRAP_ADMIN_*` credentials):

```bash
cp .env.example .env
```

### 2. Start PostgreSQL (Docker Compose)

```bash
docker compose -f docker-compose.dev.yml up -d --wait postgres
```

*(Optional S3/MinIO dev mode: add `--profile s3` and set `APP_STORAGE_TYPE=s3` in `.env`.)*

### 3. Run the backend & tests

```bash
cd Ecommerce-Backend
./mvnw spring-boot:run        # API runs at http://localhost:8080
```

Run the backend test suite (includes Testcontainers concurrency checkout test):

```bash
cd Ecommerce-Backend
./mvnw clean test
```

### 4. Run the frontend & checks

```bash
cd Ecommerce-Frontend
npm install
npm run dev                   # Storefront runs at http://localhost:5173
```

Run frontend lint & production build:

```bash
cd Ecommerce-Frontend
npm run lint && npm run build
```

---

## 🧠 Architecture Decisions & Docs

Detailed design trade-offs (e.g., `StorageService` vs DB `@Lob`, Nimbus JWT vs `jjwt-jackson`, atomic SQL stock decrement vs `@Version` retry, two-query order pagination) are documented in [`docs/DECISIONS.md`](docs/DECISIONS.md) (`ADR-001` through `ADR-015`).

---

## 🗺️ Roadmap

- **Payments (Test Mode):** `PaymentGateway` interface (`StripePaymentGateway` + `FakePaymentGateway`) with signature-verified, idempotent webhook processing *(in progress on `feat/phase-5-payments`)*.
- **Testing & CI:** JaCoCo coverage report, Vitest + React Testing Library frontend tests, Playwright E2E happy path, GitHub Actions CI, Dependabot, and CodeQL.
- **Containers & Deployment:** Multi-stage Dockerfiles, one-command full-stack `docker-compose.yml`, structured JSON logging, and deployment guide.

---

## 📄 License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.
