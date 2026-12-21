<p align="center">
  <img src="backend/docs/showcase/assets/lunva-logo.svg" alt="LUNVA — Defined by Elegance" width="100%" />
</p>

<h1 align="center">LUNVA Fashion E-Commerce System</h1>

<p align="center">
  <strong>Full-Stack Luxury Fashion Storefront, Executive Admin Control Center &amp; In-Store Cashier POS</strong><br />
  Java 17 &middot; Spring Boot 3.2 &middot; Spring Security 6 &middot; Spring Data JPA &middot; MySQL 8.0<br />
  Server-rendered Thymeleaf templates with Tailwind CSS and JavaScript
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-171717?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.2.0-171717?style=for-the-badge&logo=springboot&logoColor=B99A75" alt="Spring Boot 3.2" />
  <img src="https://img.shields.io/badge/Spring%20Security-6-171717?style=for-the-badge&logo=springsecurity&logoColor=B99A75" alt="Spring Security 6" />
  <img src="https://img.shields.io/badge/MySQL-8.0-171717?style=for-the-badge&logo=mysql&logoColor=white" alt="MySQL 8.0" />
  <img src="https://img.shields.io/badge/Thymeleaf-3.1-171717?style=for-the-badge&logo=thymeleaf&logoColor=B99A75" alt="Thymeleaf" />
  <img src="https://img.shields.io/badge/Tailwind%20CSS-3-171717?style=for-the-badge&logo=tailwindcss&logoColor=white" alt="Tailwind CSS" />
</p>

<p align="center">
  <a href="#project-overview">Overview</a> &bull;
  <a href="#technology-stack">Tech Stack</a> &bull;
  <a href="#key-features">Features</a> &bull;
  <a href="#payment-system-overview">Payments</a> &bull;
  <a href="#project-architecture">Architecture</a> &bull;
  <a href="#project-gallery">Gallery</a> &bull;
  <a href="#60-second-demonstration">60s Demo</a> &bull;
  <a href="#installation-and-setup">Setup</a> &bull;
  <a href="#testing">Test Results</a>
</p>

---

## Project Overview

**LUNVA Fashion E-Commerce System** is a full-stack omnichannel luxury retail platform designed around real-world fashion operations in Sri Lanka (**LKR**). It unifies three role-isolated web applications on a single transactional MySQL 8.0 database:

1. **Customer Website** — Editorial storefront, MEN & WOMEN collections, colour/size variants, persistent shopping bag, wishlist, islandwide checkout, order tracking, and printable invoices.
2. **Admin Dashboard (`ROLE_ADMIN`)** — Executive settled-revenue analytics, catalog & inventory governance, SHA-256 duplicate-guarded Image Studio, order logistics, and payment verification ledger.
3. **Cashier POS (`ROLE_CASHIER` & `ROLE_ADMIN`)** — Fast in-store billing terminal with barcode/SKU search, shift reconciliation, cash tendering, external bank EDC approval capture, and manager-authorized refunds.

Every online order, POS sale, cancellation, and refund updates product and garment-variant inventory atomically across both channels with a full stock and payment audit trail.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend (`backend/`)** | ![Java 17](https://img.shields.io/badge/Java-17-171717?style=flat-square&logo=openjdk) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.0-171717?style=flat-square&logo=springboot&logoColor=B99A75) ![Spring Security](https://img.shields.io/badge/Spring%20Security-6-171717?style=flat-square&logo=springsecurity&logoColor=B99A75) ![JPA](https://img.shields.io/badge/Spring%20Data%20JPA-Hibernate%206-171717?style=flat-square) ![Maven](https://img.shields.io/badge/Maven-3.9+-171717?style=flat-square&logo=apachemaven) |
| **Frontend (`frontend/`)** | ![Thymeleaf](https://img.shields.io/badge/Thymeleaf-Server%20Templates-171717?style=flat-square&logo=thymeleaf&logoColor=B99A75) ![Tailwind](https://img.shields.io/badge/Tailwind%20CSS-3-171717?style=flat-square&logo=tailwindcss) ![JavaScript](https://img.shields.io/badge/JavaScript-ES6-171717?style=flat-square&logo=javascript&logoColor=F7DF1E) ![Chart.js](https://img.shields.io/badge/Chart.js-Analytics-171717?style=flat-square&logo=chartdotjs) |
| **Database & Migrations** | ![MySQL](https://img.shields.io/badge/MySQL-8.0-171717?style=flat-square&logo=mysql) Versioned SQL migrations (`backend/src/main/resources/db/migration/`) |
| **Testing & Security** | ![JUnit 5](https://img.shields.io/badge/JUnit%205-23%20Tests-2E7D32?style=flat-square&logo=junit5) Mockito, BCrypt password hashing, Cookie CSRF protection, Strict CORS, Zero-echo local secret rotation (`backend/scripts/rotate-local-secrets.ps1`) |

---

## Key Features

### Customer Website
- **Editorial Homepage (`/`)**: 5-slide campaign hero, curated departments, New Arrivals, and Best Sellers with responsive desktop and mobile navigation.
- **Product Details (`/products/{id}`)**: Multi-angle garment photography, interactive colour swatches, XS–XL size selector, real-time stock indicator, Wishlist, Add to Bag, and Buy Now.
- **Shopping Cart & Checkout (`/cart`, `/checkout`)**: Persistent shopping bag, server-verified **LKR** catalog pricing and stock validation, promo code support, islandwide Sri Lankan courier calculation (Colombo vs. Outstation + complimentary delivery over LKR 15,000), order tracking (`/track`), and printable invoices (`/payment/success/{id}`).
- **Customer Profile (`/user/profile`)**: Order history, saved Sri Lankan delivery addresses, and tokenized card vault UI.

### MEN & WOMEN Clothing Collections
- Dedicated **MEN** (`/products?gender=MEN`) and **WOMEN** (`/products?gender=WOMEN`) collection views plus unified browsing across **10 canonical fashion departments** (`/collections`, `/products`).
- Multi-facet filtering by gender, department, size, colour, price range, readiness, and sort order.
- Strict publication gate: draft and `IMAGE_REQUIRED` garments stay hidden from both the storefront and POS until verified studio photography is uploaded.

### Admin Dashboard (`ROLE_ADMIN`)
- **Executive Overview & Analytics (`/admin-dashboard`, `/admin-report.html`)**: Settled revenue KPIs (`PAID` ledger), Daily/Weekly/Monthly Online vs. POS trends, MEN vs. WOMEN collection velocity, low-stock alerts, and CSV/printable reports.
- **Catalog, Inventory & Image Studio (`/admin-events`, `/admin-images`)**: Full product & variant CRUD, draft/publish controls, atomic restock audit log (`StockAuditLog`), and cross-product **SHA-256 duplicate image detection**.
- **Operations & Governance**: Order Logistics & Returns (`/admin-book`, with atomic stock restore on cancellation), Payments & Settlements Ledger (`/admin-pay`), Categories (`/admin-catalog`), Discounts (`/admin-discounts`), Banners (`/admin-banners`), Staff & Customers (`/admin-user`), and Store Settings (`/admin-settings`).

### Cashier POS (`ROLE_CASHIER` & `ROLE_ADMIN`)
- **In-Store Billing Terminal (`/pos`)**: Keyboard-friendly SKU/barcode search, MEN/WOMEN/department filters, variant & size selection, promo codes, cash tendering with automatic change due, external bank EDC approval-code capture, and thermal receipts.
- **Shift & Refund Controls**: Register shift open/close cash-drawer variance tracking, manager-authorized (`ROLE_ADMIN`) discounts and refunds, and real-time atomic stock sync shared directly with online checkout.

---

## Payment System Overview

| Payment Method | Channel | Status | Security & Verification Design |
|---|---|---|---|
| **Cash on Delivery (COD)** | Online Checkout | **Active & Verified** | Server-side LKR calculation, atomic stock reservation, Admin settlement or cancellation with automatic stock release |
| **Direct Bank Transfer** | Online Checkout | **Active & Verified** | Private deposit-slip upload stored outside public web roots and served strictly via ACL-protected `GET /api/payments/receipts/{filename}` (`HTTP 403` for anonymous requests) |
| **POS Cash** | In-Store POS | **Active & Verified** | Tendered/change computation, shift cash-drawer variance tracking, thermal receipt, manager-authorized refund + stock restore |
| **POS Card Terminal (EDC)** | In-Store POS | **Active (External EDC)** | Captures printed bank terminal approval reference; explicitly rejects raw 12–19 digit card PANs |
| **PayHere Hosted Card & Tokenization** | Online Checkout / Profile | **Code-Level Integration (Disabled by Default)** | Server-side MD5 hash signing + server-to-server IPN callback & Preapproval handlers implemented; stays honestly disabled until `PAYHERE_MERCHANT_ID`, `PAYHERE_MERCHANT_SECRET`, and HTTPS `PAYHERE_PUBLIC_BASE_URL` are configured |

- **Zero Raw Card/CVV Storage:** Legacy `card_number`, `cvv`, and `expiry_date` columns were removed non-destructively via [`V2__remove_legacy_card_cvv_columns.sql`](backend/src/main/resources/db/migration/V2__remove_legacy_card_cvv_columns.sql) and are regression-guarded by unit tests. LUNVA **never simulates card approvals**.
- *Honest Scope Note:* PayHere online card checkout and saved-card tokenization have not been tested against a live production PayHere merchant account, and this project has not undergone formal third-party PCI-DSS certification.

---

## Project Architecture

```mermaid
flowchart LR
    subgraph Frontend["frontend/ (Thymeleaf Templates & Static Assets)"]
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
        PH["PayHere Hosted Gateway<br/>(Disabled until merchant<br/>credentials are configured)"]
    end

    C & A & P --> SEC --> CTRL --> SVC --> REPO --> DB
    SVC --> FS
    SVC -. "Signed Checkout / IPN (when configured)" .-> PH
```

### Repository Layout

```text
LUNVA/
├── backend/                          # Java 17 / Spring Boot 3.2 backend & Maven build
│   ├── pom.xml                       # Packages ../frontend/templates & ../frontend/static into JAR
│   ├── database.sql                  # Baseline MySQL 8.0 schema
│   ├── scripts/
│   │   └── rotate-local-secrets.ps1  # Zero-echo local MySQL & BCrypt staff password helper
│   ├── docs/
│   │   ├── DEPLOYMENT.md             # Production hosting, HTTPS & MySQL migration guide
│   │   └── showcase/                 # 9 real screenshots, logo, 60s HD player & LinkedIn kit
│   └── src/
│       ├── main/java/com/lunva/      # config, security, entity, repository, service, controller, dto, exception, validation
│       ├── main/resources/           # application.properties, application-prod.properties, db/migration/
│       └── test/java/com/lunva/      # 23 JUnit 5 & Mockito unit tests
├── frontend/                         # Server-rendered Thymeleaf views & static assets
│   ├── templates/                    # Customer, Admin Dashboard, and Cashier POS HTML views
│   ├── static/                       # CSS, JavaScript, hero imagery, favicon, robots.txt
│   └── README.md                     # Frontend module documentation
├── README.md                         # Project overview, gallery & setup guide
├── SRS_LUNVA_Fashion.docx            # Software Requirements Specification (IEEE 830)
├── .gitignore                        # Excludes build outputs, backups, uploads & secrets
└── .env.example                      # Environment variable template (no real secrets)
```

---

## Project Gallery

*(All 9 screenshots are genuine 1440×900 captures from a live local LUNVA instance using safe test data only — no real customer personal information or credentials shown.)*

### Homepage
![LUNVA Homepage](backend/docs/showcase/screenshots/01-homepage.png)

### MEN & WOMEN Collections
| MEN Collection | WOMEN Collection |
|---|---|
| ![LUNVA MEN Collection](backend/docs/showcase/screenshots/02-men-collection.png) | ![LUNVA WOMEN Collection](backend/docs/showcase/screenshots/03-women-collection.png) |

### Product Details & Shopping Cart
| Product Details | Shopping Cart |
|---|---|
| ![LUNVA Product Details](backend/docs/showcase/screenshots/04-product-detail.png) | ![LUNVA Shopping Cart](backend/docs/showcase/screenshots/05-shopping-cart.png) |

### Checkout & Cashier POS
| Multi-Step Checkout | Cashier POS Terminal (`ROLE_CASHIER`) |
|---|---|
| ![LUNVA Checkout](backend/docs/showcase/screenshots/06-checkout.png) | ![LUNVA Cashier POS](backend/docs/showcase/screenshots/09-cashier-pos.png) |

### Admin Dashboard & Inventory Studio
| Admin Dashboard (`ROLE_ADMIN`) | Admin Catalog & Inventory Studio |
|---|---|
| ![LUNVA Admin Dashboard](backend/docs/showcase/screenshots/07-admin-dashboard.png) | ![LUNVA Admin Inventory](backend/docs/showcase/screenshots/08-admin-inventory.png) |

---

## 60-Second Demonstration

A complete 60-second portfolio walkthrough player (with smooth Ken Burns zoom, crossfade transitions, editorial captions, and a built-in **1-click 1080p `.webm` video exporter**) is included in [`backend/docs/showcase/lunva-60s-showcase.html`](backend/docs/showcase/lunva-60s-showcase.html), paired with the full storyboard and LinkedIn showcase kit in [`backend/docs/showcase/DEMO_VIDEO_PLAN.md`](backend/docs/showcase/DEMO_VIDEO_PLAN.md):

| Window | Showcase Segment | Highlighted Features |
|---|---|---|
| **0–8s** | Introduction & Homepage | Brand reveal, 5-slide campaign hero, curated luxury storefront |
| **8–18s** | MEN & WOMEN Collections | Dedicated gender divisions, 10 departments, multi-facet filters, publication gate |
| **18–28s** | Product, Cart & Checkout | Colour/size variants, live stock, LKR bag totals, COD & ACL-protected Bank Transfer |
| **28–42s** | Admin Dashboard & Inventory | Settled `PAID` revenue KPIs, Online vs. POS trends, 10-department inventory studio, SHA-256 duplicate guard |
| **42–52s** | Cashier POS & Billing | SKU/barcode billing, cash tendering, EDC approval capture, shift variance & manager-authorized refunds |
| **52–60s** | Tech Stack & LUNVA Ending | Java 17 · Spring Boot 3.2 · Spring Security 6 · MySQL 8.0 · 23/23 JUnit tests · GitHub link |

---

## Installation and Setup

### Prerequisites
- **Java 17+** (`java -version`)
- **Apache Maven 3.9+** (`mvn -version`)
- **MySQL 8.0+** running locally

### Clone the repository

```bash
git clone https://github.com/Methum-alwis/LUNVA.git
cd LUNVA
```

### 1. Create the MySQL Database
```sql
CREATE DATABASE IF NOT EXISTS lunva CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```
*(Optional: import `backend/database.sql` for a fresh baseline schema. Spring Boot JPA `ddl-auto=update` and `DataInitializer` automatically synchronize tables, 10 canonical departments, and sample catalog metadata on startup.)*

### 2. Configure Environment Variables

The local default database is `lunva`. `DB_URL` overrides the default. If you already have data in another schema, keep `DB_URL` pointed at it until you have backed it up, restored it into an empty `lunva` schema and verified the records. Changing the connection URL alone does not transfer data.

Never commit `.env` or live secrets to Git. Reference [`.env.example`](.env.example) and set environment variables locally:

```powershell
# PowerShell example for a new local installation
$env:DB_URL="jdbc:mysql://localhost:3306/lunva?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
$env:DB_USERNAME="your_mysql_user"
$env:DB_PASSWORD="your-local-mysql-password"
# Optional on a fresh DB to bootstrap initial BCrypt-hashed staff accounts:
$env:LUNVA_ADMIN_PASSWORD="StrongAdminPassword!1"
$env:LUNVA_CASHIER_PASSWORD="StrongCashierPassword!2"
```

### 3. Build, Test & Run
From the repository root (Maven automatically packages `frontend/templates` and `frontend/static` into the Spring Boot executable JAR):

```bash
mvn -f backend/pom.xml clean verify
java -jar backend/target/lunva-fashion-platform-1.0.0.jar
```

Open **`http://localhost:8080`** (health check: `GET http://localhost:8080/actuator/health`).

- **Frontend Module Guide:** See [frontend/README.md](frontend/README.md).
- **Software Requirements Specification:** See [SRS_LUNVA_Fashion.docx](SRS_LUNVA_Fashion.docx).
- **Rotate Local Secrets Safely:** Run `./backend/scripts/rotate-local-secrets.ps1` locally to rotate MySQL `root@localhost` and seeded BCrypt staff passwords with hidden input.
- **Production Deployment Guide:** See [backend/docs/DEPLOYMENT.md](backend/docs/DEPLOYMENT.md).
- **60-Second Demo & LinkedIn Showcase Kit:** See [backend/docs/showcase/DEMO_VIDEO_PLAN.md](backend/docs/showcase/DEMO_VIDEO_PLAN.md).

---

## Testing

[GitHub Actions](https://github.com/Methum-alwis/LUNVA/actions/workflows/ci.yml) runs the Java 17 build and test suite on pushes to `main` and pull requests targeting `main`.

Run `mvn -f backend/pom.xml clean verify` from the repository root for the automated tests. The table records a previous local run with MySQL 8.0. Browser and payment checks require a running application.

| Verification Suite | Scope | Result |
|---|---|---|
| **Maven Build & Unit Tests (`mvn -f backend/pom.xml clean verify`)** | Packaged 27 Thymeleaf templates + 16 static assets from `frontend/`, compiled 79 Java classes (`javac` 17); executed 23 JUnit 5 tests in `com.lunva.LunvaApplicationTests` | **PASS** — `23/23` passed, `0` failures, `0` errors |
| **Customer Website Navigation & Assets** | `/`, `/products?gender=MEN`, `/products?gender=WOMEN`, `/products/32`, `/cart`, `/checkout`, `/about`, `/contact`, `/track` + all 15 CSS, JS, hero image, SVG, manifest & robots assets | **PASS** — `HTTP 200` on all 9 pages and all 15 static assets, `0` console errors |
| **Admin Dashboard & Cashier POS RBAC** | Admin login + 6 Admin routes (`HTTP 200`); Cashier login + `/pos` + `/api/pos/products` (`HTTP 200`); Cashier blocked from `/admin-dashboard` (`302`) and `/api/reports/dashboard` (`403`) | **PASS** |
| **End-to-End Payments & Inventory Sync** | Cash on Delivery, Bank Transfer (ACL-protected receipt: `403` anon / `200` admin), POS Cash sale + shift variance (`0`) + manager-authorized refund + cross-channel atomic stock deduction & restoration | **PASS** |
| **Payment Security Guard** | `GET /api/saved-cards` returns `payhereConfigured: false`; unconfigured `CARD` checkout rejected (`HTTP 400`); `0` raw PAN/CVV columns in MySQL `payments` | **PASS** |

---

## Future Improvements

- **Verified PayHere Sandbox & Live Testing:** Provision PayHere Sandbox credentials and a public HTTPS URL to validate signed IPN webhooks and Preapproval tokenization end-to-end before live enablement.
- **Automated Flyway Migrations:** Enable Flyway startup execution paired with `spring.jpa.hibernate.ddl-auto=validate` in production.
- **Cloud Object Storage:** Store product photography and encrypted private bank receipts on Amazon S3 or Cloudflare R2 with short-lived pre-signed URLs.
- **CI/CD Pipeline:** Extend the build workflow with automated secret scanning and Playwright end-to-end regression tests.

---

## Project purpose

Maintained as a Software Engineering portfolio project for demonstration and internship review.
