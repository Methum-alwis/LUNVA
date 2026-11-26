# LUNVA Frontend (`frontend/`)

This directory contains all server-rendered **Thymeleaf HTML templates** and **static frontend assets** for the LUNVA Fashion E-Commerce System, spanning three role-separated interfaces:

1. **Customer Storefront** — Editorial homepage, MEN & WOMEN collections, product detail gallery, shopping bag, multi-step LKR checkout, order tracking, and customer account profile.
2. **Admin Dashboard (`ROLE_ADMIN`)** — Executive revenue analytics, catalog & inventory studio, SHA-256 duplicate-guarded Image Studio, order logistics, payment verification ledger, discounts, banners, and store settings.
3. **Cashier POS (`ROLE_CASHIER` & `ROLE_ADMIN`)** — Keyboard-friendly in-store billing terminal with SKU/barcode search, shift cash reconciliation, cash tendering, EDC approval capture, and thermal receipts.

---

## Directory Structure

```text
frontend/
├── templates/                   # 27 Thymeleaf server-side HTML views
│   ├── index.html               # Customer editorial homepage (5-slide hero, departments, arrivals)
│   ├── event_list.html          # MEN / WOMEN collections & 10-department filtered catalog
│   ├── event_details.html       # Product detail page (multi-angle gallery, variants, sizing, wishlist)
│   ├── cart.html                # Shopping bag & Sri Lankan delivery estimator
│   ├── book.html                # Multi-step checkout (COD, Bank Transfer, hosted PayHere guard)
│   ├── pay_select.html          # Payment selection & order lookup
│   ├── pay_card.html            # Hosted settlement reference view (no raw PAN/CVV fields)
│   ├── pay_suc_bill.html        # Printable customer LKR invoice / receipt
│   ├── payment_status.html      # Live server-verified payment status view
│   ├── user_edit.html           # Customer account dashboard (orders, addresses, saved cards UI)
│   ├── login_signup.html        # Authentication & registration portal
│   ├── about.html / contact.html / error.html
│   ├── pos.html                 # In-store Cashier POS terminal
│   ├── admin-*.html             # 11 Admin Control Center pages (dashboard, events, book, pay, images, ...)
│   └── fragments/admin-nav.html # Shared Admin navigation fragment
├── static/                      # Static CSS, JavaScript, hero imagery, icons & SEO files
│   ├── css/
│   │   ├── lunva-luxury.css     # Editorial luxury storefront design system & responsive breakpoints
│   │   └── lunva-dashboard.css  # Executive Admin & Cashier POS layout styles
│   ├── js/
│   │   ├── lunva-animations.js  # Hero campaign motion, mega-menu intent, CSRF fetch interceptor
│   │   ├── lunva-commerce.js    # Shopping bag, wishlist, delivery & checkout client interactions
│   │   ├── lunva-variants.js    # Product colour swatch & multi-angle gallery switcher
│   │   └── lunva-dashboard.js   # Admin/POS search, notifications, CSRF fetch interceptor
│   ├── images/
│   │   ├── hero/slide-1.jpg .. slide-5.jpg
│   │   └── lunva-image-required.svg
│   ├── admin-report.html        # Interactive Chart.js analytics page (ROLE_ADMIN)
│   ├── favicon.svg / manifest.json / robots.txt
└── README.md
```

---

## How Spring Boot Serves `frontend/`

LUNVA uses **native Spring Boot + Thymeleaf packaging** without a separate Node build step. In [`backend/pom.xml`](../backend/pom.xml), Maven `<build><resources>` automatically copies:

- `frontend/templates/**` → `classpath:/templates/`
- `frontend/static/**` → `classpath:/static/`

When you build and run from the repository root:

```bash
mvn -f backend/pom.xml clean verify
java -jar backend/target/lunva-fashion-platform-1.0.0.jar
```

All templates and static assets (`/css/**`, `/js/**`, `/images/**`, `/favicon.svg`, `/robots.txt`) are served directly by Spring Boot at `http://localhost:8080`.
