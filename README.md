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

---

### How to Demonstrate Load Balancing (Review 2 Rubric)
Start a **second instance** of `bidding-service` on port `8093` from a VS Code terminal inside `bidding-service`:
```powershell
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8093"
```
*(Or pass `--server.port=8093` via Run Configuration in VS Code.)*
Then repeatedly call **`GET http://localhost:8080/api/bids/instance-info`** in Postman — watch `"port"` alternate between `"8083"` and `"8093"` via Spring Cloud LoadBalancer!

---

### Swagger UI URLs
- Auth Service: `http://localhost:8081/swagger-ui.html`
- Auction Service: `http://localhost:8082/swagger-ui.html`
- Bidding Service: `http://localhost:8083/swagger-ui.html`
- Payment Service: `http://localhost:8084/swagger-ui.html`

---

### Postman Testing
Import `BidVelocity.postman_collection.json` directly into **Postman**, then run requests `1` through `13` in order!
The login requests automatically save `sellerToken` and `bidderToken` into collection variables for subsequent requests.
"# s-60-17" 
