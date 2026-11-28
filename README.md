# BidVelocity Marketplace (PS025)
## Real-Time Distributed Bidding & Auction Clearance Engine

### Microservices Architecture
| Service | Port | Database | Role |
|---|---|---|---|
| `eureka-server` | `8761` | - | Service Discovery Registry |
| `api-gateway` | `8080` | - | Ingress Routing (`lb://`), CORS, JWT Verification |
| `auth-service` | `8081` | `bidvelocity_auth` | Registration, Login, BCrypt, JWT Issuance, User CRUD |
| `auction-service` | `8082` | `bidvelocity_auction` | Auction CRUD, Pessimistic Bid Locking, Scheduled Fair Closing |
| `bidding-service` | `8083` (+ `8093`) | `bidvelocity_bidding` | Bid Placement, History, Load-Balanced Feign Calls |
| `payment-service` | `8084` | `bidvelocity_payment` | Idempotent Winner Payment Clearance |
| `frontend` | `5173` | - | React web app (talks only to the gateway) |

---

### How to Run in VS Code (Startup Order)
1. Confirm MySQL 8 is running on `localhost:3306` (`root` / `Teja`) with the 4 databases created.
2. Open **Spring Boot Dashboard** in VS Code left sidebar.
3. Start services in this exact order:
   1. `eureka-server` (`http://localhost:8761`)
   2. `auth-service`
   3. `auction-service`
   4. `bidding-service`
   5. `payment-service`
   6. `api-gateway` (`http://localhost:8080`)
4. Refresh **`http://localhost:8761`** to confirm all 5 client services show status `UP`.

### Frontend (React + Vite)
The web app lives in `frontend/` and sends every request through the API Gateway on `8080`.

```bash
cd frontend
npm install
npm run dev
```

Open **`http://localhost:5173`**. The dev server proxies `/api/*` to the gateway, so start the backend services first.
To point at a different gateway, set `VITE_GATEWAY_URL` (for example `VITE_GATEWAY_URL=http://192.168.1.20:8080 npm run dev`).

What each role can do:
- **Bidder**: browse live lots, place bids (the confirmation shows which bidding-service port handled it), track bids, and pay for won lots.
- **Seller**: list items, edit them, close a lot early or cancel it, and see all of their listings.
- **Admin**: everything above, plus users, all payments with status changes, and a load-balancing check across bidding-service instances.

Sellers and bidders register in the app. **Admin accounts can't be created through sign-up**: the single admin is created by `auth-service` on startup from `ADMIN_EMAIL` / `ADMIN_PASSWORD` / `ADMIN_NAME` (see below). Postman request `3. Auth - Register Admin` now returns 400 by design.

---

### Deploy with Docker Compose
Runs the whole stack (MySQL, Eureka, the four services, the gateway and the web app) on any machine with Docker.

1. Create your settings file and change every value in it:
   ```bash
   cp .env.example .env
   ```
   Generate secrets with `openssl rand -base64 48`. The stack refuses to start if a required secret is missing.
2. Build and start:
   ```bash
   docker compose up -d --build
   ```
3. Open **`http://localhost`** (or the port set in `WEB_PORT`). The first start takes about a minute while the services register with Eureka.
4. Sign in as the admin with `ADMIN_EMAIL` / `ADMIN_PASSWORD` from `.env`.

What the compose setup does:
- **No host ports in `docker-compose.yml`.** nginx in the `web` service serves the React build and forwards `/api` to the gateway; a reverse proxy routes your domain to `web` on port 80. For local runs, `docker-compose.override.yml` (loaded automatically) publishes the web app on `WEB_PORT` and the gateway (`8080`) / Eureka (`8761`) on `127.0.0.1`.
- **Startup order is enforced by health checks:** MySQL, then Eureka, then the services, then the gateway, then the web app.
- **Data persists** in the `mysql-data` volume. The four databases and a non-root app user are created on first start by `docker/mysql/01-databases.sh`, which is baked into a small MySQL image (no bind mounts).
- **Admin from env only:** `auth-service` creates or updates the admin from `ADMIN_EMAIL` / `ADMIN_PASSWORD` / `ADMIN_NAME` on every start. Change `ADMIN_PASSWORD` and redeploy to rotate it.
- **Secrets come from `.env`** (`JWT_SECRET`, `INTERNAL_SERVICE_SECRET`, DB passwords), which overrides the development defaults in `application.properties`. `.env` is git-ignored.
- **Time zone:** auction times are stored without a zone, so set `TZ` in `.env` to your users' time zone (default `Asia/Kolkata`).
- Containers run as a non-root user and restart automatically.

Useful commands:
```bash
docker compose ps                         # health of every container
docker compose logs -f api-gateway        # follow one service's logs
docker compose --profile lb up -d         # add a second bidding-service (port 8093) for the load-balancing demo
docker compose down                       # stop (keeps data)
docker compose down -v                    # stop and delete the database volume
```

### Deploy on Coolify
1. **New Resource → Public/Private Repository → Build Pack: Docker Compose**, branch `main`, compose file `/docker-compose.yml`.
2. **Environment Variables → Developer view**, paste and fill in:
   ```
   JWT_SECRET=
   INTERNAL_SERVICE_SECRET=
   MYSQL_ROOT_PASSWORD=
   DB_PASSWORD=
   DB_USERNAME=bidvelocity
   TZ=Asia/Kolkata
   ADMIN_EMAIL=
   ADMIN_PASSWORD=
   ADMIN_NAME=Platform Admin
   ```
   The deployment stops with `variable ... is missing a value` until every required one is set. Hex strings from `openssl rand -hex 48` are safe values for the secrets (no characters that need escaping).
3. On the **`web`** service, set your domain (e.g. `https://bid.example.com`). Coolify's proxy routes it to container port 80 and issues the TLS certificate. Leave the other services without domains.
4. **Deploy.** The first build takes several minutes (Maven downloads); later builds are cached.

Don't add host port mappings in Coolify: they bypass its proxy and cause Bad Gateway errors.

---

### How to Demonstrate Load Balancing (Review 2 Rubric)
Start a **second instance** of `bidding-service` on port `8093` from a VS Code terminal inside `bidding-service`:
```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8093"
```
*(Or pass `--server.port=8093` via Run Configuration in VS Code.)*
Then repeatedly call **`GET http://localhost:8080/api/bids/instance-info`** in Postman — watch `"port"` alternate between `"8083"` and `"8093"` via Spring Cloud LoadBalancer!

---

### Swagger UI (API docs)
One combined Swagger UI is served through the gateway, with a picker for the auth, auction, bidding and payment services:
- **Deployed:** `https://s-60-team-17.zeroonedevs.in/docs` (short link) or `/swagger-ui.html`
- **Docker locally:** `http://localhost/docs`
- **VS Code run (no Docker):** `http://localhost:8080/swagger-ui.html`

To call protected endpoints: run **Auth service → POST /api/auth/login**, copy the `token` from the response, click **Authorize** and paste it. "Try it out" sends requests to the same domain, through the gateway, so they behave exactly like the web app's calls.

Each service still has its own UI on its internal port when run directly (`http://localhost:8081/swagger-ui.html`, `8082`, `8083`, `8084`).

---

### Postman Testing
Import `BidVelocity.postman_collection.json` directly into **Postman**, then run requests `1` through `13` in order!
The login requests automatically save `sellerToken` and `bidderToken` into collection variables for subsequent requests.
