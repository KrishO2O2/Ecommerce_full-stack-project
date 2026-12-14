# Backlog (Out of Scope for Current Phase)

Items discovered during Phase 0/1 audit that belong to later phases (to keep each phase strictly scoped):

## Phase 2 — Backend Foundation
- Replace broken `Ecommerce-Backend/src/main/resources/data1.sql` (`desc`, `available`, `quantity` column mismatch) with Flyway schema + seed migrations (`V1`, `V2`).
- Fix `ProductService.updateProduct` ignoring the `id` path parameter and forcing `imageFile` to be re-uploaded on every update.
- Fix `ProductController.getImageByProductId` `NullPointerException` when a product or image does not exist, and move images out of `@Lob byte[]` into `StorageService` (local disk / S3).
- Replace hardcoded `http://localhost:8080/api` calls across `Navbar`, `Home`, `Cart`, `AddProduct`, `UpdateProduct`, and `Product` with the shared `src/axios.jsx` instance using `VITE_API_BASE_URL` and `/api/v1` prefix.
- Fix lowercase category mismatch in `UpdateProduct.jsx` (`"laptop"` vs `"Laptop"` in `Navbar`/`AddProduct`/`Home`).
- Standardize currency display (`₹` vs `$`) across `Home`, `Product`, `Cart`, and `CheckoutPopup`.
- Replace external LinkedIn link on navbar brand `HiTeckKart` with `/` and fix `App.css` broken CSS entities (`&quot;delete-icn.svg&amp;quot;`, `twitter-heart.png`, conflicting `.container` rule).
- Revoke `URL.createObjectURL` blobs on unmount (or switch directly to `product.imageUrl` served by `/api/v1/products/{id}/image`).
- Remove unused frontend packages (`history`, `react-icons`, `sass`) once verified unused across later phases.

## Phase 3 — Auth & Security
- Convert `<a href>` links in `Navbar.jsx` to React Router `<Link>` so in-memory JWT access tokens are preserved during navigation.
- Debounce navbar search input and cancel stale requests via `AbortController`.

## Phase 4 — Cart & Orders
- Fix `Cart.jsx` quantity `+`/`-` not syncing to `AppContext`/`localStorage` (and migrate logged-in cart to server-side `/api/v1/cart`).
- Replace destructive `Cart.jsx` `handleCheckout` (`PUT /api/product/{id}`) with `POST /api/v1/orders/checkout` + `Idempotency-Key`.
- Fix `Product.jsx` `removeFromCart(id)` string vs number mismatch on delete.
