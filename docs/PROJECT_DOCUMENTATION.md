# ShoppingHub — Project Documentation

**A multi-role e-commerce platform · React 19 + Spring Boot 3 (Java 21) + Spring Security/JWT + MySQL**

This document explains the whole project, from basic definitions to architecture, database design, security, workflows,
design challenges and how the system would scale. It is written so that:

- a **new engineer** can read it once and understand what the system does, how it is built, and why; and
- a **candidate** can use it to prepare for interviews about this project (see the Q&A bank in [Section 15](#15-interview-preparation)).

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Technology Stack and Why Each Was Chosen](#2-technology-stack-and-why-each-was-chosen)
3. [Core Concepts and Definitions](#3-core-concepts-and-definitions)
4. [System Architecture](#4-system-architecture)
5. [Database Design](#5-database-design)
6. [Security Design](#6-security-design)
7. [REST API Reference](#7-rest-api-reference)
8. [Workflows (End-to-End Flows)](#8-workflows-end-to-end-flows)
9. [Key Design Challenges and Solutions](#9-key-design-challenges-and-solutions)
10. [Front-End Design](#10-front-end-design)
11. [Error Handling and Validation](#11-error-handling-and-validation)
12. [Testing Strategy](#12-testing-strategy)
13. [Setup, Configuration and Deployment](#13-setup-configuration-and-deployment)
14. [Code Review Log: What Was Fixed and Why](#14-code-review-log-what-was-fixed-and-why)
15. [Interview Preparation](#15-interview-preparation)
16. [Limitations and Future Enhancements (System Design at Scale)](#16-limitations-and-future-enhancements-system-design-at-scale)
17. [Glossary](#17-glossary)

---

## 1. Project Overview

### 1.1 What is ShoppingHub?

ShoppingHub is a web-based online marketplace (think of a simplified Amazon or Flipkart) where **sellers list products**,
**customers buy them**, and an **administrator runs the platform**. It is a classic **three-tier web application**:

1. a **React single-page application** in the browser (presentation tier),
2. a **Spring Boot REST API** (application/business tier),
3. a **MySQL relational database** (data tier).

### 1.2 Problem it solves

Small businesses need a place to sell online, and customers need a trustworthy way to discover products, pay the
correct price and track orders. The platform must:

- keep **inventory correct** (never sell more units than exist),
- keep **money correct** (totals computed by the server, exact decimal arithmetic),
- keep **users' data private** (a customer can only see their own cart and orders), and
- give each type of user **only the powers they need** (role-based access control).

### 1.3 Actors and features

| Actor | Role in code | Features |
|-------|--------------|----------|
| **Customer** | `USER` | Register, log in, browse/search/filter products, add to cart (stock-checked), change quantity, remove, checkout with a shipping address, view order history with item details, cancel an order that has not shipped, view profile |
| **Seller** | `SELLER` | Register, log in, create/edit/delete **their own** products, view a **sales report** (which of their products were ordered, revenue, units), view profile |
| **Admin** | `ADMIN` | Cannot self-register (bootstrapped at start-up). Dashboard with revenue, order counts by status, user counts; manage **all orders** through a controlled lifecycle; moderate (edit/remove) **any** product; view all users |

### 1.4 What this project demonstrates (the "pitch")

> "ShoppingHub is a full-stack, multi-role e-commerce application. The front end is React; the back end is a layered
> Spring Boot REST API secured with stateless JWT authentication and role-based authorization, persisting to MySQL
> through JPA/Hibernate. The interesting engineering is in correctness: checkout runs as a single ACID transaction with
> pessimistic row locks so two people can't buy the last unit; orders follow a state machine that restocks on
> cancellation; order lines snapshot price and name so history never changes; and every request derives the user from
> the signed token, which eliminates IDOR vulnerabilities. It has 40 automated tests including a concurrency test."

---

## 2. Technology Stack and Why Each Was Chosen

| Layer | Technology | Why this choice |
|-------|-----------|-----------------|
| UI library | **React 19** | Component-based, declarative UI; the most widely used front-end library; hooks (`useState`, `useEffect`) keep components simple |
| Build tool | **Vite 7** | Very fast dev server with hot module replacement; simple production builds; environment variables via `import.meta.env` |
| HTTP client | **Axios** | Interceptors (attach JWT to every request, handle 401 globally), automatic JSON, better errors than `fetch` |
| Language | **Java 21 (LTS)** | Strong typing, mature ecosystem; uses modern features such as **records** for DTOs |
| Framework | **Spring Boot 3.5** | Auto-configuration, embedded Tomcat, production-ready conventions; industry standard for Java back ends |
| Web layer | **Spring Web MVC** | Annotation-driven REST controllers (`@RestController`, `@GetMapping`), JSON via Jackson |
| Persistence | **Spring Data JPA + Hibernate** | ORM maps Java classes to tables; repositories generate SQL from method names; declarative transactions |
| Security | **Spring Security 6 + JJWT** | Battle-tested filter chain, `@PreAuthorize` method security, BCrypt; JJWT signs/verifies tokens |
| Validation | **Jakarta Bean Validation (Hibernate Validator)** | Declarative rules (`@NotBlank`, `@Email`, `@DecimalMin`) on request DTOs |
| Database | **MySQL 8** | Reliable open-source RDBMS with ACID transactions and row-level locking (InnoDB), needed for the inventory guarantees |
| Test DB | **H2 (in-memory, MySQL mode)** | Tests run anywhere without installing MySQL; also powers a zero-setup demo profile |
| Testing | **JUnit 5, Spring Boot Test, MockMvc, AssertJ** | Full-stack integration tests through real HTTP semantics and the real security filter chain |

**Why a relational database (not MongoDB)?** E-commerce data is highly relational (users → orders → order items →
products), and the core operations (checkout, cancellation) need **multi-row ACID transactions** and **row locks**.
Relational databases are the natural fit.

**Why REST (not GraphQL)?** The access patterns are simple and resource-oriented (products, cart, orders); REST is
simpler to secure per URL, to cache, and to explain.

---

## 3. Core Concepts and Definitions

This section explains the foundational terms used throughout the project. If you are preparing for an interview,
make sure you can explain each of these in two or three sentences.

### 3.1 Web fundamentals

- **Client–server model**: the browser (client) sends requests; the server processes them and returns responses.
- **HTTP**: the request/response protocol of the web. A request has a **method**, a **URL**, **headers** and an optional **body**.
- **HTTP methods** used here:
  - `GET`: read data, no side effects (safe, idempotent)
  - `POST`: create something or trigger an action (not idempotent)
  - `PUT`: update/replace a resource (idempotent)
  - `DELETE`: remove a resource (idempotent)
  - `OPTIONS`: CORS pre-flight check sent automatically by the browser
- **Idempotent**: doing the same request twice has the same effect as doing it once (e.g. `PUT quantity=3`). `POST /api/orders` is *not* idempotent: calling it twice places two orders.
- **HTTP status codes** used here:
  - `200 OK`, `201 Created`, `204 No Content`: success
  - `400 Bad Request`: validation or business-rule failure
  - `401 Unauthorized`: not logged in / bad token
  - `403 Forbidden`: logged in but not allowed
  - `404 Not Found`
  - `409 Conflict`: duplicate username, insufficient stock at checkout
  - `500 Internal Server Error`
- **REST (Representational State Transfer)**: an architectural style in which the server exposes **resources**
  (nouns such as `/products`, `/orders`) manipulated with standard HTTP methods, and each request is **stateless**
  (contains everything needed to process it).
- **JSON**: the text format used for request and response bodies.
- **SPA (Single-Page Application)**: the browser loads one HTML page once; JavaScript then renders screens and talks to the API without full page reloads.

### 3.2 Front-end concepts

- **Component**: a reusable function that returns UI (JSX). E.g. `Cart`, `ProductList`.
- **JSX**: HTML-like syntax inside JavaScript, compiled to `React.createElement` calls.
- **State (`useState`)**: data that, when changed, causes the component to re-render.
- **Effect (`useEffect`)**: code that runs after render, used here to fetch data when a screen opens.
- **Props**: inputs passed from parent to child component (e.g. `onLogout`, `onCheckout`).
- **localStorage**: browser key-value storage that survives page refreshes; stores the JWT and display info.
- **Interceptor (Axios)**: a function that runs on every request/response; used to attach the token and to handle expired sessions centrally.

### 3.3 Back-end / Spring concepts

- **Spring Boot**: an opinionated layer over the Spring Framework that auto-configures components based on the
  libraries on the classpath and runs an embedded web server, so a JAR is a complete runnable application.
- **IoC (Inversion of Control) and Dependency Injection (DI)**: objects do not create their dependencies; the Spring
  **container** creates them and *injects* them. This project uses **constructor injection** (e.g. `OrderService`
  receives its repositories through its constructor), which makes dependencies explicit, allows `final` fields and makes
  unit testing easy.
- **Bean**: any object managed by the Spring container (`@Component`, `@Service`, `@RestController`, `@Configuration` + `@Bean`).
- **Layered architecture**: Controller → Service → Repository → Database (see [Section 4.2](#42-back-end-layered-architecture)).
- **DTO (Data Transfer Object)**: a simple object that defines exactly what goes over the wire, separate from the database entity. Prevents leaking fields (like password hashes) and prevents clients from setting fields they shouldn't (like `sellerId`).
- **Java record**: an immutable data class with auto-generated constructor/getters/`equals`; used for all DTOs.
- **Filter**: code that runs before the request reaches a controller. `JwtAuthenticationFilter` reads the token.
- **AOP (Aspect-Oriented Programming)**: adding behaviour across many methods without changing them. Spring uses it for `@Transactional`, `@PreAuthorize` and `@RestControllerAdvice`.

### 3.4 Persistence concepts

- **ORM (Object-Relational Mapping)**: maps Java objects to database rows, so code works with `Product` objects instead of SQL strings.
- **JPA (Jakarta Persistence API)**: the standard Java ORM specification. **Hibernate** is the implementation.
- **Entity**: a class annotated `@Entity` that maps to a table (`Product` → `products`).
- **Repository (Spring Data JPA)**: an interface such as `ProductRepository extends JpaRepository<Product, Long>`.
  Spring generates the implementation, including queries derived from method names
  (`findBySellerIdAndActiveTrueOrderByIdDesc` → `WHERE seller_id = ? AND active = true ORDER BY id DESC`).
- **JPQL**: an object-oriented query language (queries entities, not tables), used for custom `@Query` methods.
- **Persistence context and dirty checking**: inside a transaction, Hibernate tracks loaded entities. If you change a
  field (e.g. `product.setStock(...)`), the `UPDATE` is issued automatically at commit, with no explicit `save()` call.
- **Transaction**: a unit of work that is executed completely or not at all.
- **ACID**:
  - **Atomicity**: all or nothing
  - **Consistency**: constraints hold before and after
  - **Isolation**: concurrent transactions don't see each other's partial work
  - **Durability**: committed data survives crashes
- **`@Transactional`**: Spring annotation that starts a transaction before a method and commits after it (or rolls back on a runtime exception).
- **Pessimistic locking**: lock the row when reading it (`SELECT … FOR UPDATE`) so others must wait. Used in checkout.
- **Optimistic locking**: don't lock; detect conflicts at update time with a version column. (Discussed as an alternative in [Section 9.1](#91-preventing-overselling-under-concurrency).)
- **N+1 query problem**: loading a list (1 query) and then one extra query per element (N queries). Fixed here with batch queries such as `findAllById` and `findByOrderIdIn`.
- **Index**: a data structure (B-tree) that makes lookups by a column fast, at a small cost to writes.
- **Soft delete**: mark a row as inactive instead of physically deleting it.

### 3.5 Security concepts

- **Authentication (AuthN)**: *who are you?* (login with username/password → JWT).
- **Authorization (AuthZ)**: *what are you allowed to do?* (roles, ownership).
- **JWT (JSON Web Token)**: a compact, signed token `header.payload.signature`. The payload carries *claims*
  (username, user id, role, expiry). The signature (HMAC-SHA256 with a server secret) proves the token was issued by
  the server and was not modified. Explained in depth in [Section 6.2](#62-jwt-structure).
- **Stateless authentication**: the server keeps no session; each request carries its token.
- **BCrypt**: a slow, salted, adaptive password-hashing function. "Salted" means identical passwords produce different hashes; "slow/adaptive" means brute-forcing is expensive and the cost can be increased over time.
- **RBAC (Role-Based Access Control)**: permissions are granted to roles (USER, SELLER, ADMIN), and users have roles.
- **IDOR (Insecure Direct Object Reference)**: a vulnerability where changing an id in a request (e.g. `/cart/user/5` → `/cart/user/6`) gives access to someone else's data.
- **CORS (Cross-Origin Resource Sharing)**: a browser rule that blocks JavaScript on one origin (`localhost:5173`) from calling another origin (`localhost:8081`) unless the server explicitly allows it.
- **CSRF (Cross-Site Request Forgery)**: an attack in which a malicious site makes the victim's browser send a request using cookies sent automatically. Not applicable when auth is via an `Authorization` header (see [Section 6.6](#66-why-csrf-protection-is-disabled)).
- **User enumeration**: learning which accounts exist from different error messages. Prevented by a single generic login error.

---

## 4. System Architecture

### 4.1 High-level architecture

```mermaid
flowchart LR
    subgraph Browser["Browser (React SPA, Vite)"]
        UI[Components<br/>Login · ProductList · Cart · Checkout<br/>OrderHistory · Seller & Admin dashboards]
        API[api.js<br/>Axios instance + interceptors]
        LS[(localStorage<br/>JWT + display info)]
        UI --> API
        API <--> LS
    end

    subgraph Server["Spring Boot application (port 8081)"]
        F[Security filter chain<br/>CORS · JwtAuthenticationFilter · URL rules]
        C[Controllers<br/>REST endpoints · @PreAuthorize · @Valid]
        S[Services<br/>business rules · @Transactional]
        R[Repositories<br/>Spring Data JPA]
        X[GlobalExceptionHandler<br/>uniform JSON errors]
        F --> C --> S --> R
        C -.errors.-> X
    end

    DB[(MySQL 8<br/>users · products · cart<br/>orders · order_items)]

    API -- "HTTPS / JSON<br/>Authorization: Bearer &lt;JWT&gt;" --> F
    R -- "JDBC / SQL (Hibernate)" --> DB
```

ASCII version (for whiteboards):

```
 ┌────────────── Browser ──────────────┐        ┌──────────────── Spring Boot API ────────────────┐       ┌─────────┐
 │ React components                    │  JSON  │ Filters: CORS → JWT filter → URL authorization  │  SQL  │  MySQL  │
 │   ↓                                 │ ─────► │   ↓                                             │ ────► │         │
 │ api.js (Axios + interceptors) ──────┼─ JWT ─►│ Controller (@Valid, @PreAuthorize)              │       │ 5 tables│
 │   ↕ localStorage (token)            │ ◄───── │   ↓                                             │ ◄──── │         │
 └─────────────────────────────────────┘        │ Service (@Transactional, rules) → Repository    │       └─────────┘
                                                │ GlobalExceptionHandler → ApiError JSON          │
                                                └─────────────────────────────────────────────────┘
```

### 4.2 Back-end layered architecture

Each layer has **one responsibility** and only talks to the layer directly below it (**separation of concerns**).

| Layer | Package | Responsibility | Must NOT |
|-------|---------|----------------|----------|
| **Security** | `security` | Authenticate the request from the JWT, apply URL-level rules, CORS, password hashing | Contain business logic |
| **Controller** | `controller` | Map HTTP to Java: parse/validate input (`@Valid`), check role (`@PreAuthorize`), call a service, choose the status code | Talk to the database; contain business rules |
| **Service** | `service` | Business rules (stock checks, ownership, state transitions), transactions, DTO assembly | Know about HTTP |
| **Repository** | `repository` | Data access: queries, locks | Contain business rules |
| **Entity** | `entity` | Table mapping, small domain logic (e.g. `OrderStatus.canTransitionTo`) | Be exposed where it would leak data |
| **DTO** | `dto` | Request/response shapes and validation rules | Hold behaviour |
| **Exception** | `exception` | Map exceptions to HTTP responses consistently | — |
| **Config** | `config` | Start-up data seeding | — |

**Why layering matters (interview answer):** each layer can be changed or tested independently. For example, the
service layer could be reused by a GraphQL API or a message consumer without changes, and repositories could move from
MySQL to PostgreSQL with no change to services.

### 4.3 Package structure

```
com.balaji.shoppinghub_backend
├── ShoppinghubBackendApplication.java   @SpringBootApplication entry point
├── config/
│   └── DataSeeder.java                  creates admin (+ optional demo data) at start-up
├── controller/
│   ├── AuthController.java              /api/auth/register, /api/auth/login
│   ├── UserController.java              /api/users/me
│   ├── ProductController.java           /api/products/**
│   ├── CartController.java              /api/cart/**
│   ├── OrderController.java             /api/orders/**
│   ├── AdminController.java             /api/admin/**
│   └── HealthController.java            /api/health
├── dto/                                 Java records: *Request (validated input), *Response (output)
├── entity/
│   ├── User, Product, CartItem, Order, OrderItem   (JPA entities)
│   └── Role, OrderStatus                            (enums; OrderStatus is a state machine)
├── exception/
│   ├── ApiException.java                business error carrying an HTTP status
│   ├── ApiError.java                    the single JSON error shape
│   └── GlobalExceptionHandler.java      @RestControllerAdvice
├── repository/                          Spring Data JPA interfaces
├── security/
│   ├── SecurityConfig.java              filter chain, URL rules, CORS, BCrypt bean
│   ├── JwtAuthenticationFilter.java     reads & verifies Bearer token per request
│   ├── JwtUtil.java                     create/parse JWT
│   └── AuthUser.java                    the authenticated principal (id, username, role)
└── service/
    ├── UserService.java                 register, login, profile, list users
    ├── ProductService.java              catalogue, CRUD with ownership, soft delete
    ├── CartService.java                 cart operations scoped to the caller
    ├── OrderService.java                checkout, cancel, status changes, sales report
    └── AdminService.java                aggregated statistics
```

### 4.4 Lifecycle of one request

Example: a customer clicks **"Add to Cart"**.

```mermaid
sequenceDiagram
    autonumber
    participant B as Browser (ProductList.jsx)
    participant AX as api.js interceptor
    participant SF as Spring Security filters
    participant JF as JwtAuthenticationFilter
    participant CC as CartController
    participant CS as CartService
    participant DB as MySQL

    B->>AX: api.post('/cart/items', {productId: 7, quantity: 1})
    AX->>SF: POST /api/cart/items<br/>Authorization: Bearer eyJ...
    SF->>SF: CORS check (origin allowed?)
    SF->>JF: doFilterInternal()
    JF->>JF: verify signature + expiry<br/>→ AuthUser(id=12, role=USER)
    JF->>SF: SecurityContext = authenticated (ROLE_USER)
    SF->>SF: URL rule: /api/cart/** requires ROLE_USER ✔
    SF->>CC: add(@Valid AddToCartRequest, @AuthenticationPrincipal me)
    CC->>CC: Bean Validation (quantity 1..100) ✔
    CC->>CS: addItem(me.id(), request)
    CS->>DB: SELECT product WHERE id=7
    CS->>CS: product active? requested ≤ stock?
    CS->>DB: SELECT/INSERT/UPDATE cart row (user 12, product 7)
    CS->>DB: SELECT cart lines + products (2 queries total)
    CS-->>CC: CartResponse(items, itemCount, totalAmount)
    CC-->>B: 200 OK + JSON
```

Note what is **not** in the request: the user id. The server takes it from the verified token (step 6). This single
design decision is what makes the API immune to IDOR attacks.

---

## 5. Database Design

### 5.1 Entity-Relationship diagram

```mermaid
erDiagram
    USERS ||--o{ PRODUCTS : "sells (seller_id)"
    USERS ||--o{ CART : "has (user_id)"
    USERS ||--o{ ORDERS : "places (user_id)"
    PRODUCTS ||--o{ CART : "is in (product_id)"
    ORDERS ||--|{ ORDER_ITEMS : "contains (order_id)"
    PRODUCTS ||--o{ ORDER_ITEMS : "is bought as (product_id)"

    USERS {
        BIGINT id PK
        VARCHAR username UK "3-50 chars"
        VARCHAR email UK "lower-cased"
        VARCHAR password "BCrypt hash"
        VARCHAR role "ADMIN | SELLER | USER"
        DATETIME created_at
    }
    PRODUCTS {
        BIGINT id PK
        VARCHAR name
        TEXT description
        DECIMAL price "10,2"
        INT stock
        VARCHAR image_url
        VARCHAR category "indexed"
        BIGINT seller_id "indexed, -> users.id"
        BOOLEAN active "soft delete, default true"
        DATETIME created_at
        DATETIME updated_at
    }
    CART {
        BIGINT id PK
        BIGINT user_id "-> users.id"
        BIGINT product_id "-> products.id"
        INT quantity
        DATETIME added_at
    }
    ORDERS {
        BIGINT id PK
        BIGINT user_id "indexed, -> users.id"
        DECIMAL total_amount "10,2"
        VARCHAR status "PENDING..CANCELLED"
        DATETIME order_date
        TEXT shipping_address
    }
    ORDER_ITEMS {
        BIGINT id PK
        BIGINT order_id "indexed, -> orders.id"
        BIGINT product_id "-> products.id"
        VARCHAR product_name "snapshot"
        INT quantity
        DECIMAL price "10,2 snapshot"
    }
```

### 5.2 Tables

**`users`**: every account.

| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT | PK, auto-increment | |
| username | VARCHAR(50) | NOT NULL, UNIQUE | letters, digits, `_`, `.` |
| email | VARCHAR(100) | NOT NULL, UNIQUE | stored lower-case |
| password | VARCHAR(255) | NOT NULL | BCrypt hash (`$2a$10$…`), never plain text, never serialized to JSON (`@JsonIgnore`) |
| role | VARCHAR(20) | NOT NULL | enum stored as **string** |
| created_at | DATETIME | | set by `@PrePersist` |

**`products`**: the catalogue.

| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT | PK | |
| name | VARCHAR(255) | NOT NULL | |
| description | TEXT | | |
| price | DECIMAL(10,2) | NOT NULL | `BigDecimal` in Java |
| stock | INT | NOT NULL | decremented at checkout, restored on cancel |
| image_url | VARCHAR(1000) | | URL or data-URI |
| category | VARCHAR(255) | NOT NULL, **indexed** | |
| seller_id | BIGINT | NOT NULL, **indexed** | owner |
| active | BOOLEAN | NOT NULL, DEFAULT TRUE | soft-delete flag |
| created_at / updated_at | DATETIME | | `@PrePersist` / `@PreUpdate` |

**`cart`**: one row per (customer, product).

| Column | Type | Constraints |
|---|---|---|
| id | BIGINT | PK |
| user_id | BIGINT | NOT NULL |
| product_id | BIGINT | NOT NULL |
| quantity | INT | NOT NULL |
| added_at | DATETIME | |
| — | — | **UNIQUE (user_id, product_id)** (`uk_cart_user_product`) |

**`orders`**: order header.

| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT | PK | |
| user_id | BIGINT | NOT NULL, **indexed** | customer |
| total_amount | DECIMAL(10,2) | NOT NULL | computed by server |
| status | VARCHAR(20) | NOT NULL | `OrderStatus` enum as string |
| order_date | DATETIME | | |
| shipping_address | TEXT | | |

The table is named `orders`, not `order`, because `ORDER` is a reserved SQL keyword.

**`order_items`**: order lines.

| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT | PK | |
| order_id | BIGINT | NOT NULL, **indexed** | |
| product_id | BIGINT | NOT NULL | |
| product_name | VARCHAR(255) | | **snapshot** at purchase time |
| quantity | INT | NOT NULL | |
| price | DECIMAL(10,2) | NOT NULL | **unit price snapshot** at purchase time |

### 5.3 Equivalent DDL (MySQL)

Hibernate generates the schema from the entities (`ddl-auto=update`); this is the equivalent SQL, useful for
understanding and for writing migrations:

```sql
CREATE TABLE users (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  username    VARCHAR(50)  NOT NULL UNIQUE,
  email       VARCHAR(100) NOT NULL UNIQUE,
  password    VARCHAR(255) NOT NULL,
  role        VARCHAR(20)  NOT NULL,
  created_at  DATETIME(6)
);

CREATE TABLE products (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(255)   NOT NULL,
  description TEXT,
  price       DECIMAL(10,2)  NOT NULL,
  stock       INT            NOT NULL,
  image_url   VARCHAR(1000),
  category    VARCHAR(255)   NOT NULL,
  seller_id   BIGINT         NOT NULL,
  active      BOOLEAN        NOT NULL DEFAULT TRUE,
  created_at  DATETIME(6),
  updated_at  DATETIME(6),
  INDEX idx_products_seller (seller_id),
  INDEX idx_products_category (category)
);

CREATE TABLE cart (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL,
  product_id  BIGINT NOT NULL,
  quantity    INT    NOT NULL,
  added_at    DATETIME(6),
  CONSTRAINT uk_cart_user_product UNIQUE (user_id, product_id)
);

CREATE TABLE orders (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id          BIGINT        NOT NULL,
  total_amount     DECIMAL(10,2) NOT NULL,
  status           VARCHAR(20)   NOT NULL,
  order_date       DATETIME(6),
  shipping_address TEXT,
  INDEX idx_orders_user (user_id)
);

CREATE TABLE order_items (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id      BIGINT        NOT NULL,
  product_id    BIGINT        NOT NULL,
  product_name  VARCHAR(255),
  quantity      INT           NOT NULL,
  price         DECIMAL(10,2) NOT NULL,
  INDEX idx_order_items_order (order_id)
);
```

### 5.4 Design decisions (be ready to defend these)

1. **Money is `DECIMAL(10,2)` / `BigDecimal`, never `double`.** Binary floating point cannot represent 0.1 exactly
   (`0.1 + 0.2 = 0.30000000000000004`). Rounding errors in money are unacceptable.
2. **Enums stored as strings** (`@Enumerated(EnumType.STRING)`). With the default `ORDINAL`, inserting a new enum
   constant in the middle would silently change the meaning of existing rows. Strings are also readable in SQL.
3. **Snapshots in `order_items`.** An order is a historical record of a contract. If the seller later changes the
   price from ₹100 to ₹999, the customer's invoice must still say ₹100. So the unit price and product name are copied
   at checkout.
4. **Soft delete for products.** Old orders reference product ids. Physically deleting the product would orphan those
   references and break history; setting `active=false` hides it from the catalogue but keeps history intact. The
   product is also removed from all carts.
5. **Unique constraint on `cart(user_id, product_id)`.** The database guarantees one line per product per customer;
   "add again" increments the quantity.
6. **Indexes** on the columns used in `WHERE` clauses of frequent queries: `products.seller_id` (seller dashboard),
   `products.category` (filter), `orders.user_id` (order history), `order_items.order_id` (order details).
   Primary keys and unique columns are indexed automatically.
7. **Id references instead of JPA object relationships.** Entities hold `Long userId` / `Long productId` rather than
   `@ManyToOne User user`. Trade-off:
   - **Pros**: simple, predictable SQL; no lazy-loading surprises (`LazyInitializationException`); no infinite JSON
     recursion; aggregates (Order + OrderItems) stay loosely coupled.
   - **Cons**: Hibernate does not generate foreign-key constraints, so referential integrity is enforced in the service
     layer (soft delete means referenced rows are never removed).
   - **Production improvement**: manage the schema with **Flyway** migrations and add explicit `FOREIGN KEY` constraints.
8. **Normalization.** The schema is in **3NF**: every non-key column depends only on its table's key. The snapshot
   columns in `order_items` look like duplication, but they are deliberate. They record a *different fact* (the price
   *at the time of sale*), not the current price.

---

## 6. Security Design

### 6.1 Authentication flow (login)

```mermaid
sequenceDiagram
    autonumber
    participant U as User
    participant FE as React (Login.jsx)
    participant API as AuthController / UserService
    participant DB as MySQL

    U->>FE: enter username/email + password
    FE->>API: POST /api/auth/login {usernameOrEmail, password}
    API->>DB: find user by username, else by email
    alt user not found OR BCrypt.matches() fails
        API-->>FE: 401 {"message":"Invalid username/email or password"}
    else credentials valid
        API->>API: JwtUtil.generateToken(user)<br/>claims: sub, uid, role, iat, exp (HS256)
        API-->>FE: 200 {token, userId, username, role, expiresInMs}
        FE->>FE: saveAuthData() → localStorage
        FE->>FE: render dashboard for role
    end
    Note over FE,API: Every later request: Authorization: Bearer <token>
```

Registration (`POST /api/auth/register`) validates input and rejects `role=ADMIN` with **403**. It also rejects a
duplicate username or email with **409**, hashes the password with BCrypt and returns the user **without** the password.

### 6.2 JWT structure

A token looks like `xxxxx.yyyyy.zzzzz`:

```
Header  (Base64URL)  {"alg":"HS256"}
Payload (Base64URL)  {"sub":"demo_user","uid":3,"role":"USER","iat":1764750000,"exp":1764836400}
Signature            HMACSHA256(base64url(header) + "." + base64url(payload), SECRET)
```

- The payload is only **encoded**, not encrypted: anyone can read it. **Never put secrets in a JWT.**
- Integrity comes from the **signature**. If a user edits `"role":"USER"` to `"ADMIN"`, the signature no longer matches
  and `JwtUtil.parseToken` throws, so the request is treated as anonymous and gets **401**. (This is tested in `JwtUtilTest`.)
- The **secret** comes from the `JWT_SECRET` environment variable and must be at least 32 bytes (256 bits) for HS256.
  The application **refuses to start** with a shorter secret.
- **Expiry** (`exp`) defaults to 24 hours. The front end also reads `exp` to log the user out proactively.

### 6.3 The security filter chain

```
Incoming request
  │
  ├─► CorsFilter ..................... is the Origin allowed? answers OPTIONS pre-flights
  ├─► JwtAuthenticationFilter ........ "Authorization: Bearer <jwt>" → verify → AuthUser → SecurityContext
  │                                    (missing/invalid token → stays anonymous; no exception thrown here)
  ├─► AuthorizationFilter ............ URL rules from SecurityConfig:
  │       /api/auth/**, /api/health, GET /api/products, GET /api/products/{id}  → permitAll
  │       /api/admin/**                                                        → ROLE_ADMIN
  │       /api/cart/**                                                         → ROLE_USER
  │       everything else                                                      → authenticated
  │     (anonymous → 401 JSON via authenticationEntryPoint; wrong role → 403 JSON via accessDeniedHandler)
  ▼
DispatcherServlet → Controller (@PreAuthorize checked here) → Service (ownership checked here)
```

**Note on Spring's default user.** With Spring Security on the classpath, Boot normally creates an in-memory user and
logs `Using generated security password: …`. ShoppingHub authenticates through its own `UserService` + JWT filter, so
`ShoppinghubBackendApplication` excludes `UserDetailsServiceAutoConfiguration`. The default user is never created and
there is no unused password lying around.

### 6.4 Three levels of authorization (defence in depth)

| Level | Where | Example |
|---|---|---|
| **1. URL rules** | `SecurityConfig` | Anything under `/api/admin/**` needs `ROLE_ADMIN` |
| **2. Method rules** | `@PreAuthorize` on controller methods | `POST /api/products` needs `hasRole('SELLER')`; `GET /api/orders` needs `hasRole('ADMIN')` |
| **3. Ownership / data rules** | Service layer | A seller may update a product **only if `product.sellerId == me.id`** (admins excepted); a customer may read an order **only if `order.userId == me.id`** |

Level 3 is what roles alone cannot express: two sellers have the *same role*, but must not edit *each other's* products.

### 6.5 Threats and mitigations

| Threat | Mitigation in ShoppingHub |
|---|---|
| Password database leak | BCrypt (salted, slow) hashes; plain passwords never stored or logged |
| Brute-force / credential stuffing | BCrypt makes each guess expensive (production: add rate limiting / account lockout) |
| User enumeration | Same 401 message for "no such user" and "wrong password" |
| Privilege escalation via registration | `role=ADMIN` rejected; admin created only by the start-up seeder |
| Token tampering | HMAC-SHA256 signature verified on every request |
| Stolen token reuse | Short expiry (24 h, configurable); HTTPS in production; logout clears client storage |
| IDOR (accessing others' data) | User id **always** taken from the token; repository lookups scoped by user (`findByIdAndUserId`); foreign orders answer **404** (existence not revealed) |
| Mass assignment (client setting `sellerId`, `price`, `total`) | Request DTOs contain only allowed fields; owner/price/total set by the server |
| Price manipulation | Totals computed server-side from DB prices inside the checkout transaction |
| Sensitive data exposure | `UserResponse` DTO has no password; `@JsonIgnore` on the entity field as a second guard; generic 500 messages (stack traces only in server logs) |
| Malformed / malicious input | Bean Validation on all request bodies; JPA uses parameterized queries (**no SQL injection**) |
| Cross-origin abuse | CORS allow-list from configuration (`CORS_ALLOWED_ORIGINS`) |
| XSS | React escapes all rendered values by default (no `dangerouslySetInnerHTML`) |
| Secrets in source control | DB password, JWT secret and admin password come from environment variables / git-ignored local file |

### 6.6 Why CSRF protection is disabled

CSRF works because browsers **automatically** attach cookies to requests, even ones triggered by a malicious site.
ShoppingHub does not authenticate with cookies. The token is in `localStorage` and must be **explicitly** added to the
`Authorization` header by our JavaScript. A malicious site cannot read our `localStorage` (same-origin policy), so it
cannot forge an authenticated request. Hence CSRF protection is unnecessary, and disabling it is the standard
configuration for stateless bearer-token APIs.

### 6.7 localStorage vs HttpOnly cookie (trade-off question)

| | localStorage + Authorization header (used) | HttpOnly cookie |
|---|---|---|
| XSS can steal the token | Yes (mitigated by React's escaping) | No (JS cannot read it) |
| CSRF risk | No | Yes (needs CSRF tokens / SameSite) |
| Works across domains / mobile apps | Easily | Harder |
| Simplicity | High | Medium |

For a production system a common hardening is: short-lived access token in memory + refresh token in an HttpOnly,
`SameSite=Strict` cookie.

### 6.8 Is the role in localStorage a security risk?

No. The front end uses `userRole` from localStorage **only to decide which dashboard to render**. A user who edits
it to `ADMIN` would see the admin screens, but every admin API call would return **403**, because the server checks
the role from the signed token. *The front end is for user experience; the back end is the security boundary.*

---

## 7. REST API Reference

Base URL: `http://localhost:8081/api`. All bodies are JSON. Authenticated endpoints need
`Authorization: Bearer <token>`.

### 7.1 Endpoint summary

| # | Method | Path | Access | Success | Description |
|---|---|---|---|---|---|
| 1 | POST | `/auth/register` | Public | 201 | Create USER or SELLER account |
| 2 | POST | `/auth/login` | Public | 200 | Returns JWT |
| 3 | GET | `/users/me` | Authenticated | 200 | Own profile |
| 4 | GET | `/products?category=&search=` | Public | 200 | Active products, newest first |
| 5 | GET | `/products/{id}` | Public | 200 | One active product |
| 6 | GET | `/products/mine` | SELLER | 200 | Seller's own active products |
| 7 | POST | `/products` | SELLER | 201 | Create product (owner = caller) |
| 8 | PUT | `/products/{id}` | Owner SELLER or ADMIN | 200 | Update product |
| 9 | DELETE | `/products/{id}` | Owner SELLER or ADMIN | 204 | Soft delete + remove from carts |
| 10 | GET | `/cart` | USER | 200 | Cart with joined product data and total |
| 11 | POST | `/cart/items` | USER | 200 | Add product (merges quantity) |
| 12 | PUT | `/cart/items/{itemId}` | USER (own line) | 200 | Set quantity |
| 13 | DELETE | `/cart/items/{itemId}` | USER (own line) | 200 | Remove line |
| 14 | DELETE | `/cart` | USER | 204 | Empty cart |
| 15 | POST | `/orders` | USER | 201 | Checkout |
| 16 | GET | `/orders/my` | USER | 200 | Own orders with items |
| 17 | GET | `/orders/{id}` | Owner or ADMIN | 200 | One order |
| 18 | PUT | `/orders/{id}/cancel` | Owner USER or ADMIN | 200 | Cancel (if PENDING/CONFIRMED) + restock |
| 19 | GET | `/orders/sales` | SELLER | 200 | Order lines for the seller's products |
| 20 | GET | `/orders` | ADMIN | 200 | All orders |
| 21 | PUT | `/orders/{id}/status` | ADMIN | 200 | Change status (validated transition) |
| 22 | GET | `/admin/stats` | ADMIN | 200 | Dashboard aggregates |
| 23 | GET | `/admin/users` | ADMIN | 200 | All users (no passwords) |
| 24 | GET | `/health` | Public | 200 | `{"status":"UP"}` |

### 7.2 Examples

**Register**
```http
POST /api/auth/register
{"username":"priya","email":"priya@example.com","password":"Secret@123","role":"USER"}
```
```json
201 Created
{"id":4,"username":"priya","email":"priya@example.com","role":"USER","createdAt":"2026-12-03T12:01:44"}
```

**Login**
```http
POST /api/auth/login
{"usernameOrEmail":"priya","password":"Secret@123"}
```
```json
200 OK
{"token":"eyJhbGciOiJIUzI1NiJ9...","userId":4,"username":"priya","role":"USER","expiresInMs":86400000}
```

**Add to cart**
```http
POST /api/cart/items
Authorization: Bearer eyJ...
{"productId":2,"quantity":2}
```
```json
200 OK
{
  "items":[{"id":1,"productId":2,"name":"Smart Watch","description":"...","imageUrl":"...",
            "price":3999.00,"quantity":2,"stock":15,"subtotal":7998.00}],
  "itemCount":1,
  "totalAmount":7998.00
}
```

**Checkout**
```http
POST /api/orders
Authorization: Bearer eyJ...
{"shippingAddress":"12 MG Road, Bengaluru 560001"}
```
```json
201 Created
{"id":1,"userId":4,"username":"priya","totalAmount":7998.00,"status":"PENDING","cancellable":true,
 "orderDate":"2026-12-03T12:05:10","shippingAddress":"12 MG Road, Bengaluru 560001",
 "items":[{"id":1,"productId":2,"name":"Smart Watch","imageUrl":"...","quantity":2,"price":3999.00,"subtotal":7998.00}]}
```

**Admin changes status**
```http
PUT /api/orders/1/status
{"status":"CONFIRMED"}
```

**Error format** (every error has the same shape):
```json
400 Bad Request
{"timestamp":"2026-12-03T12:07:00","status":400,"error":"Bad Request","message":"Validation failed",
 "path":"/api/products","fieldErrors":{"price":"must be greater than or equal to 0.01","name":"must not be blank"}}
```
```json
409 Conflict
{"timestamp":"...","status":409,"error":"Conflict","message":"Insufficient stock for Smart Watch (available: 1)","path":"/api/orders"}
```

---

## 8. Workflows (End-to-End Flows)

### 8.1 Customer journey overview

```mermaid
flowchart LR
    A[Register] --> B[Login → JWT]
    B --> C[Browse / search / filter]
    C --> D[Add to cart<br/>stock checked]
    D --> E[Review cart<br/>change qty / remove]
    E --> F[Checkout<br/>shipping address]
    F --> G[Order PENDING<br/>stock reduced, cart emptied]
    G --> H{Shipped yet?}
    H -- No --> I[Customer may cancel<br/>stock restored]
    H -- Yes --> J[Track until DELIVERED]
```

### 8.2 Checkout (the most important flow)

```mermaid
sequenceDiagram
    autonumber
    participant FE as Checkout.jsx
    participant OC as OrderController
    participant OS as OrderService (@Transactional)
    participant DB as MySQL (InnoDB)

    FE->>OC: POST /api/orders {shippingAddress}
    OC->>OS: placeOrder(me.id, address)
    OS->>DB: BEGIN
    OS->>DB: SELECT * FROM cart WHERE user_id=?
    alt cart empty
        OS-->>FE: 400 "Your cart is empty" (ROLLBACK)
    end
    OS->>OS: sort lines by product_id (consistent lock order)
    loop each cart line
        OS->>DB: SELECT * FROM products WHERE id=? FOR UPDATE
        Note right of DB: row locked until COMMIT<br/>other checkouts for this product wait
        OS->>OS: active? stock ≥ quantity? add price×qty to total
    end
    alt any product unavailable / insufficient
        OS-->>FE: 400/409 with message (ROLLBACK — nothing written)
    end
    OS->>DB: INSERT orders (total computed on server, status PENDING)
    OS->>DB: INSERT order_items (name + price snapshots)
    OS->>DB: UPDATE products SET stock = stock - qty (dirty checking)
    OS->>DB: DELETE FROM cart WHERE user_id=?
    OS->>DB: COMMIT (locks released)
    OS-->>FE: 201 OrderResponse
```

**Guarantees:**

- **All-or-nothing**: if the second of three products is out of stock, the first product's stock is *not* reduced, no order exists, and the cart is kept. This is tested in `checkoutFailsAtomicallyWhenStockRanOut`.
- **No overselling**: two simultaneous buyers of the last unit are serialized by the row lock; exactly one succeeds. This is tested in `concurrentCheckoutsNeverOversell`.
- **No price tampering**: the client sends only the address; prices come from the locked product rows.

### 8.3 Order lifecycle (state machine)

```mermaid
stateDiagram-v2
    [*] --> PENDING : customer checks out
    PENDING --> CONFIRMED : admin
    PENDING --> CANCELLED : customer or admin (restock)
    CONFIRMED --> SHIPPED : admin
    CONFIRMED --> CANCELLED : customer or admin (restock)
    SHIPPED --> DELIVERED : admin
    DELIVERED --> [*]
    CANCELLED --> [*]
```

The allowed transitions are defined in one place, `OrderStatus.ALLOWED`. Any illegal move (e.g. `PENDING → DELIVERED`,
`SHIPPED → CANCELLED`, `CANCELLED → anything`) returns **400**. The admin UI only shows buttons for legal next states,
and the server enforces the same rules independently. Cancelling locks the affected product rows and adds the
quantities back to stock in the same transaction.

### 8.4 Seller product management

1. Seller logs in and sees **My Products** (`GET /api/products/mine`).
2. **Add**: the form posts `name, description, price, stock, category, imageUrl`. The server sets `sellerId` from the token and validates every field.
3. **Edit**: `PUT /api/products/{id}`. The server verifies the caller owns the product (else 403).
4. **Delete**: `DELETE /api/products/{id}`. This is a soft delete: the product leaves the catalogue and all carts, but existing orders keep their snapshot.
5. **Orders & Sales** tab: `GET /api/orders/sales` lists every order line containing the seller's products, with totals that exclude cancelled orders.

### 8.5 Admin workflow

1. **Overview**: `GET /api/admin/stats`. Revenue (sum of non-cancelled orders, computed with SQL `SUM`), counts of users by role, active products, and orders per status shown as a bar chart.
2. **Orders**: lists all orders with customer name and items, plus a status filter. Buttons move each order to its legal next states.
3. **Products**: lists the whole catalogue; the admin can remove any listing (moderation).
4. **Users**: lists all accounts with role and join date (no passwords).

### 8.6 Session handling on the front end

- On app load, `isLoggedIn()` checks that a token exists **and** that its `exp` claim is in the future. Expired tokens are cleared.
- If any API call returns **401** while a token is stored (expired, tampered with, or signed with a rotated secret), the Axios response interceptor clears storage and fires an `auth:expired` event; `App.jsx` listens for it and returns the user to the login screen.

---

## 9. Key Design Challenges and Solutions

These are the "hard parts" of the project and the best material for interview discussions.

### 9.1 Preventing overselling under concurrency

**Problem (race condition).** Stock = 1. Customers A and B check out at the same moment:

```
A: read stock = 1  → OK
B: read stock = 1  → OK
A: write stock = 0, create order
B: write stock = 0, create order      ← two orders for one unit (lost update)
```

**Solution: pessimistic locking.** `ProductRepository.findByIdForUpdate` is annotated
`@Lock(LockModeType.PESSIMISTIC_WRITE)`, which generates `SELECT … FOR UPDATE`. The first transaction locks the row;
the second **waits** until the first commits, then reads `stock = 0` and fails with 409.

**Deadlock prevention.** If A locks product 1 then 2, while B locks 2 then 1, each waits for the other forever
(deadlock). The service **sorts cart lines by product id** before locking, so every transaction acquires locks in the
same global order, which makes a circular wait impossible.

**Alternatives considered:**

| Approach | How | Pros | Cons |
|---|---|---|---|
| **Pessimistic lock** (chosen) | `SELECT … FOR UPDATE` | Simple, deterministic, no retries | Holds locks for the transaction; contention on hot products |
| Optimistic lock | `@Version` column; update fails if the version changed | No locks, great when conflicts are rare | Caller must retry on `OptimisticLockException` |
| Atomic conditional update | `UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ?` and check rows affected | Single statement, very fast | Logic moves into SQL; still need the rest of the transaction |
| Distributed lock / queue | Redis lock or a serialized order queue | Works across many DB shards | Much more infrastructure |

Checkout is a short transaction and conflicts are rare but expensive (a wrong order), so pessimistic locking is a good fit.

### 9.2 Atomic checkout

The order header, order lines, stock updates and cart deletion must succeed **together**. `@Transactional` wraps
`placeOrder`. Any `RuntimeException` (our `ApiException` included) triggers a rollback. Validation for **every** line
happens **before** any write, so failures are cheap and nothing is half-written.

*Interview follow-up:* `@Transactional` works through a Spring **proxy**, so it applies only when the method is called
from *outside* the bean. A call from another method of the same class (`this.placeOrder()`) bypasses the proxy, and no
transaction starts. By default it rolls back on **unchecked** exceptions only.

### 9.3 IDOR / broken object-level authorization

**Before the review:** `GET /api/cart/user/{userId}` and `POST /api/orders/place {"userId": …}` trusted the client,
so anyone could read or modify any user's cart and orders.
**After:** no endpoint accepts a user id. Controllers get `@AuthenticationPrincipal AuthUser me` from the verified
JWT, services query with `me.id()`, and repository methods are ownership-scoped (`findByIdAndUserId`). Accessing another
user's order returns **404**, not 403, so the attacker cannot even learn that the order exists.

### 9.4 Keeping order history correct

If order lines only stored `productId`, then renaming, re-pricing or deleting a product would change or break past
orders. **Solution:** snapshot `product_name` and `price` into `order_items` at checkout, and soft-delete products.
Tested in `orderHistoryKeepsNameAndPriceSnapshotAfterProductChanges`.

### 9.5 The N+1 query problem

**Before:** the cart screen fetched the cart, then made **one HTTP request per product**. 20 items meant 21 HTTP
calls, each with its own SQL query.
**After:** `GET /api/cart` returns lines already joined with product data, using **2 SQL queries** total (cart lines +
`findAllById` for products). `OrderService.toResponses` builds any number of orders with **3 extra queries**
(items via `findByOrderIdIn`, products, usernames), regardless of how many orders there are.

### 9.6 Money correctness

- `BigDecimal` everywhere, `DECIMAL(10,2)` in SQL.
- Totals computed on the server from current DB prices; the client never sends a price or total.
- Displayed with `Intl.NumberFormat('en-IN', {currency: 'INR'})` (e.g. `₹2,499.00`).

### 9.7 Consistent, safe error handling

A single `@RestControllerAdvice` converts every exception into the same `ApiError` JSON. Business errors carry their
HTTP status (`ApiException.conflict(...)`); validation errors list each field; unexpected errors are logged with the
stack trace but return a generic message (no internal details leak). The front end's `getErrorMessage()` shows the
server's message directly to the user.

### 9.8 Secrets and configuration

The original code committed the database password and JWT secret. Now all secrets are read from environment variables
(`${DB_PASSWORD:…}`), with an optional git-ignored `application-local.properties` for local development. The JWT
secret is validated for length at start-up (**fail fast**). *Note: a secret that was ever committed stays in git
history. It must be **rotated** (changed), not just removed.*

### 9.9 Bootstrapping the admin

Allowing `role=ADMIN` at registration would let anyone take over the platform. Instead, `DataSeeder` (a
`CommandLineRunner`) creates the admin from configuration at start-up if it doesn't exist. It is **idempotent**
(safe to run on every start).

---

## 10. Front-End Design

### 10.1 Component tree

```
main.jsx
└── App.jsx                        decides: Login/Register (logged out) or a dashboard by role
    ├── Login.jsx                  POST /auth/login → saveAuthData
    ├── UserRegistration.jsx       POST /auth/register (USER or SELLER only)
    ├── UserDashboard.jsx          tabs ─┬─ ProductList.jsx   catalogue, search, category filter, add to cart
    │                                    ├─ Cart.jsx          quantities, remove, totals
    │                                    ├─ Checkout.jsx      shipping address → POST /orders
    │                                    ├─ OrderHistory.jsx  expandable orders, cancel button
    │                                    └─ AccountPanel.jsx  GET /users/me, logout
    ├── SellerDashboard.jsx        tabs ─┬─ SellerProductList.jsx ── ProductForm.jsx (create / edit)
    │                                    ├─ SellerSales.jsx   sales report
    │                                    └─ AccountPanel.jsx
    └── AdminDashboard.jsx         tabs ─┬─ Overview          stats cards + orders-by-status chart
                                         ├─ OrdersAdmin       all orders, status transitions
                                         ├─ ProductsAdmin     moderation
                                         └─ UsersAdmin        user list
Shared modules: api.js (HTTP client) · authUtils.js (token storage) · format.js (₹ / dates / image fallback) · styles.js
```

### 10.2 Key decisions

- **Central API client (`api.js`).** One Axios instance with:
  - the base URL from `VITE_API_URL` (no hard-coded URLs scattered across components),
  - a request interceptor that adds the `Authorization` header,
  - a response interceptor that handles 401 globally,
  - `getErrorMessage()` to turn the server's `ApiError` into readable text.
- **State management with React hooks only.** The app's shared state is tiny (who is logged in), so `useState` in
  `App.jsx` plus props is enough. Redux or Context would add complexity without benefit at this size. *If asked:*
  you would introduce Context/Redux/Zustand when many distant components need the same changing data (e.g. a cart
  badge in the header).
- **Tab-based navigation instead of React Router.** It's simple and works for a dashboard UI. The trade-off is no
  deep links or browser back button per screen. Adding `react-router` is a listed enhancement.
- **Server is the source of truth.** After every cart mutation the server returns the updated cart, which the UI
  renders directly, so totals can never drift from what checkout will charge.
- **The UI mirrors server rules, the server enforces them.** For example, the admin UI shows only legal status
  buttons, the "Add to Cart" button is disabled at zero stock, and the registration form doesn't offer Admin, but the
  API enforces each rule regardless.
- **Offline-safe images.** The demo catalogue uses inline SVG data URIs, and broken image URLs fall back to a local
  SVG placeholder (`handleImageError`), so no third-party image service is required.

---

## 11. Error Handling and Validation

### 11.1 Validation rules (server side)

| Request | Rules |
|---|---|
| `RegisterRequest` | username 3–50 chars, `[A-Za-z0-9_.]`; valid email ≤ 100; password 6–100; role ∈ {USER, SELLER} (ADMIN → 403) |
| `LoginRequest` | both fields non-blank |
| `ProductRequest` | name required ≤ 255; price ≥ 0.01 with ≤ 8 integer and 2 fraction digits; stock ≥ 0; category required; description ≤ 5000; imageUrl ≤ 1000 |
| `AddToCartRequest` / `UpdateQuantityRequest` | quantity 1–100; productId required; plus a **business** check: quantity ≤ stock |
| `PlaceOrderRequest` | address 5–500 chars |
| `UpdateOrderStatusRequest` | valid enum value; plus a **business** check: legal transition |

**Two kinds of validation:** *syntactic* (shape and format, declared on the DTO and checked by `@Valid`) and
*semantic/business* (needs the database: stock, ownership, uniqueness, state transitions, checked in services).

### 11.2 Exception-to-status mapping

| Exception | Status | Example |
|---|---|---|
| `MethodArgumentNotValidException` | 400 + `fieldErrors` | blank product name |
| `HttpMessageNotReadableException` | 400 | malformed JSON, unknown enum value `"BOGUS"` |
| `ApiException.badRequest` | 400 | empty cart, illegal status change |
| no/invalid token (entry point) | 401 | missing `Authorization` header |
| `ApiException.unauthorized` | 401 | wrong password |
| `ApiException.forbidden` / `AccessDeniedException` | 403 | seller editing another seller's product |
| `ApiException.notFound` | 404 | unknown product, someone else's order |
| `ApiException.conflict` | 409 | duplicate username, insufficient stock at checkout |
| `DataIntegrityViolationException` | 409 | a DB unique constraint fires (two simultaneous registrations of the same username) |
| Spring MVC `ErrorResponse` exceptions | their own status | wrong HTTP method → **405**, unsupported `Content-Type` → **415**, missing request parameter → 400 |
| anything else | 500 (generic message, logged) | unexpected bug |

---

## 12. Testing Strategy

### 12.1 Test pyramid

```
          ▲  Browser E2E (manual / Playwright run during review): 16 UI scenarios
         ▲▲▲  Live HTTP smoke test against running server: 24 checks
       ▲▲▲▲▲▲▲  Integration tests (MockMvc + H2, full Spring context): 32 tests
     ▲▲▲▲▲▲▲▲▲▲▲  Unit tests (JwtUtil, OrderStatus): 8 tests
```

The automated suite (`./mvnw test`) contains **40 tests** and needs no MySQL: the test profile
(`src/test/resources/application.properties`) uses an in-memory H2 database in MySQL compatibility mode.

### 12.2 What is covered

| Test class | Type | Scenarios |
|---|---|---|
| `JwtUtilTest` | Unit | round-trip claims; tampered signature rejected; token from another secret rejected; expired token rejected; short secret fails fast |
| `OrderStatusTest` | Unit | legal transitions; illegal jumps; cancellable states |
| `AuthIntegrationTest` | Integration | BCrypt storage and no password in response; ADMIN self-registration blocked; duplicate username/email → 409; field-level validation errors; login by username or email; identical 401 for unknown user and wrong password; protected endpoint without/with invalid/valid token; admin seeded at start-up |
| `ProductIntegrationTest` | Integration | public catalogue vs seller-only create; `sellerId` in body ignored; invalid product → 400; seller can't touch a rival's product but admin can; `/mine`; soft delete removes from catalogue and carts; search and category filters; seller sales report |
| `CartAndOrderIntegrationTest` | Integration | full checkout (merge quantities, totals with decimals, stock decrement, cart cleared); snapshot after product edit/delete; add beyond stock → 400; **atomic rollback** when stock ran out; empty-cart checkout; **IDOR attempts on cart and orders → 404**; sellers/admins have no cart; cancel restores stock, shipped orders not cancellable; **two threads racing for the last unit → exactly one order** |
| `ErrorHandlingIntegrationTest` | Integration | wrong HTTP method → 405, unsupported content type → 415, unknown endpoint → 404, malformed JSON → 400, all with the standard `ApiError` body (never a 500) |
| `AdminIntegrationTest` | Integration | admin endpoints forbidden for USER/SELLER and 401 when anonymous; stats values; users list without passwords; order list with usernames; status-transition validation; cancelled orders excluded from revenue; health endpoint |

### 12.3 How to run

```bash
cd backend/shoppinghub-backend
./mvnw test                        # all 40 tests   (Windows PowerShell: .\mvnw.cmd test)
./mvnw test -Dtest=CartAndOrderIntegrationTest   # one class

cd frontend/shopping-hub-frontend
npm run lint                       # ESLint (0 warnings)
npm run build                      # production build
```

### 12.4 Manual test checklist (for a demo)

1. Start backend (`-Dspring-boot.run.profiles=h2` for zero setup) and frontend.
2. Log in as `demo_user / User@123`, search "watch", add Smart Watch twice, open the cart and press **+**, then check out.
3. Open **My Orders**, expand the order, then cancel it. The status becomes CANCELLED and the stock returns.
4. Log in as `demo_seller / Seller@123`, add a product, then open **Orders & Sales**.
5. Log in as `admin / Admin@123`: Overview stats, then move an order PENDING → CONFIRMED → SHIPPED → DELIVERED.
6. Security demo: in the browser devtools, change `userRole` in localStorage to `ADMIN` as `demo_user`. The admin screen renders, but its data calls return 403.

---

## 13. Setup, Configuration and Deployment

### 13.1 Running locally

See the [README](../README.md#running-locally) for step-by-step commands. Summary:

| Mode | Command | Database |
|---|---|---|
| Demo (no MySQL) | `./mvnw spring-boot:run -Dspring-boot.run.profiles=h2` · PowerShell: `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"` | in-memory H2, reset on restart |
| Normal | `./mvnw spring-boot:run` | MySQL `shopping_hub_db` (auto-created) |
| Front end | `npm install && npm run dev` | — (calls `VITE_API_URL`) |

### 13.2 Configuration (externalized, 12-factor style)

All configuration is in `application.properties` with `${ENV_VAR:default}` placeholders. Precedence from highest to
lowest: command-line args / environment variables → active profile file (`application-h2.properties`) →
`application-local.properties` (git-ignored, imported by `application.properties`) → `application.properties` defaults.
So a value in the `h2` profile wins over your local file, and an environment variable wins over everything.

| Property | Env var | Meaning |
|---|---|---|
| `spring.datasource.url/username/password` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection |
| `app.jwt.secret` | `JWT_SECRET` | HS256 key (≥ 32 bytes) |
| `app.jwt.expiration-ms` | `JWT_EXPIRATION_MS` | token lifetime |
| `app.cors.allowed-origins` | `CORS_ALLOWED_ORIGINS` | comma-separated front-end origins |
| `app.admin.*` | `ADMIN_USERNAME`, `ADMIN_EMAIL`, `ADMIN_PASSWORD` | bootstrap admin |
| `app.seed.demo-data` | `SEED_DEMO_DATA` | demo seller, customer and 8 products if the catalogue is empty |
| `spring.jpa.open-in-view=false` | — | DB connections are not held for the whole HTTP request (avoids hidden lazy-loading queries in controllers) |

### 13.3 Production deployment (how you would do it)

```
            ┌──────────── CDN (static React build: npm run build → dist/) ────────────┐
User ──HTTPS──►                                                                       │
            └────► Load balancer / reverse proxy (Nginx) ──► N × Spring Boot JAR ──► MySQL (primary + read replica)
```

1. **Front end**: `npm run build` produces static files in `dist/`. Serve them from Nginx, S3 + CloudFront, Netlify or Vercel, with `VITE_API_URL` pointing at the API domain.
2. **Back end**: `./mvnw package` produces `target/shoppinghub-backend-0.0.1-SNAPSHOT.jar`. Run it with `java -jar`, or containerize it with Docker, with secrets injected as environment variables (or from a secrets manager).
3. **Database**: managed MySQL (e.g. AWS RDS) with automated backups. Replace `ddl-auto=update` with **Flyway** migrations.
4. **Because the API is stateless (JWT, no server sessions)**, you can run several identical instances behind a load balancer without sticky sessions. This is horizontal scaling.
5. **HTTPS everywhere**, since a bearer token sent over plain HTTP can be stolen.

---

## 14. Code Review Log: What Was Fixed and Why

A senior-level review of the original code found the issues below. They are useful as interview material: *"What
problems did you find, and how did you fix them?"*

### 14.1 Critical (security and data correctness)

| # | Issue in original code | Risk | Fix |
|---|---|---|---|
| 1 | JWT was issued at login but **never verified**; all endpoints were open | Anyone could delete products or read all orders with `curl` | Spring Security filter chain + `JwtAuthenticationFilter`, URL rules, `@PreAuthorize` |
| 2 | Client sent `userId` in URLs/bodies (`/cart/user/{id}`, `/orders/place {userId}`) | **IDOR**: read or modify other users' carts and orders | User id taken only from the token; ownership-scoped queries |
| 3 | Registration accepted `role=ADMIN`; the UI offered it | Anyone could become admin | ADMIN rejected (403); admin created by seeder |
| 4 | `GET /api/users/{username}` returned the **password hash** | Offline cracking of hashes | Endpoint removed; `UserResponse` DTO; `@JsonIgnore` |
| 5 | DB password and JWT secret **hard-coded and committed** | Credential leak; forged tokens | Environment variables + git-ignored local file; secret length validated |
| 6 | Any seller could edit/delete **any** product; `sellerId` taken from the request | Sabotage, impersonation | Ownership check in service; `sellerId` from token |
| 7 | Checkout: no locking; stock checked after the order was saved; missing products silently skipped | Overselling; wrong totals | Pessimistic locks in id order; validate-then-write; explicit errors |
| 8 | Deleting a product broke order history | Corrupted records | Soft delete + name/price snapshots |
| 9 | Login returned **200** with "User not found!" vs "Invalid credentials!" | User enumeration; wrong semantics | Single generic **401** |
| 10 | No input validation; inconsistent error responses (plain strings) | Bad data, poor UX | Bean Validation on all DTOs + `GlobalExceptionHandler` |

### 14.2 Missing or incomplete features

| Original | Now |
|---|---|
| Admin dashboard was all **placeholder buttons** | Real Overview (stats + chart), Orders (lifecycle management), Products (moderation), Users |
| Seller "Orders & Sales" tab was placeholder buttons | Sales report with units, revenue and order status |
| "Account" tabs had "Test Access" and a non-working "Update Profile" | Profile panel from `GET /api/users/me` |
| Order status was a free-text string, with no cancellation | `OrderStatus` state machine, customer cancellation with restock |
| Cart allowed quantities beyond stock or ≤ 0 | Stock- and range-validated |

### 14.3 Quality and maintainability

| Original | Now |
|---|---|
| All 25 backend classes in **one flat package** | Layered packages (controller/service/repository/entity/dto/security/exception/config) |
| Front end made **N+1 HTTP calls** (one per product) for cart and orders | Enriched responses: one call per screen |
| API URL hard-coded in 10+ places; `localStorage.getItem("userId")` copied into every component | Central `api.js` with env-based URL and interceptors |
| Expired tokens weren't detected | Expiry check on load + global 401 handling |
| Only test: `contextLoads` (needed a live MySQL) | 40 tests on H2, including security, error handling and concurrency |
| Large blocks of commented-out code, unused `HelloController`, `Profile.jsx`, `App.css` | Removed |
| Prices shown with `$`; dead `via.placeholder.com` images | INR formatting; offline SVG placeholders |
| Empty `readme.txt`, page title "Vite + React", Vite logo favicon, template front-end README | README with screenshots + this documentation; proper title and favicon |

### 14.4 Final audit (before sign-off)

| Finding | Fix |
|---|---|
| Wrong HTTP method / unsupported content type returned **500** (the catch-all handler hid Spring's own status) | Framework `ErrorResponse` exceptions keep their status (405 / 415); regression tests added |
| Race on duplicate registration surfaced as 500 | `DataIntegrityViolationException` → 409 |
| `npm audit`: 19 known vulnerabilities (one high in `axios`, shipped to users) | `npm audit fix` (minor version bumps only) → **0 vulnerabilities** |
| Spring printed "Using generated security password" at start-up | Unused `UserDetailsServiceAutoConfiguration` excluded |

---

## 15. Interview Preparation

### 15.1 How to present the project (2-minute walkthrough)

1. **What it is**: "A multi-role e-commerce platform: customers shop, sellers list products, admins run the platform."
2. **Stack**: "React SPA, Spring Boot REST API, MySQL through JPA/Hibernate, secured with Spring Security and JWT."
3. **Architecture**: "Three tiers; the back end is layered: controllers for HTTP, services for business rules and transactions, repositories for data access. DTOs separate the API contract from the database model."
4. **Security**: "Stateless JWT; every request is authenticated by a filter. Authorization at three levels: URL rules, method-level `@PreAuthorize`, and ownership checks in services. The user id always comes from the token, which prevents IDOR."
5. **Hardest problem**: "Checkout correctness. It's a single transaction with `SELECT … FOR UPDATE` locks acquired in sorted order to avoid deadlocks, so two buyers can never get the last unit. I have a multithreaded test proving it."
6. **Data integrity**: "Order lines snapshot price and name; products are soft-deleted; orders follow a state machine that restocks on cancellation."
7. **Quality**: "Bean Validation, a global exception handler with a uniform error format, and 40 automated tests."

### 15.2 Questions and model answers

#### Project and architecture

**Q1. Walk me through what happens when a user clicks "Place Order".**
The React `Checkout` component calls `api.post('/orders', {shippingAddress})`. The Axios interceptor adds the JWT.
Spring's `JwtAuthenticationFilter` verifies it and puts an `AuthUser` in the SecurityContext. The `@PreAuthorize("hasRole('USER')")`
check passes, `@Valid` checks the address, and `OrderService.placeOrder` runs in a transaction: it loads the cart, locks
each product row in id order, validates stock, computes the total, inserts the order and items with price snapshots,
decrements stock, clears the cart and commits. The controller returns 201 with the order JSON.

**Q2. Why did you use a layered architecture?**
Separation of concerns: each layer has one job and can be tested or replaced independently. Business rules live in
services, so they're reusable and not tied to HTTP; repositories hide SQL; controllers stay thin.

**Q3. What is the difference between an entity and a DTO? Why not return entities directly?**
An entity maps to a table; a DTO is the API contract. Returning entities can leak fields (password hash), couples the
API to the schema, and lets clients set fields they shouldn't (mass assignment). For example, `ProductRequest` has no
`sellerId`, so a client cannot assign a product to someone else.

**Q4. Why is the back end stateless, and what are the benefits?**
No server-side session: each request carries a JWT. Any instance can serve any request, so you can scale
horizontally behind a load balancer without sticky sessions or a shared session store.

**Q5. What does `@SpringBootApplication` do?**
It combines `@Configuration`, `@EnableAutoConfiguration` (configure beans based on classpath, e.g. a DataSource
because the MySQL driver and JPA are present) and `@ComponentScan` (find `@Component`/`@Service`/`@RestController`
classes in the package and sub-packages).

**Q6. What is dependency injection, and why constructor injection?**
The container creates objects and supplies their dependencies. Constructor injection makes dependencies explicit and
mandatory, allows `final` fields (immutability), and makes unit testing trivial (`new OrderService(mockRepo, …)`).

**Q7. Difference between `@Component`, `@Service`, `@Repository`, `@Controller`, `@RestController`?**
All register beans. `@Service` and `@Repository` are semantic specializations (`@Repository` also translates
persistence exceptions). `@RestController` = `@Controller` + `@ResponseBody`, so return values are serialized to JSON.

#### Database and JPA

**Q8. Explain your database schema.**
Five tables: `users`, `products` (owned by a seller), `cart` (one row per user/product, unique constraint), `orders`
(header with server-computed total and status) and `order_items` (lines with name/price snapshots). Indexes on
`seller_id`, `category`, `orders.user_id`, `order_items.order_id`.

**Q9. Why store price in `order_items` when it's already in `products`?**
They are different facts: the current price vs the price the customer actually paid. Orders are historical records
and must not change when the catalogue does.

**Q10. Why `BigDecimal` for prices?**
`double` is binary floating point and can't represent many decimal fractions exactly; small rounding errors accumulate.
`BigDecimal` is exact decimal arithmetic; the database column is `DECIMAL(10,2)`.

**Q11. What is the N+1 problem and how did you solve it?**
Fetching a list with one query, then one query per element. I solved it by batching: `findAllById(productIds)` and
`findByOrderIdIn(orderIds)`, then joining in memory with maps. Order history uses a constant number of queries
regardless of order count. Other solutions: `JOIN FETCH`, `@EntityGraph`, DTO projections.

**Q12. What is dirty checking?**
Hibernate keeps a snapshot of entities loaded in the current transaction; at flush/commit it compares them and issues
`UPDATE`s for changed fields. That's why `product.setStock(...)` in checkout needs no explicit `save()`.

**Q13. Why soft delete?**
Order items reference products. Hard delete would orphan them (or be blocked by foreign keys). Soft delete
(`active=false`) hides the product but preserves history. The trade-off is that every catalogue query must filter `active = true`.

**Q14. Why no `@ManyToOne` relationships?**
A deliberate simplicity trade-off: id references avoid lazy-loading exceptions, accidental extra queries and JSON
recursion, and keep aggregates decoupled. The cost is no Hibernate-generated foreign keys; in production I'd add FK
constraints via Flyway migrations.

**Q15. What does `spring.jpa.open-in-view=false` mean?**
Open-Session-in-View keeps the DB session open during view rendering, so lazy loading can silently run queries from
controllers and hold connections longer. Disabling it forces all data access into the service/transaction layer.

**Q16. What is `ddl-auto=update`, and is it OK for production?**
Hibernate alters the schema to match entities at start-up. It's convenient for development but risky in production
(no review, can't handle renames, no rollback). Production should use versioned migrations (Flyway/Liquibase).

**Q17. Explain ACID with an example from your project.**
Checkout: *Atomic*, the order, items, stock and cart changes all commit or none do. *Consistent*, stock never goes
negative. *Isolated*, row locks stop two checkouts interfering. *Durable*, once committed (201 returned), the order survives a crash.

**Q18. What isolation level does MySQL use by default? Would it prevent overselling alone?**
REPEATABLE READ (InnoDB). On its own, two transactions can both read stock = 1 from their snapshots and both write,
a lost update. Explicit locking (`FOR UPDATE`), an atomic conditional `UPDATE`, or optimistic versioning is needed.

#### Concurrency and transactions

**Q19. How do you prevent two users from buying the last item?**
Pessimistic write lock: `@Lock(PESSIMISTIC_WRITE)` → `SELECT … FOR UPDATE`. The second transaction blocks until the
first commits, then sees the updated stock and fails with 409. Proven by `concurrentCheckoutsNeverOversell`.

**Q20. How did you avoid deadlocks?**
Deadlocks need a circular wait. All checkouts and cancellations lock product rows in ascending id order, so a cycle
can't form.

**Q21. Pessimistic vs optimistic locking: when would you choose each?**
Pessimistic when conflicts are likely or a wrong result is very costly and transactions are short (checkout).
Optimistic (`@Version`) when conflicts are rare and you'd rather retry than wait (e.g. editing a product description).

**Q22. When does `@Transactional` NOT work?**
On self-invocation (calls within the same class bypass the proxy), on private methods, and by default it doesn't roll
back on checked exceptions. Also, catching the exception inside the method prevents rollback.

**Q23. Why is `@Transactional(readOnly = true)` used on read methods?**
It signals no writes. Hibernate can skip dirty checking and flushing, and some drivers/DBs optimize read-only
transactions or route them to replicas.

#### Security

**Q24. Explain JWT. Is it encrypted?**
Header.payload.signature, Base64URL-encoded. Not encrypted (anyone can decode the payload), but signed with
HMAC-SHA256, so it can't be modified without the secret. The server verifies the signature and expiry on every request.

**Q25. What claims are in your token and why?**
`sub` (username), `uid` (user id, so services don't need a DB lookup), `role` (authorization), `iat`, `exp`.

**Q26. How does logout work with JWT? Can you revoke a token?**
Logout deletes the token on the client. Stateless JWTs can't be revoked server-side before expiry; that's the
trade-off. Mitigations: short-lived access tokens + refresh tokens, a token deny-list (e.g. in Redis), or a
per-user "token version" claim checked against the DB.

**Q27. Authentication vs authorization in your project?**
Authentication: login verifies the BCrypt hash and issues a JWT; the filter re-authenticates each request from it.
Authorization: URL rules, `@PreAuthorize` roles, and ownership checks in services.

**Q28. What is IDOR and how did you prevent it?**
Insecure Direct Object Reference: changing an id in a request to access another user's object. Prevented by never
accepting user ids from clients, scoping queries by the token's user id, and returning 404 for others' resources.

**Q29. Why BCrypt and not SHA-256?**
SHA-256 is designed to be fast: attackers can try billions of guesses per second. BCrypt is deliberately slow, salted
per password (identical passwords have different hashes, so rainbow tables are useless), and has a tunable cost factor.

**Q30. Why did you disable CSRF?**
CSRF exploits cookies sent automatically by the browser. We authenticate with an `Authorization` header that only our
JavaScript can add, so a cross-site request can't carry credentials.

**Q31. What is CORS, and how is it configured?**
A browser policy blocking cross-origin requests unless the server allows them. `SecurityConfig.corsConfigurationSource`
allows only origins from `CORS_ALLOWED_ORIGINS`, specific methods and the `Authorization`/`Content-Type` headers. The
browser sends an `OPTIONS` pre-flight first.

**Q32. 401 vs 403?**
401: we don't know who you are (missing/invalid token). 403: we know who you are, but you're not allowed.

**Q33. Could a user change their role in localStorage to become admin?**
They could see admin screens, but every admin API call returns 403, because the server reads the role from the signed
JWT. The client is never the security boundary.

**Q34. How are SQL injection and XSS handled?**
SQL injection: JPA/Spring Data use parameterized queries; no string-concatenated SQL. XSS: React escapes rendered
values; no `dangerouslySetInnerHTML`.

#### REST and API design

**Q35. Why does checkout return 201 and delete return 204?**
201 Created signals a new resource (the order) and returns it; 204 No Content means success with no body.

**Q36. Why `PUT /orders/{id}/cancel` instead of `DELETE /orders/{id}`?**
Cancelling doesn't delete the order; it changes its state and the record remains. It's an action on a resource, so a
state-changing `PUT` is more accurate than `DELETE`.

**Q37. Is `POST /api/orders` idempotent? How would you make it safe against double-clicks?**
No. Options: disable the button while the request is in flight (done in the UI), and server-side **idempotency keys**
(the client sends a unique key; the server returns the existing order if it sees the key again).

**Q38. How do you handle errors consistently?**
`@RestControllerAdvice` maps every exception to a single `ApiError` JSON (timestamp, status, error, message, path,
fieldErrors). Unexpected exceptions are logged and return a generic 500.

#### Front end

**Q39. How does the front end attach the token to requests?**
An Axios request interceptor in `api.js` reads the token from localStorage and sets `Authorization: Bearer …` on every request.

**Q40. What happens when the token expires?**
On load, `isLoggedIn()` decodes `exp` and clears expired tokens. During use, any 401 triggers the response interceptor
to clear storage and dispatch `auth:expired`; `App.jsx` shows the login screen.

**Q41. Explain `useState` and `useEffect` with an example from your code.**
`Cart.jsx`: `const [cartItems, setCartItems] = useState([])` holds the lines; `useEffect(() => { fetchCart(); }, [])`
fetches them once when the component mounts. Calling `setCartItems` re-renders the list.

**Q42. Why no Redux?**
Shared state is minimal (current user). Hooks and props are enough. Redux would add boilerplate without benefit at this scale.

#### Testing

**Q43. How did you test the application?**
Unit tests for pure logic (JWT, order state machine); integration tests with `@SpringBootTest` + MockMvc that boot the
whole app, including the security filters, against H2 and call real endpoints. On top of that, a live HTTP smoke
test and a browser walkthrough.

**Q44. How do you test concurrency?**
`concurrentCheckoutsNeverOversell` creates two customers with the last unit in their carts, starts two threads behind a
`CountDownLatch` so they fire together, and asserts exactly one order exists and stock is 0.

**Q45. Why H2 for tests? Any risk?**
Fast, isolated, no installation. Risk: dialect differences from MySQL (mitigated with `MODE=MySQL`). For full
fidelity, use **Testcontainers** to run a real MySQL in Docker during tests.

#### Behavioural / reflective

**Q46. What was the most challenging part?**
Making checkout correct under concurrency: identifying the lost-update race, choosing pessimistic locking, ordering
locks to avoid deadlocks, and writing a test that proves it.

**Q47. What would you do differently / improve next?**
See [Section 16](#16-limitations-and-future-enhancements-system-design-at-scale): payment gateway, pagination,
refresh tokens, Flyway, Docker/CI, React Router, caching.

**Q48. What bugs did you find while reviewing your own code?**
See [Section 14](#14-code-review-log-what-was-fixed-and-why). The big ones were unverified JWTs (open API), IDOR via
client-supplied user ids, self-registration as admin, and a leaked password hash.

### 15.3 Tricky follow-ups to expect

- *"Your JWT has the role. If an admin demotes a user, what happens?"* The old token keeps working until it expires. Fix: short expiry + refresh tokens, or a per-user token version checked against the DB on each request.
- *"Your product search loads all products and filters in Java. Is that OK?"* Fine for a small catalogue. At scale, push it to the DB (`LIKE`, a MySQL `FULLTEXT` index) or a search engine (Elasticsearch), and add pagination.
- *"What if the server crashes after decrementing stock but before saving the order?"* It can't half-happen: both are in the same transaction; nothing commits, so the database rolls back automatically.
- *"Why return 404 instead of 403 for someone else's order?"* A 403 would confirm the order id exists; 404 reveals nothing (avoids enumeration).
- *"Why did you exclude `UserDetailsServiceAutoConfiguration`?"* Boot's default creates an in-memory user with a random password for HTTP Basic login. We use our own JWT authentication, so that user would be unused attack surface and a confusing log line; excluding it makes the configuration explicit.
- *"What does your API return for a wrong HTTP method?"* 405 with the standard error body. Spring's own exceptions implement `ErrorResponse` and carry their status; the global handler preserves it rather than turning everything unexpected into 500.
- *"How would you add payments?"* Create the order as `PENDING_PAYMENT` and reserve stock. Redirect to a gateway (Razorpay/Stripe). Confirm via a **signed webhook** (idempotent handler), then move the order to `CONFIRMED`. Release the reserved stock if payment times out.

---

## 16. Limitations and Future Enhancements (System Design at Scale)

### 16.1 Known limitations (honest list)

| Limitation | Impact | Planned improvement |
|---|---|---|
| No payment integration | Orders are "cash on delivery" style | Payment gateway + webhooks + `PENDING_PAYMENT` status |
| No pagination | Large catalogues/order lists load fully | `Pageable` in repositories, `?page=&size=` in API |
| Search filters in Java | Slow at scale | DB `FULLTEXT` index or Elasticsearch |
| JWT can't be revoked early | Demoted/deleted users keep access until expiry | Refresh tokens, deny-list, token version |
| Schema via `ddl-auto=update`, no FK constraints | Risky migrations | Flyway migrations with foreign keys |
| No rate limiting | Brute-force on login | Bucket4j / API gateway rate limits, account lockout |
| No image upload | Sellers paste URLs | S3 upload with pre-signed URLs + CDN |
| Tab navigation (no URLs per screen) | No deep links | React Router |
| No email notifications | Users not informed of status changes | Async events → email service |

### 16.2 Scaling the system (system-design discussion)

If ShoppingHub had to serve millions of users:

1. **Horizontal scaling of the API**: already stateless, so add instances behind a load balancer and autoscale on CPU/latency.
2. **Database**:
   - **read replicas** for catalogue and order-history reads; writes (checkout) go to the primary
   - **connection pooling** (HikariCP, already Spring Boot's default)
   - later **sharding** orders by user id
3. **Caching**:
   - Redis for the product catalogue and product details (read-heavy, rarely changing), invalidated on product update
   - CDN for static assets and images
4. **Inventory at scale**:
   - hot products cause lock contention; use atomic conditional updates (`UPDATE … WHERE stock >= ?`)
   - or a stock reservation service, or Redis atomic decrements with periodic reconciliation
5. **Asynchronous processing**: publish `OrderPlaced` events to a message broker (Kafka/RabbitMQ). Consumers send emails, update analytics, notify sellers. Checkout latency stays low and services stay decoupled.
6. **Microservices (when the team grows)**: split into User/Auth, Catalogue, Cart, Order and Payment services, each with its own database; coordinate checkout with the **Saga pattern** (compensating actions instead of a distributed transaction).
7. **Search**: Elasticsearch/OpenSearch for full-text search, facets and ranking.
8. **Observability**: Spring Boot Actuator health/metrics, Prometheus + Grafana, centralized logs (ELK), distributed tracing.
9. **DevOps**: Dockerfiles, docker-compose for local dev, a CI pipeline (GitHub Actions: build, test, lint), infrastructure as code, blue-green deployments.

### 16.3 Back-of-the-envelope example

Suppose 1M daily active users, each viewing 20 products and 5% placing one order:

- **Reads**: 20M product views/day ≈ 230/s on average, maybe 2,000/s at peak. Easily served from a Redis cache + CDN.
- **Writes**: 50K orders/day ≈ 0.6/s on average, about 10/s at peak. A single MySQL primary handles this comfortably. The challenge is *correctness*, not throughput, which is exactly what the locking design addresses.

---

## 17. Glossary

| Term | Meaning |
|---|---|
| ACID | Atomicity, Consistency, Isolation, Durability: guarantees of a database transaction |
| Aggregate | A cluster of objects treated as one unit for changes (Order + its OrderItems) |
| BCrypt | Slow, salted password-hashing algorithm |
| Bean | Object managed by the Spring container |
| CORS | Browser mechanism controlling cross-origin HTTP calls |
| CSRF | Attack forging requests with a victim's automatically-sent cookies |
| Dirty checking | Hibernate automatically persisting changes to managed entities |
| DTO | Data Transfer Object: the API's request/response shape |
| Entity | Java class mapped to a database table |
| Filter | Servlet component that processes requests before controllers |
| H2 | Lightweight in-memory Java SQL database |
| Idempotent | Repeating the operation has no additional effect |
| IDOR | Accessing others' data by changing an identifier |
| IoC / DI | The framework creates objects and injects dependencies |
| JPA / Hibernate | Java persistence standard / its most popular implementation |
| JPQL | Object-oriented query language over entities |
| JWT | Signed token carrying identity claims |
| N+1 problem | 1 query for a list + N queries for each element's details |
| ORM | Object-Relational Mapping |
| Pessimistic lock | Lock rows on read (`SELECT … FOR UPDATE`) |
| Optimistic lock | Detect conflicting updates with a version column |
| RBAC | Role-Based Access Control |
| REST | Resource-oriented, stateless HTTP API style |
| Saga | Sequence of local transactions with compensations, for distributed workflows |
| Soft delete | Flagging a row inactive instead of removing it |
| SPA | Single-Page Application |
| State machine | Model with defined states and allowed transitions (order status) |
| Stateless | Server stores no per-client session between requests |
