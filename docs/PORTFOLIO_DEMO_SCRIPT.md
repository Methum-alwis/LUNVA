# LUNVA Fashion — 60-Second Portfolio Demo Script & LinkedIn Showcase

Use this script to record a crisp 60-second screen recording (1080p, 16:9) using **synthetic test data only** (never display real customer personal data, real bank slips, or production credentials).

---

## Pre-Recording Setup (Test Data Only)
1. Start the app locally on `http://localhost:8080` with local MySQL test data.
2. Open 3 clean browser windows or profiles (or use incognito for Customer, normal for Admin/POS) so you never waste seconds typing passwords on camera.
3. Have a sample test product ready (e.g., **Alabaster Sculpted Sleeveless Top** — LKR 32,000, in stock) and a sample test receipt PNG for Bank Transfer if shown.

---

## Second-by-Second 60-Second Walkthrough

| Time | Screen / Route | What to Show on Screen | Voiceover / Caption |
|---|---|---|---|
| **0:00 – 0:10** | `/` (Homepage) | Full-bleed editorial 5-slide campaign hero, scroll briefly past curated departments & New Arrivals. | *"Meet **LUNVA** — a full-stack luxury fashion e-commerce platform, Admin Control Center, and Cashier POS built with Spring Boot 3.2, Spring Security, Thymeleaf, and MySQL 8."* |
| **0:10 – 0:20** | `/products?gender=MEN` → `/products?gender=WOMEN` → `/products/32` | Switch between MEN and WOMEN collections, filter by category/size, click into a garment detail page, switch color variants, and click **Add to Bag**. | *"Customers browse curated MEN and WOMEN collections with verified studio imagery, multi-angle color variants, live stock counts, wishlist, and dynamic LKR pricing."* |
| **0:20 – 0:32** | `/cart` → `/checkout` → `/payment/success/{id}` | Review bag subtotal & islandwide Colombo delivery calculation, select **Cash on Delivery** (highlight honest disabled state for unconfigured PayHere Card), submit test order, and show the generated printable LKR invoice. | *"Checkout enforces authoritative server-side pricing, atomic stock reservation, CSRF protection, and access-controlled order receipts — supporting Cash on Delivery, Bank Transfer slip uploads, and hosted PayHere integration."* |
| **0:32 – 0:46** | `/pos` (Cashier POS) | Log in as Cashier (`ROLE_CASHIER`), open a shift, scan/search a garment by SKU, complete a **POS Cash** sale with automatic change calculation, and show the thermal receipt. | *"In-store staff operate a dedicated Cashier POS with barcode/SKU search, shift reconciliation, cash tendering, EDC terminal verification, and manager-authorized refunds."* |
| **0:46 – 0:56** | `/admin-dashboard` → `/admin-pay` → `/admin-images` | Show Admin KPI overview, Payments & Settlements ledger (with order status vs. payment verification & stock restore), and Product Image Studio (SHA-256 duplicate guard). | *"Behind the scenes, an RBAC-protected Admin suite synchronizes online and POS inventory atomically in MySQL, verifies bank receipts securely, and tracks every stock and payment state change."* |
| **0:56 – 1:00** | GitHub Repo / Architecture Diagram | Hold on clean architecture overview & `mvn clean verify` (21/21 tests passing). | *"Built end-to-end with Java 17, Spring Boot 3.2, Spring Security, and MySQL 8 — source code and architecture docs linked below."* |

---

## LinkedIn Portfolio Post Template

> **Building a Full-Stack Omnichannel Fashion E-Commerce & POS Platform with Spring Boot 3.2 + MySQL 8**
>
> Over the past few weeks, I engineered **LUNVA**, a luxury fashion retail platform unifying three real-world systems on a single atomic MySQL inventory ledger:
>
> 1. **Customer Storefront (`/`, `/products`, `/checkout`)** — MEN & WOMEN editorial collections, multi-angle garment variants, islandwide LKR delivery calculation, wishlist, cart, and order tracking.
> 2. **In-Store Cashier POS (`/pos`)** — Role-isolated (`ROLE_CASHIER`) terminal with SKU/barcode search, shift opening/closing variance checks, cash tendering, EDC reference capture, and manager-authorized refunds.
> 3. **Admin Control Center (`/admin-dashboard`)** — Executive KPIs, order logistics, payment verification ledger, coupon management, and a Product Image Studio with SHA-256 duplicate detection.
>
> **Key Engineering & Security Decisions:**
> - **Zero Raw Card/CVV Persistence:** Removed legacy raw card and CVV columns via versioned SQL migration (`V2`); PayHere hosted checkout & Preapproval tokenization remain disabled until verified merchant credentials are supplied (never simulated).
> - **Atomic Cross-Channel Inventory Sync:** Online checkout, Cashier POS sales, cancellations, and refunds atomically update product and variant stock in MySQL with full audit logs.
> - **Defense-in-Depth Security:** Spring Security RBAC (`ROLE_ADMIN`, `ROLE_CASHIER`, `ROLE_CUSTOMER`), CSRF cookie tokens across all mutating endpoints, environment-driven secrets, and access-controlled private bank receipt downloads.
> - **Verified Quality:** 21/21 automated JUnit 5 tests passing (`mvn clean verify`) plus live end-to-end verification across COD, Bank Transfer, and POS Cash workflows.
>
> Tech Stack: Java 17 · Spring Boot 3.2 · Spring Security · Spring Data JPA · Thymeleaf · Tailwind CSS · MySQL 8 · Docker
>
> Repository: `<your-github-repo-url>`
>
> #Java #SpringBoot #FullStackDevelopment #SoftwareEngineering #Ecommerce #MySQL #BackendEngineering #Portfolio
