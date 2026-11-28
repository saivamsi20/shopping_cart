# Modern shopping cart

This directory is the new application. The existing JSP/Servlet project remains
the reference implementation and is not changed by this foundation.

## Phase 1 foundation

- `backend/` is one Spring Boot REST application built for Java 27 with Maven.
  It currently
  exposes `/api/health`, Actuator health probes, and an OpenAPI document at
  `/v3/api-docs` (Swagger UI at `/swagger-ui.html`).
- `frontend/` is a React and TypeScript Vite application. Its development server
  proxies `/api` requests to the backend on port 8080.
- `infra/compose.yaml` provides PostgreSQL 18 for local development. Flyway
  creates the application schema; Hibernate validates it at startup.

## Phase 2 database and domain model

The backend uses PostgreSQL through Spring Data JPA. Flyway migrations
`backend/src/main/resources/db/migration/V1__create_core_schema.sql` and
`V2__add_catalog_query_indexes.sql` create the identity, catalog, inventory,
cart, order, payment-record, and back-in-stock tables, including database
constraints and indexes for catalog filtering and sorting. Payment records contain
provider references and outcomes only; card numbers and CVVs are not stored.

Product images are represented by storage keys and metadata in PostgreSQL.
The actual file-storage provider and image delivery are deferred to the catalog
phase. A small placeholder catalog is available only when the `dev` Spring
profile is enabled; it creates no accounts or credentials.

To start with the sample catalog on PowerShell, set the datasource variables
before launching the backend:

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/shopping_cart"
$env:SPRING_DATASOURCE_USERNAME = "shopping_cart_dev"
$env:SPRING_DATASOURCE_PASSWORD = "<the password from modern/infra/.env>"
$env:SPRING_PROFILES_ACTIVE = "dev"
.\modern\backend\mvnw.cmd -f modern/backend/pom.xml spring-boot:run
```

The standard application configuration reads `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME`, and `SPRING_DATASOURCE_PASSWORD`. No MySQL
configuration is included. Tests and CI use a PostgreSQL database; the CI
password is a disposable test-only value.

## Phase 3 identity and access

Registration is available at `POST /api/auth/register`, login at
`POST /api/auth/login`, and logout at `POST /api/auth/logout`. Login uses a
server-side HTTP session. The browser session cookie is HttpOnly and SameSite
Lax; set `SESSION_COOKIE_SECURE=true` when serving over HTTPS. Public
registration always assigns `CUSTOMER`; it does not accept a role from the
request. Admin endpoints under `/api/admin/**` require the `ADMIN` role.

State-changing requests require a CSRF token. First call `GET /api/auth/csrf`,
then send the returned token in the returned header on registration, login,
profile updates, and logout. Fetch a fresh token after login or logout because
those actions rotate or end the session. Read and update the current profile
with `GET` and `PATCH` requests to `/api/users/me`. Registration validates
email, name, and password.
Passwords are stored with Spring Security's delegating password encoder. API errors use
structured problem responses and do not include password hashes.

`APP_CORS_ALLOWED_ORIGIN` controls the single browser origin allowed by CORS and
defaults to `http://localhost:5173`. The `ADMIN` role is seeded in the
database but no administrator account is created or publicly assignable.

## Phase 4 product catalog

The public catalog is available from `GET /api/catalog/categories`,
`GET /api/catalog/products`, and `GET /api/catalog/products/{slug}`. Product
listing supports `q`, `category`, `brand`, `minPrice`, `maxPrice`, repeated
`attribute=name=value` filters, the `name`, `price`, `brand`, or `newest` sort
keys, and page/size pagination (up to 100 products per page). Only active
products in active categories are returned publicly. Draft and archived
products are hidden; archive operations retain product records and references.

Administrators can manage categories and products under `/api/admin/**`.
These routes require the `ADMIN` role on the server and normal CSRF protection.
Product requests use DTOs. Inventory, cart, checkout, and order behavior are
implemented in later phases.

Product images are uploaded only by administrators. The API accepts JPEG, PNG,
and WebP files up to 5 MB, checks file signatures, generates storage keys, and
stores image metadata in PostgreSQL. Files are kept outside the database using
the local filesystem adapter. `PRODUCT_IMAGE_STORAGE_PATH` controls its
directory; the default is `~/.shopping-cart/product-images`. The adapter
prevents storage keys from escaping that directory. For deployments with
multiple application instances, configure durable shared object storage before
serving uploaded images. Development seed image keys are metadata placeholders,
so the frontend displays its built-in artwork fallback until an actual file is
uploaded.

The Vite UI provides a responsive product list and product detail view with
search, category/brand/attribute filters, sorting, pagination, loading/error
states, and an image fallback. Customer cart screens, checkout, and admin screens
remain later work.

## Phase 5 inventory

New products receive an inventory row with zero stock. Existing products are
backfilled by Flyway migration V3. Administrators can read or set stock through
`GET` and `PUT /api/admin/products/{productId}/inventory`; these routes require
the `ADMIN` role, and updates require a CSRF token. Stock cannot be reduced
below already reserved units. Public product list and detail responses expose
an `inStock` flag, not the exact quantity, and the catalog UI displays that
status.

The inventory module provides an internal reservation service for checkout to
use in a later phase. A reservation is atomic across all its product lines,
uses database row locks in product ID order, and lasts 15 minutes by default.
Call `release` after a failed checkout/payment and `consume` after a successful
payment. A background cleanup releases expired reservations every 30 seconds
by default. Configure `INVENTORY_RESERVATION_TTL` and
`INVENTORY_RESERVATION_CLEANUP_INTERVAL` to change those defaults. Checkout
endpoints and payment handling are not part of this phase.

## Phase 6 persistent cart

Authenticated customers can retrieve their cart at `GET /api/cart`, add items
with `POST /api/cart/items`, set a line quantity with
`PUT /api/cart/items/{productId}`, and remove a line with
`DELETE /api/cart/items/{productId}`. The cart is tied to the signed-in account
and persists in PostgreSQL. Add requests increase an existing line; update
requests set its quantity. Quantities are limited to 1 through 999.

The server obtains current product names and prices from the catalog, calculates
line totals, and checks product availability and current unreserved stock when
adding or changing quantities. Cart responses show current stock and indicate
when a previously saved quantity is no longer available. A cart does not reserve
stock; checkout validates and reserves stock again. All state-changing cart
requests require the existing CSRF token. No card or payment data is part of the
cart API.

## Phase 7 checkout and orders

Signed-in customers check out through `POST /api/checkout` with a shipping
address and an `Idempotency-Key` header. Checkout reads product names, SKUs,
prices, and currency from the server, requires one currency per order, and uses
the current cart quantities. Shipping is recorded with a zero charge until a
shipping-rate integration is approved. The API does not accept price, total,
payment-card, or CVV fields.

Each checkout reserves inventory and persists the order, item price snapshots,
and payment outcome in one database transaction. Approved mock payments consume
the reservation, mark the order `CONFIRMED`, and convert the cart. Declined mock
payments release the reservation, mark the order `PAYMENT_FAILED`, and leave the
cart available. Reusing the same idempotency key and shipping address returns
the original order without processing another payment. To retry a failed order,
send a new idempotency key. Reusing a key with a different shipping address
returns a conflict.

The configured `LOCAL_MOCK` payment provider is deterministic and makes no
network calls. `PAYMENT_MOCK_OUTCOME` can be set to `SUCCESS` or `FAILURE` for
local demonstrations; the default is `SUCCESS`. This is not a real payment
integration, and the application never collects or stores card data. Order
history and fulfillment management are available through the APIs; customer and
admin browser screens remain part of Phase 10.

## Phase 8 order history and fulfillment

Customers can page through their own orders with `GET /api/orders` and read an
order with `GET /api/orders/{orderId}`. Admins can list and filter orders and
read order details under `/api/admin/orders`; server-side authorization and
CSRF protection apply. Admin status updates use
`PUT /api/admin/orders/{orderId}/status` and must follow
`CONFIRMED` → `PROCESSING` → `SHIPPED` → `DELIVERED`. Each change updates the
order timestamp and adds an actor and timestamp to its status history. Cancellation
is not exposed until payment refund and inventory-return behavior is implemented.

Order confirmation and shipment events are written to a transactional
notification outbox in the same database transaction as the order change. The
outbox prevents a committed order update from losing its notification event;
Phase 9 adds email delivery, retries, and failure reporting. Delivery does not
run inside the order transaction.

## Requirements

- JDK 27
- Maven Wrapper (downloads Apache Maven 3.10.2 on first use)
- Node.js 24 and npm
- Docker Engine with the Compose plugin

Spring Boot 4.2.0 supports Java 27. The wrapper pins Maven 3.10.2. On first use,
the wrapper needs network access to Maven Central; the Unix script also needs
`curl` or `wget` and `unzip` or `tar`. The frontend uses Node 24, which meets
Vite's supported Node range. The Apache Maven Build Cache extension enables
local task-output caching. Maven's parallel reactor setting is retained; it has
no speed benefit while this is a single Maven module.

## Local development

From the repository root, prepare a local PostgreSQL password and start the
database:

```powershell
Copy-Item modern/infra/.env.example modern/infra/.env
# Edit modern/infra/.env and replace the placeholder password.
docker compose --env-file modern/infra/.env -f modern/infra/compose.yaml up -d
```

Start the backend in another terminal from the repository root:

```powershell
.\modern\backend\mvnw.cmd -f modern/backend/pom.xml spring-boot:run
```

On Unix-like systems, run `sh ./modern/backend/mvnw -f modern/backend/pom.xml spring-boot:run`.

Start the frontend in another terminal:

```powershell
cd modern/frontend
npm install
npm run dev
```

The frontend is served at <http://localhost:5173>. The backend health endpoint
is <http://localhost:8080/api/health>; OpenAPI is available at
<http://localhost:8080/v3/api-docs>.

## Checks

```powershell
.\modern\backend\mvnw.cmd -f modern/backend/pom.xml clean verify
cd modern/frontend
npm install
npm run check
```

The Maven wrapper is also available as `modern/backend/mvnw.cmd` on Windows and
`modern/backend/mvnw` on Unix-like systems. From `modern/backend`, use
`mvnw.cmd clean verify` or `sh ./mvnw clean verify`.

Backend tests connect to PostgreSQL, so keep the local Compose database running
and set the datasource variables in the same shell before running the Maven
verification goal. When using the local development database, also set
`SPRING_PROFILES_ACTIVE=dev` so Flyway can resolve the development catalog seed
migration recorded in that database. CI starts an isolated PostgreSQL service
for the backend job.

The CI workflow runs the Maven verification, frontend checks, and Compose
configuration validation. Commit the generated npm lockfile when package
registry access is available so subsequent installs can use `npm ci` for
reproducible dependency resolution.

## Scope and safety

The API implements identity, catalog, inventory, persistent carts, checkout
with a local mock payment provider, and order history/fulfillment APIs. Email
notifications and customer/admin browser screens are still planned phases. The
application does not collect or store payment card data.
PostgreSQL is the only database configured for the new application. Never
commit `infra/.env`; `.env.example` contains placeholders only.

