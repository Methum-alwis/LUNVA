# LUNVA — Luxury Fashion E-Commerce, Admin Suite & Cashier POS

**LUNVA — Defined by Elegance** is a full-stack omnichannel luxury fashion retail platform built with **Java 17, Spring Boot 3.2, Spring Security, Spring Data JPA, Thymeleaf, Tailwind CSS, and MySQL 8.0**.

It unifies three role-separated applications — a **Customer Storefront**, an **Admin Atelier Control Center**, and an **In-Store Cashier POS Terminal** — on a single atomic MySQL inventory and order ledger.

---

## Visual Showcase

### Customer Storefront — Editorial Homepage
![LUNVA Editorial Homepage](docs/screenshots/01-homepage.png)

### MEN & WOMEN Collections
| MEN Collection | WOMEN Collection |
|---|---|
| ![LUNVA MEN Collection](docs/screenshots/02-men-collection.png) | ![LUNVA WOMEN Collection](docs/screenshots/03-women-collection.png) |

### Product Detail Page
![LUNVA Product Detail Page](docs/screenshots/04-product-detail.png)

### Admin Control Center & In-Store Cashier POS
| Admin Control Center (`ROLE_ADMIN`) | Cashier POS Terminal (`ROLE_CASHIER`) |
|---|---|
| ![LUNVA Admin Dashboard](docs/screenshots/05-admin-dashboard.png) | ![LUNVA Cashier POS](docs/screenshots/06-cashier-pos.png) |

---

## System Architecture

```mermaid
flowchart LR
    subgraph Clients["Role-Separated Web Interfaces"]
        C["Customer Storefront<br/>(Thymeleaf + Tailwind + JS)"]
        A["Admin Control Center<br/>(ROLE_ADMIN)"]
        P["Cashier POS Terminal<br/>(ROLE_CASHIER / ROLE_ADMIN)"]
    end

    subgraph App["Spring Boot 3.2 Monolith (com.lunva)"]
        SEC["Spring Security Filter Chain<br/>(RBAC · CSRF Cookie Tokens · Strict CORS)"]
        CTRL["MVC & REST Controllers<br/>(Storefront · Checkout · Admin · POS · Payments · Reports · SEO)"]
        SVC["Transactional Services<br/>(Product · Order · Payment · PayHere · POS · Inventory Audit)"]
        REPO["Spring Data JPA Repositories<br/>(Atomic Stock Reservation & Release)"]
    end

    subgraph Storage["Persistence & External Integrations"]
        DB[("MySQL 8.0<br/>Catalog · Variants · Orders ·<br/>Payments · Shifts · Audit Logs")]
        FS[("Local / Volume Storage<br/>/uploads/products (public)<br/>/uploads/receipts (ACL protected)")]
        PH["PayHere Hosted Gateway<br/>(Code-ready · Disabled until<br/>merchant credentials configured)"]
    end

    C & A & P --> SEC --> CTRL --> SVC --> REPO --> DB
    SVC --> FS
    SVC -. "Signed Checkout / IPN (when configured)" .-> PH
```

### Package Structure (`com.lunva`)
- `config` — Startup synchronization, brand/catalog seeding, and cached media handler (`/uploads/products/**` only).
- `security` — Spring Security RBAC (`ROLE_ADMIN`, `ROLE_CASHIER`, `ROLE_CUSTOMER`), `CookieCsrfTokenRepository`, strict origin-based CORS, and DB-backed `UserDetailsService`.
- `entity` — `Product`, `Order`, `Payment`, `PaymentTransaction`, `SavedPaymentMethod`, `GarmentVariant`, `ProductImage`, `Category`, `Coupon`, `CashierShift`, `StockAuditLog`, `DeliverySetting`, `OrderStatusHistory`, `ReturnExchangeRequest`, `StoreBanner`, `User`.
- `repository` — 17 Spring Data JPA repositories including atomic stock reservation/release queries.
- `service` — Catalog, order lifecycle, payment verification, PayHere signing/IPN, tokenized saved cards, POS shifts/sales/refunds, inventory audit logging, and analytics reporting.
- `controller` — Storefront, checkout API, Admin management, Cashier POS, payment/receipt access control, reporting, and SEO (`sitemap.xml`).
- `dto`, `exception`, `validation` — Typed request/response DTOs (zero raw card/CVV fields), centralized exception handling, and input sanitizers.

---

## Key Features

### 1. Customer Storefront & Shopping Experience
- **Editorial Homepage (`/`)**: 5-slide campaign hero, curated departments, New Arrivals, and Best Sellers.
- **MEN & WOMEN Collections (`/products`, `/collections`)**: 10 canonical departments with live search, gender/category/size/colour/price filters, and sorting.
- **Garment Detail Pages (`/products/{id}`)**: Multi-angle imagery, colour variant switcher, real-time stock indicator, Wishlist, Add to Bag, and Buy Now.
- **Sri Lankan Checkout (`/checkout`)**: Authoritative server-side pricing in **LKR**, promo coupon validation, islandwide courier fee calculation (Colombo vs. Outstation + free shipping threshold), and printable order invoices (`/payment/success/{id}`).
- **Order Tracking & Account Portal (`/track`, `/user/profile`)**: Live delivery timeline tracking, saved addresses, and tokenized card management UI.

### 2. Payments & Security Architecture (Honest Scope)
- **Active Out of the Box:**
  - **Cash on Delivery (COD)** with atomic stock reservation and Admin settlement tracking.
  - **Direct Bank Transfer** with private deposit-slip uploads served exclusively through an access-controlled endpoint (`GET /api/payments/receipts/{filename}` — restricted to `ROLE_ADMIN`, order owner, or uploading checkout session).
  - **In-Store POS Cash** (tendered/change calculation + shift cash-drawer variance tracking) and **POS External EDC Card Terminal** (bank terminal approval code capture; rejects raw card numbers).
- **Hosted Card Gateway Integration Status (PayHere):**
  - PayHere Hosted Checkout (server-side MD5 signing + server-to-server IPN callback verification) and PayHere Preapproval saved-card tokenization are implemented at the application layer and **intentionally disabled by default** until valid merchant credentials (`PAYHERE_MERCHANT_ID`, `PAYHERE_MERCHANT_SECRET`) and a public HTTPS `PAYHERE_PUBLIC_BASE_URL` are provided.
  - LUNVA **never simulates card approvals** and **never collects or persists raw card numbers (PAN), expiry dates, or CVVs** (legacy columns removed via [`V2__remove_legacy_card_cvv_columns.sql`](src/main/resources/db/migration/V2__remove_legacy_card_cvv_columns.sql)).
  - *Note: This project has not undergone formal third-party PCI-DSS certification and has not been tested against a live production PayHere merchant account.*

### 3. Admin Control Center (`ROLE_ADMIN`)
- Executive Dashboard (`/admin-dashboard`) and interactive Sales & Payment Analytics (`/admin-report.html`, CSV/PDF export).
- Product, Inventory & Image Studio (`/admin-events`, `/admin-images`) with Draft / `IMAGE_REQUIRED` / Published controls and cross-product SHA-256 duplicate image detection.
- Order Logistics & Returns (`/admin-book`), Payments & Settlements Verification Ledger (`/admin-pay`), Categories (`/admin-catalog`), Promo Discounts (`/admin-discounts`), Banners (`/admin-banners`), Staff/Customers (`/admin-user`), and Store Settings (`/admin-settings`).

### 4. In-Store Cashier POS (`ROLE_CASHIER` & `ROLE_ADMIN`)
- Fast POS Terminal (`/pos`) with SKU/barcode search, MEN/WOMEN/category filters, variant & size selection, coupon application, shift open/close cash reconciliation, thermal receipt generation, and manager-authorized refunds.
- Shared MySQL inventory ledger ensures every online order, POS sale, cancellation, and refund synchronizes product and variant stock atomically across both channels.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 17, Spring Boot 3.2.0, Spring Security 6, Spring Data JPA (Hibernate 6), Bean Validation, Spring Actuator |
| **Frontend** | Thymeleaf, Tailwind CSS, Custom Editorial CSS (`lunva-luxury.css`), Vanilla ES6 JavaScript, Chart.js |
| **Database** | MySQL 8.0 (`utf8mb4`), Versioned SQL Migrations (`src/main/resources/db/migration/`) |
| **Testing & Build** | Maven, JUnit 5, Mockito, Spring Test |
| **Deployment** | Docker (`Dockerfile`, `.dockerignore`), Environment-based prod profile (`application-prod.properties`) |

---

## Local Setup Instructions

### Prerequisites
- **Java 17+** (`java -version`)
- **Maven 3.9+** (`mvn -version`)
- **MySQL 8.0+** running locally

### 1. Create the MySQL Database
```sql
CREATE DATABASE hoteldb CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
*(Optional: import `database.sql` for a fresh minimal schema; Spring Boot JPA `ddl-auto=update` and `DataInitializer` automatically synchronize tables, departments, and sample catalog metadata on first boot.)*

### 2. Configure Environment Variables
Copy `.env.example` as a reference and set your local secrets via environment variables (never commit real secrets or `.env`):

```powershell
# PowerShell example
$env:DB_PASSWORD="your-mysql-password"
# Optional on fresh DB to seed initial staff accounts:
$env:LUNVA_ADMIN_PASSWORD="StrongAdminPassword!"
$env:LUNVA_CASHIER_PASSWORD="StrongCashierPassword!"
```

### 3. Build, Test & Run
```bash
mvn clean verify
java -jar target/lunva-fashion-platform-1.0.0.jar
```
Open **`http://localhost:8080`** (health check: `GET http://localhost:8080/actuator/health`).

For production hosting (Docker, Railway / DigitalOcean, HTTPS, MySQL backup/migration, and PayHere cutover), see **[DEPLOYMENT.md](DEPLOYMENT.md)**.  
To rotate local MySQL and seeded staff (`admin@lunva.lk` / `cashier@lunva.lk`) BCrypt passwords safely without echoing or committing credentials, run `./scripts/rotate-local-secrets.ps1`.  
For a ready-to-record 60-second portfolio walkthrough and LinkedIn post draft, see **[docs/PORTFOLIO_DEMO_SCRIPT.md](docs/PORTFOLIO_DEMO_SCRIPT.md)**.

---

## Verification & Test Results

All checks below were executed directly against the refactored `com.lunva` codebase and live local MySQL 8.0 instance:

| Verification Suite | Scope | Result |
|---|---|---|
| **Maven Build & Unit Tests (`mvn clean verify`)** | 79 main Java classes compiled (`javac` 17); 23 JUnit 5 tests in `com.lunva.LunvaApplicationTests` (security guards, zero raw card/CVV reflection guard, BCrypt staff rotation policy, PayHere signature verification, saved-card tokenization, POS/inventory rules) | **PASS** — `23/23` passed, `0` failures, `0` errors |
| **Headless Chrome Rendering & Console Check (1440×900)** | Homepage, MEN Collection, WOMEN Collection, Product Detail, Admin Dashboard, Cashier POS | **PASS** — `0` console/runtime errors, `0` horizontal overflow |
| **Static & Live Asset Integrity** | 25 live HTML routes, 4 external JS files + 47 inline `<script>` blocks, 33 external storefront images, 13 static CSS/JS assets | **PASS** — `0` JS syntax errors, `0` broken images/assets, `0` Thymeleaf leaks |
| **End-to-End Cash on Delivery (COD)** | Checkout (`POST /api/checkout/place-order`) → cross-channel stock deduction (`17/12 → 16/11`) → printable invoice (`/payment/success/{id}`) → Admin cancel & stock restore (`16/11 → 17/12`) | **PASS** |
| **End-to-End Bank Transfer & Receipt ACL** | Deposit slip upload → anonymous download blocked (`HTTP 403`), Admin & uploader allowed (`HTTP 200`) → order created (`PENDING_VERIFICATION`) → stock deducted & cleanly restored on cancel | **PASS** |
| **End-to-End Cashier POS Cash & Refund** | Shift open → POS Cash sale (`POST /api/pos/sale`) → immediate cross-channel stock deduction visible on storefront & POS → manager-authorized refund & stock restore → shift close (`cashVariance = 0`) | **PASS** |
| **PayHere Disabled Safety Guard** | `GET /api/saved-cards` reports `payhereConfigured: false`; unconfigured `CARD` checkout cleanly rejected (`HTTP 400`) | **PASS** |

---

## License
This repository is maintained for portfolio demonstration and educational showcase purposes.
#   L U N V A  
 