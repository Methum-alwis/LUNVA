<p align="center">
  <img src="frontend/showcase/lunva-logo.svg" alt="LUNVA — Defined by Elegance" width="100%" />
</p>

<h1 align="center">LUNVA Fashion — E-Commerce, Admin Suite & Cashier POS</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-171717?style=flat-square&logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.2.0-171717?style=flat-square&logo=springboot&logoColor=B99A75" alt="Spring Boot 3.2" />
  <img src="https://img.shields.io/badge/Spring%20Security-6-171717?style=flat-square&logo=springsecurity&logoColor=B99A75" alt="Spring Security 6" />
  <img src="https://img.shields.io/badge/MySQL-8.0-171717?style=flat-square&logo=mysql&logoColor=white" alt="MySQL 8.0" />
  <img src="https://img.shields.io/badge/Tests-23%2F23%20Passing-2E7D32?style=flat-square" alt="23/23 Tests Passing" />
</p>

---

## Project Overview

**LUNVA — Defined by Elegance** is a full-stack omnichannel luxury fashion retail platform engineered with **Java 17, Spring Boot 3.2, Spring Security 6, Spring Data JPA, Thymeleaf, Tailwind CSS, and MySQL 8.0**.

It unifies three role-separated applications — a **Customer Website**, an **Admin Dashboard (`ROLE_ADMIN`)**, and an **In-Store Cashier POS System (`ROLE_CASHIER`)** — on a single transactional MySQL database with atomic cross-channel inventory synchronization, server-side pricing/stock validation, CSRF protection, and access-controlled order receipts.

---

## Repository Structure

```text
LUNVA/
├── backend/                          # Java 17 / Spring Boot 3.2 backend & Maven module
│   ├── pom.xml                       # Packages ../frontend/templates & ../frontend/static into JAR
│   ├── database.sql                  # Baseline MySQL 8.0 schema
│   ├── .env.example                  # Environment variable template (no real secrets)
│   ├── DEPLOYMENT.md                 # Production hosting, HTTPS & MySQL migration guide
│   ├── docs/
│   │   └── PORTFOLIO_DEMO_SCRIPT.md  # 60-second demo script & LinkedIn portfolio kit
│   ├── scripts/
│   │   └── rotate-local-secrets.ps1  # Zero-echo local MySQL & BCrypt staff password helper
│   └── src/
│       ├── main/java/com/lunva/      # config, security, entity, repository, service, controller, dto, exception, validation
│       ├── main/resources/           # application.properties, application-prod.properties, db/migration/
│       └── test/java/com/lunva/      # 23 JUnit 5 & Mockito automated tests
├── frontend/                         # Server-rendered Thymeleaf UI & static luxury assets
│   ├── templates/                    # Customer, Admin Dashboard, and Cashier POS HTML views
│   ├── static/                       # CSS (lunva-luxury.css, lunva-dashboard.css), JS, hero images, robots.txt
│   └── showcase/                     # Portfolio logo & 8 verified application screenshots
└── README.md
```

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend (`backend/`)** | Java 17, Spring Boot 3.2.0, Spring Security 6, Spring Data JPA (Hibernate 6), Bean Validation, Spring Actuator |
| **Frontend (`frontend/`)** | Thymeleaf, Tailwind CSS, Custom Editorial CSS (`lunva-luxury.css`), Vanilla ES6 JavaScript, Chart.js |
| **Database & Migrations** | MySQL 8.0 (`utf8mb4`), Versioned SQL Migrations (`backend/src/main/resources/db/migration/`) |
| **Testing & Build** | Apache Maven (`backend/pom.xml`), JUnit 5, Mockito, Spring Test |
| **Deployment & Ops** | Environment-based `prod` profile (`application-prod.properties`), Zero-echo local secret rotation helper (`backend/scripts/rotate-local-secrets.ps1`) |

---

## Key Features

### Customer Website
- **Editorial Homepage (`/`)**: Full-bleed 5-slide campaign hero, curated department highlights, New Arrivals, and Best Sellers with responsive desktop and mobile navigation.
- **MEN & WOMEN Collections (`/products?gender=MEN`, `/products?gender=WOMEN`, `/collections`)**: Dedicated MEN and WOMEN views across **10 canonical departments** with live search, size, colour, price, and sort filters; draft and `IMAGE_REQUIRED` items remain unpublished.
- **Product Details (`/products/{id}`)**: Multi-angle gallery, interactive colour variant selector, XS–XL sizing, live stock badge, Wishlist, Add to Bag, and Buy Now.
- **Shopping Cart & Checkout (`/cart`, `/checkout`)**: Persistent shopping bag, authoritative server-side **LKR** pricing & stock checks, promo coupons, islandwide Sri Lankan delivery calculator (complimentary over LKR 15,000), order tracking (`/track`), and printable invoices (`/payment/success/{id}`).

### Admin Dashboard (`ROLE_ADMIN`)
- **Executive Overview & Analytics (`/admin-dashboard`, `/admin-report.html`)**: Settled revenue KPIs (`PAID` ledger), Daily/Weekly/Monthly Online vs. POS trends, MEN vs. WOMEN collection velocity, low-stock warnings, and CSV/printable reports.
- **Catalog, Inventory & Image Studio (`/admin-events`, `/admin-images`)**: Product & variant CRUD, draft/publish controls, atomic restock auditing (`StockAuditLog`), and cross-product **SHA-256 duplicate image detection**.
- **Operations & Governance**: Order Logistics & Returns (`/admin-book`, with atomic stock restore on cancellation), Payments & Settlements Ledger (`/admin-pay`), Categories (`/admin-catalog`), Discounts (`/admin-discounts`), Banners (`/admin-banners`), Users & Roles (`/admin-user`), and Store Settings (`/admin-settings`).

### Cashier POS System (`ROLE_CASHIER` & `ROLE_ADMIN`)
- **In-Store Billing Terminal (`/pos`)**: SKU/barcode search, MEN/WOMEN/department filters, variant & size selection, promo codes, cash tendering with automatic change calculation, external bank EDC approval-code capture, and thermal receipts.
- **Shift & Refund Controls**: Cashier shift open/close cash-drawer reconciliation (`cashVariance` tracking), manager-authorized (`ROLE_ADMIN`) discounts and refunds, and real-time atomic stock sync shared immediately with online checkout.

### Secure Payment Architecture
- **Active & Verified Locally:** Cash on Delivery (COD), Direct Bank Transfer (with private deposit-slip uploads served exclusively via ACL-protected `GET /api/payments/receipts/{filename}` — returns `HTTP 403` to anonymous requests), In-Store POS Cash, and External EDC Terminal approval capture.
- **Hosted Card Gateway Status (PayHere):** PayHere Hosted Checkout (server-side MD5 signing + IPN webhook verification) and Preapproval tokenization are implemented at the code level and **intentionally disabled by default** until valid merchant credentials (`PAYHERE_MERCHANT_ID`, `PAYHERE_MERCHANT_SECRET`) and a public HTTPS `PAYHERE_PUBLIC_BASE_URL` are supplied.
- **Zero Raw Card/CVV Storage:** Legacy `card_number`, `cvv`, and `expiry_date` columns were removed non-destructively via [`V2__remove_legacy_card_cvv_columns.sql`](backend/src/main/resources/db/migration/V2__remove_legacy_card_cvv_columns.sql) and regression-guarded by unit tests. LUNVA **never simulates card approvals**.
- *Honest Scope Disclaimer:* Online PayHere card checkout and saved-card tokenization have not been tested against a live production PayHere merchant account and this project has not undergone formal third-party PCI-DSS certification.

---

## Project Architecture

```mermaid
flowchart LR
    subgraph Frontend["frontend/ (Server-Rendered UI & Static Assets)"]
        C["Customer Storefront<br/>(templates/ + static/)"]
        A["Admin Control Center<br/>(ROLE_ADMIN)"]
        P["Cashier POS Terminal<br/>(ROLE_CASHIER / ROLE_ADMIN)"]
    end

    subgraph Backend["backend/ (Spring Boot 3.2 — com.lunva)"]
        SEC["Spring Security 6 Filter Chain<br/>(RBAC · CSRF Cookie Tokens · Strict CORS · BCrypt)"]
        CTRL["MVC & REST Controllers<br/>(Storefront · Checkout · Admin · POS · Payments · Reports · SEO)"]
        SVC["Transactional Services<br/>(Product · Order · Payment · PayHere · POS · Reports · Audit)"]
        REPO["17 Spring Data JPA Repositories<br/>(Atomic Stock Reservation & Release)"]
    end

    subgraph Storage["Persistence & External Services"]
        DB[("MySQL 8.0<br/>Catalog · Variants · Orders ·<br/>Payments · Shifts · Stock Audits")]
        FS[("Media Storage<br/>/uploads/products (public)<br/>/uploads/receipts (ACL protected)")]
        PH["PayHere Hosted Gateway<br/>(Code-level integration · Disabled<br/>until credentials configured)"]
    end

    C & A & P --> SEC --> CTRL --> SVC --> REPO --> DB
    SVC --> FS
    SVC -. "Signed Checkout / IPN (when configured)" .-> PH
```

---

## Screenshots

*(All 8 screenshots captured at 1440×900 against a live local instance using synthetic test data only — no real customer personal information or credentials shown.)*

### Homepage
![LUNVA Homepage](frontend/showcase/01-homepage.png)

### MEN & WOMEN Collections
| MEN Collection | WOMEN Collection |
|---|---|
| ![LUNVA MEN Collection](frontend/showcase/02-men-collection.png) | ![LUNVA WOMEN Collection](frontend/showcase/03-women-collection.png) |

### Product Details
![LUNVA Product Details](frontend/showcase/04-product-detail.png)

### Shopping Cart & Checkout
| Shopping Cart | Checkout |
|---|---|
| ![LUNVA Shopping Cart](frontend/showcase/05-shopping-cart.png) | ![LUNVA Checkout](frontend/showcase/06-checkout.png) |

### Admin Dashboard & Cashier POS
| Admin Dashboard (`ROLE_ADMIN`) | Cashier POS (`ROLE_CASHIER`) |
|---|---|
| ![LUNVA Admin Dashboard](frontend/showcase/07-admin-dashboard.png) | ![LUNVA Cashier POS](frontend/showcase/08-cashier-pos.png) |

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
*(Optional: import `backend/database.sql` for a fresh baseline schema. Spring Boot JPA `ddl-auto=update` and `DataInitializer` automatically synchronize tables, 10 canonical departments, and sample catalog metadata on startup.)*

### 2. Configure Environment Variables
Never commit `.env` or live secrets to Git. See [`backend/.env.example`](backend/.env.example) and set environment variables locally:

```powershell
# PowerShell example
$env:DB_PASSWORD="your-local-mysql-password"
# Optional on a fresh DB to bootstrap initial BCrypt-hashed staff accounts:
$env:LUNVA_ADMIN_PASSWORD="StrongAdminPassword!1"
$env:LUNVA_CASHIER_PASSWORD="StrongCashierPassword!2"
```

### 3. Build, Test & Run
From the repository root (Maven automatically packages `frontend/templates` and `frontend/static` into the Spring Boot JAR):

```bash
mvn -f backend/pom.xml clean verify
java -jar backend/target/lunva-fashion-platform-1.0.0.jar
```
*(Or run `cd backend && mvn clean verify && java -jar target/lunva-fashion-platform-1.0.0.jar`.)*

Open **`http://localhost:8080`** (health check: `GET http://localhost:8080/actuator/health`).

- **Rotate Local Secrets Safely:** Run `./backend/scripts/rotate-local-secrets.ps1` locally to rotate MySQL `root@localhost` and seeded BCrypt staff passwords with masked input.
- **Production Deployment Guide:** See [backend/DEPLOYMENT.md](backend/DEPLOYMENT.md).
- **60-Second Demo & LinkedIn Showcase Kit:** See [backend/docs/PORTFOLIO_DEMO_SCRIPT.md](backend/docs/PORTFOLIO_DEMO_SCRIPT.md).

---

## Testing Information

| Verification Suite | Scope | Result |
|---|---|---|
| **Maven Build & Unit Tests (`mvn -f backend/pom.xml clean verify`)** | 79 main Java classes compiled (`javac` 17), `frontend/templates` + `frontend/static` packaged into Spring Boot JAR; 23 JUnit 5 tests in `com.lunva.LunvaApplicationTests` | **PASS** — `23/23` passed, `0` failures, `0` errors |
| **Customer, Admin & Cashier Live Verification** | Storefront (`/`, `/products?gender=MEN`, `/products?gender=WOMEN`, `/products/32`, `/cart`, `/checkout`), Admin Dashboard (`/admin-dashboard`, `/admin-pay`), Cashier POS (`/pos`), RBAC isolation, and all CSS/JS/image assets | **PASS** — `HTTP 200` on all pages & static assets, `0` console errors |
| **End-to-End Payments & Inventory Sync** | Cash on Delivery, Bank Transfer (protected receipt ACL `403` anon / `200` admin), POS Cash Sale + shift variance (`0`) + manager-authorized refund + cross-channel atomic stock deduction & restoration | **PASS** |
| **Payment Security Guard** | `payhereConfigured: false`, unconfigured `CARD` checkout rejected (`HTTP 400`), `0` raw PAN/CVV columns in MySQL `payments` | **PASS** |

---

## Future Improvements

- **PayHere Sandbox & Live Verification:** Provision PayHere Sandbox merchant credentials and a public HTTPS endpoint for end-to-end signed IPN and Preapproval tokenization testing.
- **Automated Flyway Execution:** Wire Flyway at startup alongside `spring.jpa.hibernate.ddl-auto=validate` in production.
- **Cloud Object Storage:** Move uploaded product photography and private bank receipts to Amazon S3 or Cloudflare R2 with short-lived pre-signed URLs.
- **CI/CD Pipeline:** Add GitHub Actions for `mvn -f backend/pom.xml clean verify`, secret scanning, and automated Playwright E2E regression testing.

---

## License

Maintained as a Software Engineering portfolio project for demonstration and educational review.
