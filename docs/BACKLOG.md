# Backlog (Out of Scope for Current Phase)

Items discovered during audit/implementation that belong to later phases (to keep each phase strictly scoped):

## Phase 5 — Payments (Test Mode)
- Add `PaymentGateway` interface with `StripePaymentGateway` (test mode `stripe-java:34.2.0`) and deterministic `FakePaymentGateway` for zero-key dev/tests.
- Add `POST /api/v1/webhooks/stripe` signature verification and `processed_webhook_events` deduplication table transitioning `PENDING -> PAID`.

## Future Hardening (Deferred Beyond Phase 4)
- Move `LoginRateLimiter` token buckets from in-memory to Redis/distributed storage for multi-instance deployments (and resolve forwarded client IP headers only from trusted proxies).
- Add idempotency-key expiration/archival cleanup if `orders` table grows to multi-million rows in production.

## Completed from Backlog (Phase 4)
- Migrated authenticated cart state to server-side `/api/v1/cart` with guest `localStorage` cart merge on login (`POST /api/v1/cart/merge`, clamped to stock) and synced quantity `+`/`-` cleanly via `AppContext.updateCartQuantity`.
- Replaced temporary client-side `PUT /products/{id}` checkout with transactional `POST /api/v1/orders/checkout` using `Idempotency-Key` (`ADR-013`), deadlock-ordered atomic conditional SQL stock decrement (`ADR-012`), price snapshots in `order_items`, order status lifecycle (`PENDING -> PAID -> SHIPPED -> DELIVERED / CANCELLED`), `/orders` history, `/admin/orders` management, and Testcontainers concurrency integration proof.

## Completed from Backlog (Phase 3)
- Protected `POST/PUT/DELETE /api/v1/products/**` behind `ROLE_ADMIN` with public catalog reads and `/api/v1/auth/**` endpoints (`ADR-008`, `ADR-009`).
- Added in-memory Bucket4j rate limiting (`429 Too Many Requests` + `Retry-After`) on `POST /api/v1/auth/login` (`ADR-011`).
- Moved Add/Update/Delete controls behind `<AdminRoute>` (`/admin/products`, `/add_product`, `/product/update/:id`) and added `Login`, `Register`, `AuthContext`, and Axios single-flight refresh interceptor.

## Completed from Backlog (Phase 2)
- Replaced broken `data1.sql` with Flyway `V1` + `V2` migrations and `pg_trgm` search indexes.
- Fixed `ProductService.updateProduct` ignoring `id` and made `imageFile` optional on update.
- Fixed `ProductController.getImageByProductId` NPE and moved product images from `@Lob byte[]` into `StorageService` (local disk + S3).
- Unified frontend API calls on `src/axios.jsx` (`/api/v1` via `VITE_API_BASE_URL`), debounced navbar search with `AbortController`, eliminated 1+N image blob fetches via `imageUrl`, fixed `Product.jsx` `removeFromCart(Number(id))`, fixed `UpdateProduct.jsx` lowercase categories, unified `$` currency, replaced external LinkedIn brand link with `/`, and fixed broken `App.css` URL references.
- Removed unused frontend packages (`history`, `react-icons`, `sass` in Phase 1).
