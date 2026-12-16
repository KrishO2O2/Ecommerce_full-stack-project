# Backlog (Out of Scope for Current Phase)

Items discovered during audit/implementation that belong to later phases (to keep each phase strictly scoped):

## Phase 3 — Auth & Security
- Protect `POST/PUT/DELETE /api/v1/products/**` behind `ROLE_ADMIN` and add login/register/refresh-cookie flow.
- Rate-limit login attempts with Bucket4j (`429 Too Many Requests`).
- Clear `input`/dropdown state nicely on outside-click in `Navbar.jsx` and move Add/Update/Delete controls to protected admin views.

## Phase 4 — Cart & Orders
- Sync `Cart.jsx` quantity `+`/`-` back to `AppContext`/`localStorage` and migrate authenticated cart to server-side `/api/v1/cart` with guest cart merge on login.
- Replace temporary `Cart.jsx` `PUT /products/{id}` checkout with transactional `POST /api/v1/orders/checkout` + `Idempotency-Key` + atomic conditional stock decrement.

## Completed from Backlog (Phase 2)
- Replaced broken `data1.sql` with Flyway `V1` + `V2` migrations and `pg_trgm` search indexes.
- Fixed `ProductService.updateProduct` ignoring `id` and made `imageFile` optional on update.
- Fixed `ProductController.getImageByProductId` NPE and moved product images from `@Lob byte[]` into `StorageService` (local disk + S3).
- Unified frontend API calls on `src/axios.jsx` (`/api/v1` via `VITE_API_BASE_URL`), debounced navbar search with `AbortController`, eliminated 1+N image blob fetches via `imageUrl`, fixed `Product.jsx` `removeFromCart(Number(id))`, fixed `UpdateProduct.jsx` lowercase categories, unified `$` currency, replaced external LinkedIn brand link with `/`, and fixed broken `App.css` URL references.
- Removed unused frontend packages (`history`, `react-icons`, `sass` in Phase 1).
