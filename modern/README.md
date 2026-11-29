# Modern shopping cart

This directory is the new application. The existing JSP/Servlet project remains
the reference implementation and is not changed by this foundation.

## Phase 1 foundation

- `backend/` is one Spring Boot REST application built for Java 27 with Maven.
  It currently exposes `/api/health` and Actuator health probes.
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
and pending payment in one database transaction. The provider call occurs after
that transaction commits. A successful local mock consumes the reservation,
marks the order `CONFIRMED`, and converts the cart. A declined mock releases the
reservation, marks the order `PAYMENT_FAILED`, and leaves the cart available.
Reusing the same idempotency key and shipping address returns the original
order. To retry a failed order, send a new idempotency key. Reusing a key with a
different shipping address returns a conflict.

The configured `LOCAL_MOCK` payment provider is deterministic and makes no
network calls. `PAYMENT_MOCK_OUTCOME` can be set to `SUCCESS` or `FAILURE` for
local demonstrations; the default is `SUCCESS`. This is not a real payment
integration, and the application never collects or stores card data. Order
history and fulfillment management are available through the APIs and the
Phase 10 browser screens.

### Razorpay hosted payment links

The `razorpay` profile and the `prod` profile use Razorpay hosted Payment Links
for INR orders. The API converts rupees to paise on the server; client-submitted
amounts are never used. The browser is redirected to Razorpay, and the app
confirms payment only after a signed payment-link callback or a verified
`payment_link.paid` webhook. Webhook signatures are checked against the raw
request body, and Razorpay event IDs are stored to prevent duplicate settlement.
Payment-link creation is outside the database transaction. Pending payments
expire after the inventory reservation, which then releases stock and leaves
the cart available.

Razorpay requires hosted links to remain payable for at least 15 minutes. The
default link lifetime is 20 minutes and the Razorpay profiles reserve inventory
for 30 minutes, leaving time for payment delivery. Do not shorten the inventory
reservation below the payment-link lifetime.

To test with Razorpay Test Mode, configure `RAZORPAY_KEY_ID`,
`RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`, `RAZORPAY_CALLBACK_URL`, and
`APP_PAYMENT_RETURN_URL` in the application process environment, then start the
backend with the `razorpay` Spring profile. Use test credentials only. Configure
the Dashboard webhook event `payment_link.paid` to an HTTPS tunnel or staging
URL ending in `/api/webhooks/razorpay`; the webhook secret must match the
application value. The customer is redirected back through the server callback
and the frontend polls the order status. Razorpay hosted pages ask the customer
to enter their payment details there; this application does not collect or store
card data.

The development seed catalog is INR: Air Fryer ₹5,499, Smart Lamp ₹3,199, and
Wireless Headphones ₹6,999. Updating the repeatable development seed updates
these fixed `DEV-*` products on the next migration run; it does not modify
non-development products.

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
email delivery, retries, and failure reporting are implemented in Phase 9.
Delivery does not run inside the order transaction.

## Phase 9 back-in-stock alerts and email

Signed-in customers can create a back-in-stock alert with
`POST /api/back-in-stock-requests` and a JSON body containing `productId`. The
request uses the signed-in account's email address; clients cannot submit a
different recipient. Alerts are limited to active products with no available
stock. Repeating the request for the same product and account returns the
existing active request. Customers can view or cancel only their own request
with `GET` or `DELETE /api/back-in-stock-requests/{requestId}`. State-changing
calls require the session CSRF token.

Registration, order confirmation, shipment, and back-in-stock emails are
queued in `notification_outbox`. Inventory and order changes commit separately
from SMTP delivery. Delivery is disabled by default; when enabled, configure
`NOTIFICATION_EMAIL_ENABLED=true`, `NOTIFICATION_EMAIL_FROM`,
`SPRING_MAIL_HOST`, and `SPRING_MAIL_PORT`. Optional SMTP authentication uses
`SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, and
`SPRING_MAIL_SMTP_AUTH=true`; `SPRING_MAIL_SMTP_STARTTLS_ENABLE` controls
STARTTLS. SMTP connection, read, and write timeouts are set to five seconds.
When email is enabled without a sender address or SMTP host, the application
fails during startup with a configuration error.

The background worker claims due outbox events in small batches, retries
temporary failures with exponential delays, and marks an event `FAILED` after
the configured `NOTIFICATION_OUTBOX_MAX_ATTEMPTS` (default 8). Administrators
can inspect failures at `GET /api/admin/notifications/failed`; the response
contains event type, attempt count, and a safe error code, but no recipient or
message payload. Delivery is at-least-once: if an SMTP server accepts a message
and the app stops before recording success, a retry can send it again. The
outbox keeps delivery failures from silently reversing successful account,
inventory, or order changes.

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
$dbSettings = Get-Content .\modern\infra\.env -Raw | ConvertFrom-StringData
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:$($dbSettings.POSTGRES_PORT)/$($dbSettings.POSTGRES_DB)"
$env:SPRING_DATASOURCE_USERNAME = $dbSettings.POSTGRES_USER
$env:SPRING_DATASOURCE_PASSWORD = $dbSettings.POSTGRES_PASSWORD
$env:SPRING_PROFILES_ACTIVE = "dev"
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
is <http://localhost:8080/api/health>.

## Checks

```powershell
.\modern\backend\mvnw.cmd -f modern/backend/pom.xml --batch-mode --no-transfer-progress '-Dmaven.build.cache.enabled=false' clean verify
cd modern/frontend
npm install
npm run check
npm audit --audit-level=high
```

The cache is disabled for the verification command so a release check executes
the tests instead of restoring prior test results. The Maven verification runs
the backend unit and PostgreSQL integration tests, packages the application, and
checks Java formatting. Frontend `check` runs ESLint, Prettier, TypeScript, and
the Vite production build. `npm audit` checks the frontend dependency tree
against the npm advisory service. The frontend does not yet have a unit or
browser end-to-end test runner, so customer/admin journeys need manual browser
verification.

For a Maven dependency vulnerability scan, set `NVD_API_KEY` in the local
environment or secret store, then run this from `modern/backend`:

```powershell
.\mvnw.cmd --batch-mode --no-transfer-progress '-DnvdApiKeyEnvironmentVariable=NVD_API_KEY' '-DdataDirectory=target/dependency-check-data' '-DfailBuildOnCVSS=7.0' org.owasp:dependency-check-maven:13.0.0:check
```

The first scan downloads and indexes vulnerability data and may take several
minutes. Do not put the NVD key in the repository or command history.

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
configuration validation, plus the frontend dependency audit. Dependabot is
configured to check Maven, npm, and GitHub Actions dependencies weekly. Keep the
tracked npm lockfile committed for reproducible frontend installs.

## Scope and safety

The API implements identity, catalog, inventory, persistent carts, checkout
with a local mock payment provider, order history/fulfillment, and queued email
notifications. Responsive customer and admin browser screens are available in
the frontend. The application does not collect or store payment card data.
PostgreSQL is the only database configured for the new application. Never
commit `infra/.env`; `.env.example` contains placeholders only.

## Phase 10 customer and admin screens

The browser app at <http://localhost:5173> provides product search, category,
brand and attribute filters, sorting, product details, and stock alerts.
Customers can register or sign in, edit their account profile, keep a persistent
cart, adjust quantities, submit a shipping address, and view order history and
status details. Checkout uses the local mock payment provider described above;
it never asks for card data.

The admin workspace provides product creation and editing, category and
attribute selection, image upload/removal, inventory updates, order status
changes, and a safe report of failed email delivery. The server enforces admin
authorization for every admin API; the browser does not grant access by itself.
An administrator account must be provisioned outside public registration before
those screens can be used.

The frontend sends the session cookie and obtains the current CSRF token for
state-changing requests. Keep the backend and PostgreSQL running as described
under Local development, then start the Vite frontend from `modern/frontend`.

## Release readiness and production deployment

The `prod` Spring profile is a hardened configuration boundary, not a signal
that this sample is ready to deploy. It forces the session cookie's `Secure`
flag and requires explicit datasource, frontend origin, and product-image
storage settings. Notification delivery is enabled by
default in this profile and startup fails when its SMTP host or sender is
missing. Use HTTPS for the frontend and API, a managed PostgreSQL service with
TLS and tested backups, a secret manager for credentials, and durable image
storage. Restrict CORS to the exact HTTPS frontend origin.

The local mock payment provider is deliberately excluded whenever `prod` or
`razorpay` is active. Both profiles require Razorpay credentials and a webhook
secret; none are committed to the repository. This integration has not yet been
verified against the user's Razorpay account. Captured payments whose stock
reservation has expired are marked `REFUND_REQUIRED` / `PAYMENT_REVIEW`; an
operator must reconcile and refund those in the Razorpay Dashboard. Automated
refunds and in-app refund resolution are not implemented, so this revision is
not ready for live customer payments. Do not use live keys until sandbox flows,
webhook delivery, production activation, and operational refund handling have
been verified.

Before a release, verify Razorpay success, failure, timeout, duplicate webhook,
and stock-expiry paths in Test Mode; provision administrator accounts through a
controlled operational process; verify production datasource, SMTP, and webhook
settings; validate migration and backup restore procedures in staging; and run
the uncached Maven verification, frontend checks, dependency audit, and Compose
validation. The repository does not currently include a production deployment
manifest or container image for the API.

