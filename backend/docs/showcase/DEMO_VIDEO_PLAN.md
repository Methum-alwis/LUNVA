# LUNVA Fashion — 60-Second Portfolio Demo Plan & LinkedIn Showcase

All showcase assets in `docs/showcase/` use **actual verified LUNVA application screenshots** captured at `1440×900` with safe test data only (zero personal customer data or credentials).

---

## 1. Ready-to-Play 60-Second Cinematic Demo Player

Open **`docs/showcase/lunva-60s-showcase.html`** in Chrome or Edge to preview the full 60-second animated walkthrough with:
- Smooth Ken Burns zoom & pan motion
- Cinematic `0.75s` crossfade transitions
- Editorial champagne-gold & noir lower-third captions
- Built-in **1-Click `Export 60s HD Video (.webm)`** button (renders a 1920×1080 30fps LinkedIn-ready `.webm` video right in the browser — no `ffmpeg` required).

> **Tip for Exporting:** Serve `docs/showcase/` locally (e.g., `python -m http.server 8090 --directory docs/showcase` or VS Code Live Server) and open `http://localhost:8090/lunva-60s-showcase.html`, then click **Export 60s HD Video (.webm)**.

---

## 2. Exact 60-Second Demo Video Production Plan

| Segment | Timing | Visual Assets (`docs/showcase/screenshots/`) | Camera Motion & Transition | On-Screen Caption / Voiceover Cue |
|---|---|---|---|---|
| **1. Intro & Homepage** | **0–8s** | Title Card (0–2.8s) → `01-homepage.png` (2.8–8s) | Smooth zoom `1.01× → 1.07×`, gentle pan right-to-left, `0.75s` fade | *"Meet **LUNVA** — a full-stack luxury fashion e-commerce platform, Admin Suite, and Cashier POS built with Java 17, Spring Boot 3.2, Spring Security, Thymeleaf, and MySQL 8."* |
| **2. MEN/WOMEN Collections** | **8–18s** | `02-men-collection.png` (8–13s) → `03-women-collection.png` (13–18s) | Smooth zoom `1.02× → 1.08×`, crossfade between MEN & WOMEN divisions | *"Shoppers filter curated MEN and WOMEN collections across 10 departments by size, colour, and price — with draft and unverified items automatically hidden."* |
| **3. Product, Cart & Checkout** | **18–28s** | `04-product-detail.png` (18–21.5s) → `05-shopping-cart.png` (21.5–24.8s) → `06-checkout.png` (24.8–28s) | Gentle `1.01× → 1.06×` zoom across gallery, bag, and 4-step checkout | *"Product pages feature colour variants and live stock. Checkout verifies LKR prices server-side with Cash on Delivery, ACL-protected Bank Transfer receipts, and zero raw card/CVV storage."* |
| **4. Admin Dashboard & Inventory** | **28–42s** | `07-admin-dashboard.png` (28–35s) → `08-admin-inventory.png` (35–42s) | Slow executive zoom `1.01× → 1.07×`, smooth crossfade to Inventory Studio | *"Role-isolated Admin analytics track settled PAID revenue, Online vs. POS trends, atomic inventory audits, and SHA-256 duplicate image protection."* |
| **5. Cashier POS & Billing** | **42–52s** | `09-cashier-pos.png` (42–52s) | Smooth wide-to-medium zoom highlighting SKU search & billing register | *"In-store staff run a dedicated Cashier POS with SKU/barcode search, cash tendering, EDC approval capture, shift reconciliation, and manager-authorized refunds synced atomically with online stock."* |
| **6. Tech Stack & LUNVA Ending** | **52–60s** | Animated Tech Stack Outro Card (Java 17 · Spring Boot 3.2 · Spring Security 6 · MySQL 8.0 · 23/23 JUnit Tests · GitHub URL) | Staggered card reveal + final gold divider | *"Built end-to-end with Java 17, Spring Boot 3.2, and MySQL 8 — verified with 23/23 JUnit 5 tests. Explore the full source code at `github.com/Methum-alwis/LUNVA`."* |

---

## 3. Professional LinkedIn Caption (Ready to Post)

### Main LinkedIn Post Caption
> **Building an Omnichannel Luxury Fashion E-Commerce, Admin Suite & Cashier POS with Java 17, Spring Boot 3.2 & MySQL 8**
>
> Excited to share **LUNVA Fashion E-Commerce System** — a full-stack retail platform I engineered to unify online shopping, executive store operations, and in-store point-of-sale billing on one transactional MySQL database.
>
> **What’s Implemented & Verified:**
> - **Customer Website (`frontend/` + `backend/`):** Editorial homepage, MEN & WOMEN collections across 10 departments, colour/size variants, persistent shopping bag, wishlist, islandwide Sri Lankan courier estimation, server-verified LKR checkout, order tracking, and printable invoices.
> - **Admin Control Center (`ROLE_ADMIN`):** Settled-revenue (`PAID`) analytics, Online vs. POS trends, MEN vs. WOMEN collection velocity, order logistics with atomic stock restoration on cancellation, payment verification ledger, and an Image Studio with SHA-256 duplicate detection.
> - **In-Store Cashier POS (`ROLE_CASHIER`):** Fast SKU/barcode billing, cash tendering, external bank EDC approval capture, shift cash-drawer variance reconciliation, thermal receipts, and manager-authorized refunds synchronized atomically with online inventory.
> - **Security Architecture:** Spring Security 6 RBAC, cookie-based CSRF protection, BCrypt password hashing with zero-echo rotation tooling, ACL-protected private bank receipt downloads (`HTTP 403` to unauthorized callers), and non-destructive removal of legacy raw card/CVV database columns (`V2` migration). *(Hosted PayHere Checkout integration is implemented at the code level and kept intentionally disabled until verified merchant credentials are supplied.)*
>
> **Tech Stack:** Java 17 · Spring Boot 3.2 · Spring Security 6 · Spring Data JPA · Hibernate · Thymeleaf · Tailwind CSS · ES6 JavaScript · Chart.js · MySQL 8.0 · Maven · JUnit 5 (23/23 passing)
>
> Explore the repository, architecture diagram, SRS document, and screenshots on GitHub:
> https://github.com/Methum-alwis/LUNVA
>
> Open to **Software Engineering Internship** opportunities — feedback and code reviews are always welcome!
>
> #Java #SpringBoot #FullStackDevelopment #SoftwareEngineering #BackendEngineering #MySQL #Internship #Portfolio #Ecommerce #POS

---

### Concise LinkedIn Profile *Projects* Entry
> Engineered **LUNVA**, a full-stack omnichannel fashion e-commerce platform, Admin Control Center (`ROLE_ADMIN`), and Cashier POS (`ROLE_CASHIER`) using Java 17, Spring Boot 3.2, Spring Security 6, Spring Data JPA, Thymeleaf, Tailwind CSS, and MySQL 8.0. Implemented atomic cross-channel inventory sync across online checkout (COD & ACL-protected Bank Transfer receipts) and in-store POS billing (shift variance tracking & manager-authorized refunds), SHA-256 duplicate image detection, non-destructive removal of legacy raw card/CVV columns (`V2` SQL migration), and 23/23 passing JUnit 5 tests (`mvn clean verify`).

---

## 4. GitHub Repository Metadata
- **Description:** `Full-stack luxury fashion e-commerce platform, Admin Control Center & Cashier POS built with Java 17, Spring Boot 3.2, Spring Security, Thymeleaf & MySQL 8 — featuring atomic omnichannel inventory sync.`
- **Topics:** `java` · `java17` · `spring-boot` · `spring-security` · `spring-data-jpa` · `mysql` · `thymeleaf` · `tailwindcss` · `ecommerce` · `pos-system` · `fullstack` · `portfolio-project`
