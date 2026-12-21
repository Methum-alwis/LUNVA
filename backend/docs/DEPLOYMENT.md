# LUNVA 4.0 — Production Deployment & Rollback Guide

## 1. Recommended Hosting Options (Spring Boot + MySQL)

| Option | Stack | Est. Monthly Cost | Best For |
|---|---|---|---|
| **Railway** *(Recommended for fast launch)* | Docker (Spring Boot) + Managed MySQL + Auto HTTPS + Persistent Volume (`/app/uploads`) | ~\$10–\$20/mo | Fastest 1-click GitHub deploy, zero server maintenance, custom domain + free TLS |
| **DigitalOcean App Platform + Managed MySQL** | Docker container + Managed MySQL 8 | ~\$20–\$27/mo | Strong SLA, automated daily MySQL backups, Singapore region (low latency to Sri Lanka) |
| **DigitalOcean Droplet / AWS Lightsail + Nginx** | Ubuntu VPS + Docker Compose + Nginx + Let's Encrypt Certbot | ~\$12–\$18/mo | Full control, lowest cost for persistent `/app/uploads` + local MySQL dumps |

> **Regional Tip for Sri Lanka:** Choose **Singapore (`sgp1` / `ap-southeast-1`)** for minimal latency to Colombo.

---

## 2. Pre-Deployment Checklist

- [ ] **Git & Database Backups Created:**
  - Record the currently deployed image digest and commit before replacing it. For the first 4.0 rollout, set `PREVIOUS_SHA` to the verified working revision and run `git tag -a lunva-before-4.0 "$PREVIOUS_SHA" -m "Before LUNVA 4.0"`. Use a unique tag for each later release. Skip rollback tagging on a first deployment with no previous revision.
  - Export MySQL backup:
    ```bash
    mysqldump -u root -p --single-transaction --routines --triggers lunva > lunva_prod_seed.sql
    ```
- [ ] **Environment Variables Configured** (see `.env.example`):
  - `SPRING_PROFILES_ACTIVE=prod`
  - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
  - `PAYHERE_PUBLIC_BASE_URL=https://<your-domain>`
  - `LUNVA_ALLOWED_ORIGINS=https://<your-domain>`
  - `COOKIE_SECURE=true`
- [ ] **Staff Passwords Rotated:** Change default `admin@lunva.lk` and `cashier@lunva.lk` passwords immediately after importing the database.
- [ ] **Persistent Storage Mounted:** Mount a persistent volume at `/app/uploads` so uploaded product photos (`/app/uploads/products`) and private bank transfer receipts (`/app/uploads/receipts`) survive container restarts.
- [ ] **Verify Healthcheck:** `GET https://<your-domain>/actuator/health` returns `{"status":"UP"}`.

---

## 3. Build the container and prepare MySQL

Build from the repository root so Maven can package the Thymeleaf templates and static files.

```bash
docker build -t lunva:local .
```

Keep the runtime environment file outside the repository. Use a database hostname reachable from inside the container. The production profile requires a configured MySQL database. For existing databases, test the migration on a restored copy before rollout.

### Database setup

1. Create the managed MySQL 8.0 database (e.g., `lunva_prod`) with `utf8mb4_unicode_ci`.
2. Import your verified backup (`lunva_prod_seed.sql`) into `lunva_prod`:
   ```bash
   mysql -h <PROD_HOST> -u <PROD_USER> -p lunva_prod < lunva_prod_seed.sql
   ```
3. Review and apply schema changes on the restored copy, verify the data and prepare the production schema. The example below uses validation on startup.

### Start the application

```bash
docker run -d --name lunva --env-file "$HOME/lunva.env" \
  -e SPRING_PROFILES_ACTIVE=prod -e PORT=8080 -e JPA_DDL_AUTO=validate \
  -p 127.0.0.1:8080:8080 -v lunva-uploads:/app/uploads lunva:local
docker logs lunva
curl -fsS http://127.0.0.1:8080/actuator/health
```

Allow time for startup before checking health. The app runs as UID 10001. Ensure that user can write to the mounted uploads directory. Terminate HTTPS at the reverse proxy.

---

## 4. PayHere Activation Sequence (Sandbox → Live)

1. **Sandbox First:** Set `PAYHERE_MODE=SANDBOX`, `PAYHERE_MERCHANT_ID`, `PAYHERE_MERCHANT_SECRET`, and `PAYHERE_PUBLIC_BASE_URL=https://<your-https-url>`.
2. Register your public HTTPS domain in the PayHere Sandbox Merchant Portal.
3. Place a test card order and confirm:
   - Redirect to `https://sandbox.payhere.lk/pay/checkout` succeeds.
   - PayHere calls `POST /api/payments/payhere/notify` and your order transitions from `PENDING` → `PAID`.
   - Cancelled/failed payments transition to `CANCELLED` / `FAILED` and restore stock automatically.
4. **Live Cutover:** Only after PayHere approves your merchant account and domain, replace `PAYHERE_MERCHANT_ID` and `PAYHERE_MERCHANT_SECRET` with live values and set `PAYHERE_MODE=LIVE`. Keep `PAYHERE_TOKENIZATION_ENABLED=false` and `PAYHERE_CHARGING_ENABLED=false` until PayHere enables Preapproval/Charging API on your merchant account.

---

## 5. Custom Domain & HTTPS

1. Point your domain (`lunva.lk` and `www.lunva.lk`) via CNAME / A record in your DNS provider to your host's endpoint.
2. Enable automatic Let's Encrypt TLS in your hosting dashboard.
3. Update `PAYHERE_PUBLIC_BASE_URL=https://lunva.lk` and `LUNVA_ALLOWED_ORIGINS=https://lunva.lk,https://www.lunva.lk`.

---

## 6. Post-Launch Verification Checklist

- [ ] `GET /`, `/products`, `/products?gender=MEN`, `/products?gender=WOMEN`, `/robots.txt`, `/sitemap.xml` return HTTP 200.
- [ ] `GET /admin-dashboard`, `/pos` redirect unauthenticated users to `/user/login`.
- [ ] `GET /api/payments/receipts/<file>` returns HTTP 403 for unauthenticated requests.
- [ ] Place a real COD test order, verify stock deduction & order tracking, then cancel via `/admin-pay` to restore stock.
- [ ] Log in as Cashier (`/pos`), open shift, verify barcode search, and confirm Cashier gets HTTP 403 on `/api/admin/**`.

---

## 7. Rollback Instructions

If any issue occurs after deployment:
1. **Application Rollback:** Redeploy the previous container image or check out the tag recorded in step 2 (`git switch --detach lunva-before-4.0` for this rollout), rebuild the image and redeploy. Verify database compatibility before switching traffic.
2. **Database Rollback (only if schema/data corruption occurred):** Replace `backups/lunva_pre_deploy.sql` with the path to the verified pre-deployment backup of the affected production database.
   ```bash
   mysql -h <PROD_HOST> -u <PROD_USER> -p lunva_prod < backups/lunva_pre_deploy.sql
   ```
3. **Disable Card Payments Immediately (if gateway issue):** Set `PAYHERE_MERCHANT_ID=` (empty) or toggle PayHere off in `/admin-settings`; COD and Bank Transfer remain operational immediately.
