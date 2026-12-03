# 🛒 ShoppingHub — Multi-Role E-Commerce Platform

A full-stack online shopping platform with three roles — **Customer**, **Seller** and **Admin** — built with
**React 19 + Vite** on the front end and **Spring Boot 3 (Java 21) + Spring Security + JWT + MySQL** on the back end.

> 📘 **Full documentation (architecture, database, security, workflows, design challenges, interview Q&A):**
> [docs/PROJECT_DOCUMENTATION.md](docs/PROJECT_DOCUMENTATION.md)

## Features

| Role | What they can do |
|------|------------------|
| **Customer (USER)** | Register / log in, browse & search the catalogue, manage a cart (stock-aware), check out, view order history, cancel an order before it ships |
| **Seller** | Add, edit and remove their **own** products, see a sales report of their products |
| **Admin** | Dashboard with revenue / order / user statistics, move orders through their lifecycle, moderate any product, view all users |

Engineering highlights:

- **Stateless JWT authentication** + **role-based authorization** (URL rules, `@PreAuthorize`, and ownership checks in services)
- **Atomic, concurrency-safe checkout** — one DB transaction with pessimistic row locks (`SELECT … FOR UPDATE`), so stock can never be oversold
- **Order state machine** (`PENDING → CONFIRMED → SHIPPED → DELIVERED`, cancellable before shipping, with automatic restock)
- **Price/name snapshots** in order items and **soft delete** for products, so order history never breaks
- **Bean Validation** on every request and a **global exception handler** returning one consistent JSON error format
- **40 automated tests** (unit + full-stack integration with MockMvc on H2), including a concurrency test

## Screenshots

| Customer: catalogue | Customer: cart |
|---|---|
| ![Catalogue](docs/screenshots/customer-catalogue.png) | ![Cart](docs/screenshots/cart.png) |
| **Customer: order history** | **Seller: sales report** |
| ![Order history](docs/screenshots/order-history.png) | ![Seller sales](docs/screenshots/seller-sales.png) |
| **Admin: overview** | **Admin: order management** |
| ![Admin overview](docs/screenshots/admin-overview.png) | ![Admin orders](docs/screenshots/admin-orders.png) |

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Front end | React 19, Vite 7, Axios |
| Back end | Java 21, Spring Boot 3.5, Spring Web, Spring Data JPA (Hibernate), Spring Security, Bean Validation, JJWT |
| Database | MySQL 8 (H2 in-memory for tests and the demo profile) |
| Testing | JUnit 5, Spring Boot Test, MockMvc, AssertJ |

## Project Structure

```
online-shopping/
├── backend/shoppinghub-backend/      Spring Boot REST API
│   └── src/main/java/com/balaji/shoppinghub_backend/
│       ├── config/       start-up data seeder
│       ├── controller/   REST endpoints (HTTP layer)
│       ├── dto/          request/response records + validation rules
│       ├── entity/       JPA entities and enums (DB tables)
│       ├── exception/    ApiException + global error handler
│       ├── repository/   Spring Data JPA interfaces
│       ├── security/     JWT utility, JWT filter, security config
│       └── service/      business logic and transactions
├── frontend/shopping-hub-frontend/   React single-page app
└── docs/PROJECT_DOCUMENTATION.md
```

## Running Locally

### Prerequisites
- Java 21, Node.js 18+, and (for the real database) MySQL 8

Use **two terminals**: one for the back end, one for the front end.

### 1. Back end

**Option A: quick demo, no MySQL needed** (in-memory H2, data resets on restart):

Windows (PowerShell): the quotes around `-D…` are required:
```powershell
cd backend\shoppinghub-backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"
```
macOS / Linux / Git Bash:
```bash
cd backend/shoppinghub-backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=h2
```
Wait for `Started ShoppinghubBackendApplication` in the log.

**Option B: MySQL.** The database `shopping_hub_db` is created automatically. Supply credentials through
environment variables **or** a git-ignored `backend/shoppinghub-backend/application-local.properties` file:
```properties
spring.datasource.username=root
spring.datasource.password=your-password
```
```powershell
.\mvnw.cmd spring-boot:run        # macOS/Linux: ./mvnw spring-boot:run
```

The API starts on **http://localhost:8081** (health check: `GET /api/health`).

| Environment variable | Purpose | Default (dev only) |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection | `localhost:3306/shopping_hub_db`, `root`, `root` |
| `JWT_SECRET` | HS256 signing key (≥ 32 chars) | dev placeholder: **change it** |
| `JWT_EXPIRATION_MS` | Token lifetime | `86400000` (24 h) |
| `CORS_ALLOWED_ORIGINS` | Allowed front-end origins | `http://localhost:5173,http://localhost:3000` |
| `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Bootstrap admin account | `admin` / `Admin@123` |
| `SEED_DEMO_DATA` | Create demo seller, customer & products when the catalogue is empty | `true` |

### 2. Front end
```bash
cd frontend/shopping-hub-frontend
npm install
cp .env.example .env      # optional: change VITE_API_URL
npm run dev               # http://localhost:5173
```

> **Troubleshooting:** `Port 8081 was already in use` means a back end is already running. Close it, or on Windows run
> `Get-NetTCPConnection -LocalPort 8081 | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }`.
> The back end only accepts requests from `http://localhost:5173`; if Vite starts on another port, free 5173 and restart it.

### Demo accounts (created on first start)

| Role | Username | Password |
|------|----------|----------|
| Admin | `admin` | `Admin@123` |
| Seller | `demo_seller` | `Seller@123` |
| Customer | `demo_user` | `User@123` |

## Tests

```bash
cd backend/shoppinghub-backend
./mvnw test                 # 40 tests: unit + integration (H2), no MySQL needed   (Windows: .\mvnw.cmd test)

cd frontend/shopping-hub-frontend
npm run lint && npm run build
```

## API Overview

| Method & path | Access | Purpose |
|---|---|---|
| `POST /api/auth/register` · `POST /api/auth/login` | Public | Sign up (USER/SELLER) · get a JWT |
| `GET /api/products` · `GET /api/products/{id}` | Public | Catalogue (`?category=&search=`) |
| `GET /api/products/mine` · `POST /api/products` | Seller | Own listings · create |
| `PUT/DELETE /api/products/{id}` | Owner seller / Admin | Update · soft delete |
| `GET /api/cart` · `POST /api/cart/items` · `PUT/DELETE /api/cart/items/{id}` | Customer | Cart |
| `POST /api/orders` · `GET /api/orders/my` · `PUT /api/orders/{id}/cancel` | Customer | Checkout · history · cancel |
| `GET /api/orders/sales` | Seller | Sales of own products |
| `GET /api/orders` · `PUT /api/orders/{id}/status` | Admin | All orders · change status |
| `GET /api/admin/stats` · `GET /api/admin/users` | Admin | Dashboard data |
| `GET /api/users/me` | Any logged-in user | Own profile |

The full reference with request/response examples is in the [documentation](docs/PROJECT_DOCUMENTATION.md#7-rest-api-reference).
