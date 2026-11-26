<p align="center">
  <img src="docs/assets/lunva-logo.svg" alt="LUNVA — Defined by Elegance" width="100%" />
</p>

<h1 align="center">LUNVA — Luxury Fashion E-Commerce, Admin Suite & Cashier POS</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-171717?style=flat-square&logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.2.0-171717?style=flat-square&logo=springboot&logoColor=B99A75" alt="Spring Boot 3.2" />
  <img src="https://img.shields.io/badge/Spring%20Security-6-171717?style=flat-square&logo=springsecurity&logoColor=B99A75" alt="Spring Security 6" />
  <img src="https://img.shields.io/badge/MySQL-8.0-171717?style=flat-square&logo=mysql&logoColor=white" alt="MySQL 8.0" />
  <img src="https://img.shields.io/badge/Tests-23%2F23%20Passing-2E7D32?style=flat-square" alt="23/23 Tests Passing" />
</p>

---

## Project Overview

**LUNVA — Defined by Elegance** is a full-stack omnichannel luxury fashion retail platform engineered with **Java 17, Spring Boot 3.2, Spring Security, Spring Data JPA, Thymeleaf, Tailwind CSS, and MySQL 8.0**.

Rather than building a single storefront in isolation, LUNVA unifies three role-separated applications — a **Customer E-Commerce Website**, an **Admin Control Center (`ROLE_ADMIN`)**, and an **In-Store Cashier POS Terminal (`ROLE_CASHIER`)** — on a single transactional MySQL database with real-time atomic inventory synchronization, server-side price/stock validation, CSRF protection, and access-controlled order receipts.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 17, Spring Boot 3.2.0, Spring Security 6, Spring Data JPA (Hibernate 6), Bean Validation, Spring Actuator |
| **Frontend** | Thymeleaf, Tailwind CSS, Custom Editorial CSS (`lunva-luxury.css`), Vanilla ES6 JavaScript, Chart.js |
| **Database & Migrations** | MySQL 8.0 (`utf8mb4`), Versioned SQL Migrations (`src/main/resources/db/migration/`) |
| **Testing & Build** | Apache Maven, JUnit 5, Mockito, Spring Test |
| **Containerization & Ops** | Docker (`Dockerfile`, `.dockerignore`), Environment-based `prod` profile (`application-prod.properties`), Zero-echo local secret rotation helper (`scripts/rotate-local-secrets.ps1`) |

---

## Key Features

### Customer Website
- **Editorial Storefront (`/`)**: Full-bleed 5-slide campaign hero, curated department highlights, New Arrivals, and Best Sellers with responsive desktop and mobile navigation.
- **Product Details (`/products/{id}`)**: Multi-angle garment gallery, interactive colour variant switcher, XS–XL size selector, live stock badges, Wishlist, Add to Bag, and Buy Now.
- **Shopping Cart & Checkout (`/cart`, `/checkout`)**: Persistent shopping bag, server-side catalog price & stock verification in **LKR**, promo coupon validation, islandwide Sri Lankan courier calculation (Colombo vs. Outstation + complimentary threshold over LKR 15,000), and printable customer invoices (`/payment/success/{id}`).
- **Order Tracking & Account Portal (`/track`, `/user/profile`)**: Live delivery timeline lookup, saved Sri Lankan addresses, and tokenized card vault UI.

### MEN & WOMEN Collections
- Dedicated **MEN** (`/products?gender=MEN`) and **WOMEN** (`/products?gender=WOMEN`) collection views plus unified browsing across **10 canonical fashion departments** (`/collections`, `/products`).
- Multi-facet filtering by gender, department, size, colour, price range, readiness, and sort order.
- Strict publication gate: draft and `IMAGE_REQUIRED` garments are hidden from both the storefront and POS until verified photography is uploaded.

### Admin Dashboard (`ROLE_ADMIN`)
- **Executive Overview & Analytics (`/admin-dashboard`, `/admin-report.html`)**: Live settled revenue KPIs (`PAID` ledger), Daily/Weekly/Monthly Online vs. POS trends, MEN vs. WOMEN collection velocity, low-stock warnings, and CSV/printable reports.
- **Catalog, Inventory & Image Studio (`/admin-events`, `/admin-images`)**: Full product & variant CRUD, publish/draft controls, atomic restock auditing (`StockAuditLog`), and cross-product **SHA-256 duplicate image detection**.
- **Operations & Governance**: Order Logistics & Returns (`/admin-book`, with atomic stock restore on cancellation), Payments & Settlements Verification Ledger (`/admin-pay`), Categories (`/admin-catalog`), Discounts/Coupons (`/admin-discounts`), Banners (`/admin-banners`), Users & Role Management (`/admin-user`), and Store Settings (`/admin-settings`).

### Cashier POS System (`ROLE_CASHIER` & `ROLE_ADMIN`)
- **In-Store Billing Terminal (`/pos`)**: Keyboard-friendly SKU/barcode search, MEN/WOMEN/category filters, variant & size selection, promo code support, cash tendering with automatic change calculation, and thermal receipt modal.
- **Shift & Refund Controls**: Cashier shift open/close cash-drawer reconciliation (`cashVariance` tracking), manager-authorized (`ROLE_ADMIN`) discounts and refunds, and real-time atomic stock synchronization shared immediately with online checkout.

### Secure Payment Architecture
- **Active & Verified Locally:**
  - **Cash on Delivery (COD)** — atomic stock reservation, order tracking, and Admin settlement/cancellation with automatic stock release.
  - **Direct Bank Transfer** — private deposit-slip uploads served strictly through an access-controlled endpoint (`GET /api/payments/receipts/{filename}` restricted to `ROLE_ADMIN`, authenticated order owner, or uploading checkout session; anonymous access returns `HTTP 403`).
  - **In-Store POS Cash & External EDC Card Terminal** — cash tendering/reconciliation and physical bank EDC approval-code capture (explicitly rejects raw 12–19 digit card numbers).
- **Hosted Card Gateway Status (PayHere):**
  - PayHere Hosted Checkout (backend MD5 signature generation + server-to-server IPN webhook verification) and PayHere Preapproval tokenization are implemented in the codebase and **intentionally disabled by default** until valid merchant credentials (`PAYHERE_MERCHANT_ID`, `PAYHERE_MERCHANT_SECRET`) and a public HTTPS `PAYHERE_PUBLIC_BASE_URL` are provided.
  - **Zero Raw Card/CVV Persistence:** Legacy `card_number`, `cvv`, and `expiry_date` columns were removed non-destructively via [`V2__remove_legacy_card_cvv_columns.sql`](src/main/resources/db/migration/V2__remove_legacy_card_cvv_columns.sql) and are regression-guarded by unit tests. LUNVA **never simulates card approvals**.
  - *Honest Scope Disclaimer:* Online PayHere card checkout and saved-card tokenization have **not** been tested against a live production PayHere merchant account and should not be treated as production-certified until verified in PayHere Sandbox/Live with merchant credentials. This project has not undergone formal third-party PCI-DSS certification.

---

## Project Architecture

```mermaid
flowchart LR
    subgraph Clients["Role-Separated Web Interfaces"]
        C["Customer Storefront<br/>(Thymeleaf + Tailwind + ES6 JS)"]
        A["Admin Control Center<br/>(ROLE_ADMIN)"]
        P["Cashier POS Terminal<br/>(ROLE_CASHIER / ROLE_ADMIN)"]
    end

    subgraph App["Spring Boot 3.2 Layered Application (com.lunva)"]
        SEC["Spring Security 6 Filter Chain<br/>(RBAC · CSRF Cookie Tokens · Strict CORS · BCrypt)"]
        CTRL["MVC & REST Controllers<br/>(Storefront · Checkout · Admin · POS · Payments · Reports · SEO)"]
        SVC["Transactional Services<br/>(Product · Order · Payment · PayHere · POS · Reports · Audit)"]
        REPO["17 Spring Data JPA Repositories<br/>(Atomic Stock Reservation & Release)"]
    end

    subgraph Storage["Persistence & External Services"]
        DB[("MySQL 8.0<br/>Products · Variants · Orders ·<br/>Payments · Shifts · Stock Audits")]
        FS[("Media Storage<br/>/uploads/products (public)<br/>/uploads/receipts (ACL protected)")]
        PH["PayHere Hosted Gateway<br/>(Code-level integration · Disabled<br/>until credentials configured)"]
    end

    C & A & P --> SEC --> CTRL --> SVC --> REPO --> DB
    SVC --> FS
    SVC -. "Signed Checkout / IPN (when configured)" .-> PH
```

### Package Layout (`com.lunva`)
- `config` — Startup catalog synchronization, cached public media handler (`/uploads/products/**`), and opt-in BCrypt `StaffPasswordRotationRunner`.
- `security` — Spring Security RBAC (`ROLE_ADMIN`, `ROLE_CASHIER`, `ROLE_CUSTOMER`), `CookieCsrfTokenRepository`, strict origin CORS, and DB-backed `UserDetailsService`.
- `entity` — `Product`, `Order`, `Payment`, `PaymentTransaction`, `SavedPaymentMethod`, `GarmentVariant`, `ProductImage`, `Category`, `Coupon`, `CashierShift`, `StockAuditLog`, `DeliverySetting`, `OrderStatusHistory`, `ReturnExchangeRequest`, `StoreBanner`, `User`.
- `repository` — 17 Spring Data JPA repositories with atomic stock update queries.
- `service` — Business logic for catalog, checkout, payments, PayHere signing/IPN, POS shifts/refunds, inventory audits, and analytics.
- `controller` — Storefront, checkout API, Admin console, Cashier POS, payment/receipt ACL, analytics reports, and SEO (`sitemap.xml`).
- `dto`, `exception`, `validation` — Typed DTOs (zero raw card/CVV fields), centralized exception handling, and input/PAN sanitizers.

---

## Screenshots

*(All screenshots captured at 1440×900 against a live local instance using synthetic test data only — no real customer personal information or credentials shown.)*

### Homepage
![LUNVA Homepage](docs/screenshots/01-homepage.png)

### MEN & WOMEN Collections
| MEN Collection | WOMEN Collection |
|---|---|
| ![LUNVA MEN Collection](docs/screenshots/02-men-collection.png) | ![LUNVA WOMEN Collection](docs/screenshots/03-women-collection.png) |

### Product Details
![LUNVA Product Details](docs/screenshots/04-product-detail.png)

### Shopping Cart & Checkout
| Shopping Cart | Checkout |
|---|---|
| ![LUNVA Shopping Cart](docs/screenshots/05-shopping-cart.png) | ![LUNVA Checkout](docs/screenshots/06-checkout.png) |

### Admin Dashboard & Cashier POS
| Admin Dashboard (`ROLE_ADMIN`) | Cashier POS (`ROLE_CASHIER`) |
|---|---|
| ![LUNVA Admin Dashboard](docs/screenshots/07-admin-dashboard.png) | ![LUNVA Cashier POS](docs/screenshots/08-cashier-pos.png) |

---

## Installation Instructions

### Prerequisites
- **Java 17+** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- **MySQL 8.0+** running locally

### 1. Create the MySQL Database
```sql
CREATE DATABASE hoteldb CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
*(Optional: import `database.sql` for the baseline schema. Spring Boot JPA `ddl-auto=update` and `DataInitializer` synchronize tables, 10 canonical departments, and sample catalog metadata automatically on startup.)*

### 2. Configure Environment Variables
Never commit `.env` or real credentials to Git. Use [`.env.example`](.env.example) as a reference and supply secrets via environment variables:

```powershell
# PowerShell example (local development)
$env:DB_PASSWORD="your-local-mysql-password"
# Optional on a fresh database to bootstrap initial BCrypt-hashed staff accounts:
$env:LUNVA_ADMIN_PASSWORD="StrongAdminPassword!1"
$env:LUNVA_CASHIER_PASSWORD="StrongCashierPassword!2"
```

### 3. Build, Test & Run
```bash
mvn clean verify
java -jar target/lunva-fashion-platform-1.0.0.jar
```
Open **`http://localhost:8080`** (health check: `GET http://localhost:8080/actuator/health`).

- **Rotating Local Credentials Safely:** Run `./scripts/rotate-local-secrets.ps1` locally to rotate MySQL `root@localhost` and seeded BCrypt staff passwords with hidden input and zero Git exposure.
- **Production Deployment Guide:** See [DEPLOYMENT.md](DEPLOYMENT.md) for Docker, managed MySQL, HTTPS, and PayHere Sandbox-to-Live rollout instructions.
- **60-Second Demo & LinkedIn Showcase:** See [docs/PORTFOLIO_DEMO_SCRIPT.md](docs/PORTFOLIO_DEMO_SCRIPT.md).

---

## Testing Results

Every result below was genuinely executed against the current `com.lunva` codebase and local MySQL 8.0 server:

| Verification Suite | Scope | Result |
|---|---|---|
| **Maven Build & Unit Tests (`mvn clean verify`)** | 79 main Java classes compiled (`javac` 17); 23 JUnit 5 tests in `com.lunva.LunvaApplicationTests` (RBAC, zero raw card/CVV reflection guard, BCrypt staff rotation policy, PayHere signature verification, saved-card tokenization, POS manager authorization, SHA-256 duplicate image guard) | **PASS** — `23/23` passed, `0` failures, `0` errors |
| **Headless Chrome Runtime & Layout Audit** | 24 live pages across Desktop (1440×900) and Mobile (390×844) including Homepage, MEN/WOMEN, Product Detail, Cart, Checkout, Admin Dashboard, and Cashier POS | **PASS** — `0` JS console errors, `0` uncaught exceptions, `0` HTTP 4xx/5xx network errors, `0` horizontal overflow |
| **Customer Shopping & COD Flow** | Add to Bag → `/cart` → `/checkout` → `POST /api/checkout/place-order` (`COD`) → atomic cross-channel stock deduction (`17/12 → 16/11`) → printable invoice (`/payment/success/{id}`) → Admin cancel & stock restore (`16/11 → 17/12`) | **PASS** |
| **Bank Transfer & Protected Receipt ACL** | Deposit slip upload → anonymous access blocked (`HTTP 403`), Admin & uploader allowed (`HTTP 200`) → order created (`PENDING_VERIFICATION`) → stock deducted and cleanly restored on cancel | **PASS** |
| **Admin & Cashier RBAC + POS Cash Flow** | Cashier blocked from `/admin-dashboard` (`302`) and `/api/reports/dashboard` (`403`); Shift open → POS Cash sale (`POST /api/pos/sale`) → cross-channel stock deduction → manager-authorized refund & exact restore → shift close (`cashVariance = 0`) | **PASS** |
| **Payment Security Guard** | `GET /api/saved-cards` reports `payhereConfigured: false`; unconfigured `CARD` checkout rejected (`HTTP 400`); 0 raw PAN/CVV columns in MySQL `payments` | **PASS** |

---

## Future Improvements

- **Verified PayHere Sandbox & Live Rollout:** Provision PayHere Sandbox merchant credentials and a public HTTPS domain to run end-to-end signed IPN checkout and Preapproval tokenization tests before any live activation.
- **Automated Flyway Migrations:** Enable Flyway execution at startup to manage versioned migrations (`V1`, `V2`, and future schema evolutions) with `spring.jpa.hibernate.ddl-auto=validate` in production.
- **Cloud Object Storage:** Offload `/uploads/products` and encrypted private `/uploads/receipts` to Amazon S3 or Cloudflare R2 with short-lived pre-signed URLs for multi-instance horizontal scaling.
- **CI/CD & Automated E2E Testing:** Add a GitHub Actions workflow running `mvn clean verify`, static security scanning, and headless Playwright E2E regression tests on every pull request.
- **Docker Compose Local Stack & Caching:** Provide a one-command `docker-compose.yml` (App + MySQL 8) and introduce Redis caching for high-traffic storefront catalog queries and distributed sessions.

---

## License

Maintained as a Software Engineering portfolio project for demonstration and educational review.
