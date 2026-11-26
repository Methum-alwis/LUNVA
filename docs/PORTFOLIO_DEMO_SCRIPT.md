# LUNVA Fashion — GitHub Metadata, 60-Second Demo Script & LinkedIn Portfolio Kit

---

## 1. GitHub Repository Metadata (Ready to Paste in Repo Settings)

### Repository Description (207 characters)
> Full-stack luxury fashion e-commerce platform, Admin Control Center & Cashier POS built with Java 17, Spring Boot 3.2, Spring Security, Thymeleaf & MySQL 8 — featuring atomic omnichannel inventory sync.

### Recommended GitHub Topics
`java` · `java17` · `spring-boot` · `spring-security` · `spring-data-jpa` · `mysql` · `thymeleaf` · `tailwindcss` · `ecommerce` · `pos-system` · `fullstack` · `portfolio-project`

---

## 2. LinkedIn Project Description (For LinkedIn Profile → *Projects* Section)

**Project Name:** LUNVA — Omnichannel Luxury Fashion E-Commerce, Admin Suite & Cashier POS  
**Repository URL:** `https://github.com/Methum-alwis/LUNVA`  
**Skills:** Java · Spring Boot · Spring Security · MySQL · Spring Data JPA · Thymeleaf · REST APIs · Tailwind CSS · Docker · JUnit

**Description (Copy & Paste):**
> Engineered a full-stack luxury fashion retail platform in Java 17, Spring Boot 3.2, Spring Security 6, Thymeleaf, and MySQL 8.0 unifying three role-isolated web applications on a single transactional inventory ledger:
>
> • **Customer Storefront:** Editorial homepage, MEN/WOMEN collections across 10 departments, colour/size variants, persistent shopping bag, wishlist, server-verified LKR checkout (Cash on Delivery & Direct Bank Transfer), islandwide delivery calculation, and live order tracking.  
> • **Admin Control Center (`ROLE_ADMIN`):** Executive settled-revenue KPIs, Daily/Weekly/Monthly analytics, order logistics with atomic stock restoration on cancellation, payment verification ledger, and an Image Studio with SHA-256 duplicate detection.  
> • **Cashier POS Terminal (`ROLE_CASHIER`):** SKU/barcode search, cash tendering, external EDC terminal approval capture, shift cash-drawer reconciliation, thermal receipts, and manager-authorized refunds synchronized atomically with online stock.  
> • **Security & Quality:** Eliminated raw card/CVV storage via versioned SQL migration (`V2`), implemented CSRF cookie protection, BCrypt password hashing + zero-echo rotation tooling, access-controlled private receipt downloads (`HTTP 403` to unauthorized users), and verified 23/23 JUnit 5 tests (`mvn clean verify`) plus live end-to-end workflows. *(PayHere online card integration is implemented at the code level and kept disabled until verified merchant credentials are configured.)*

---

## 3. LinkedIn Showcase Post Draft

> **Building an Omnichannel Fashion E-Commerce, Admin Suite & Cashier POS with Spring Boot 3.2 + MySQL 8**
>
> As part of my Software Engineering portfolio, I designed and built **LUNVA** — a full-stack luxury fashion platform that brings together an online storefront, an executive Admin dashboard, and an in-store Cashier POS terminal backed by one atomic MySQL inventory ledger.
>
> **What I Built:**
> 1. **Customer Storefront (`/`, `/products`, `/cart`, `/checkout`)** — MEN & WOMEN editorial collections, multi-angle garment variants, server-verified LKR checkout, Sri Lankan delivery calculation, wishlist, and printable invoices.
> 2. **In-Store Cashier POS (`/pos`)** — Role-isolated (`ROLE_CASHIER`) terminal with SKU/barcode search, shift opening/closing cash variance tracking, cash tendering, EDC approval capture, and manager-authorized refunds.
> 3. **Admin Control Center (`/admin-dashboard`)** — Settled-revenue analytics, order logistics, payment verification ledger, coupon management, and a Product Image Studio with SHA-256 duplicate image detection.
>
> **Key Engineering & Security Highlights:**
> - **Zero Raw Card/CVV Storage:** Migrated legacy payment columns non-destructively (`V2` SQL migration) and guarded DTOs/entities with unit tests; hosted PayHere Checkout integration stays honestly disabled until verified merchant credentials are supplied (never simulated).
> - **Cross-Channel Atomic Inventory Sync:** Online orders, Cashier POS sales, cancellations, and refunds update product and variant stock atomically in MySQL.
> - **Defense-in-Depth:** Spring Security 6 RBAC (`ROLE_ADMIN`, `ROLE_CASHIER`, `ROLE_CUSTOMER`), CSRF cookie tokens, BCrypt password hashing with zero-echo rotation tooling, environment-based secrets, and ACL-protected bank receipt downloads.
> - **Verified Quality:** 23/23 JUnit 5 tests passing (`mvn clean verify`), 0 console errors across 24 audited pages, and live E2E tests for COD, Bank Transfer, and POS Cash workflows.
>
> **Tech Stack:** Java 17 · Spring Boot 3.2 · Spring Security · Spring Data JPA · Thymeleaf · Tailwind CSS · MySQL 8.0 · JUnit 5 · Docker
>
> Explore the code, architecture diagram, and screenshots on GitHub:
> https://github.com/Methum-alwis/LUNVA
>
> #Java #SpringBoot #SoftwareEngineering #FullStackDevelopment #BackendEngineering #MySQL #Internship #Portfolio #Ecommerce

---

## 4. 60-Second Portfolio Video Demo Script (Test Data Only)

*(Record at 1080p, 16:9 using synthetic test data only — never display real personal info, real bank slips, or passwords on screen.)*

| Time | Screen / Route | What to Show on Screen | Voiceover / Caption |
|---|---|---|---|
| **0:00 – 0:08** | `/` (Homepage) | Full-bleed campaign hero and navigation bar. | *"Meet **LUNVA** — a full-stack luxury fashion e-commerce platform, Admin Control Center, and Cashier POS built with Java 17, Spring Boot 3.2, Spring Security, and MySQL 8."* |
| **0:08 – 0:18** | `/products?gender=MEN` → `/products?gender=WOMEN` → `/products/32` | Switch MEN/WOMEN collections, open a garment page, pick a size, click **Add to Bag**. | *"Shoppers browse curated MEN and WOMEN collections with verified studio photography, colour/size variants, live stock status, and wishlist."* |
| **0:18 – 0:30** | `/cart` → `/checkout` | Show populated Shopping Bag (LKR totals & free Colombo delivery unlocked) and Checkout (COD, Bank Transfer, and honest disabled PayHere Card guard). | *"Checkout enforces authoritative server-side LKR pricing, atomic stock reservation, CSRF protection, and access-controlled order receipts."* |
| **0:30 – 0:44** | `/pos` (Cashier POS) | Log in as `ROLE_CASHIER`, open a shift, add a garment, complete a POS Cash sale, and show the thermal receipt. | *"In-store staff run a dedicated Cashier POS with SKU search, shift reconciliation, cash tendering, EDC approval capture, and manager-authorized refunds."* |
| **0:44 – 0:54** | `/admin-dashboard` → `/admin-pay` → `/admin-images` | Show settled revenue KPIs, Payments verification ledger, and Image Studio (SHA-256 duplicate guard). | *"An RBAC-protected Admin suite reconciles online and POS inventory atomically in MySQL and audits every stock and payment state change."* |
| **0:54 – 1:00** | GitHub Repo + `mvn clean verify` | Show README architecture diagram & `23/23` tests passing. | *"Built end-to-end with Java 17, Spring Boot 3.2, and MySQL 8 — full source code linked below."* |
