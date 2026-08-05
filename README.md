# 🛍️ Full Stack E-commerce Web Application

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.3-brightgreen)
![React](https://img.shields.io/badge/React-18.2.0-blue)
![Vite](https://img.shields.io/badge/Vite-5.2.8-646CFF)

A full-stack **E-commerce application** using **Spring Boot** (Java) for the backend and **React + Vite** for the frontend. It covers product browsing, category filtering, search, a persistent cart, and checkout — a practical reference for wiring a RESTful API to a modern frontend.

---

## 📑 Table of Contents

- [Project Structure](#-project-structure)
- [Features](#-features)
- [Backend — Spring Boot](#-backend--spring-boot)
- [Frontend — React + Vite](#-frontend--react--vite)
- [Running the Full Stack](#️-running-the-full-stack)
- [Roadmap](#️-roadmap)
- [License](#-license)

---

## 📁 Project Structure

```
SpringBoot-Reactjs-Ecommerce-main/
├── Ecommerce-Backend/       # Spring Boot REST API backend
├── Ecommerce-Frontend/      # React + Vite frontend application
```

---

## ✨ Features

- Product catalog with a responsive grid and category filtering
- Live product search
- Product detail pages
- Cart with quantity management, persisted in `localStorage`
- Checkout flow with an order summary popup
- Add / edit / delete products, including image upload
- Light / dark theme toggle

---

## 🧩 Backend — Spring Boot

### Tech stack

- Java 21
- Spring Boot 3.3.3
- Spring Data JPA
- H2 (embedded, default) — see [Database](#database)
- Maven

### Directory structure

```
Ecommerce-Backend/
├── controller/      # REST endpoints
├── model/           # JPA entity classes
├── repo/            # Spring Data JPA interfaces
├── service/         # Business logic
├── resources/
│   ├── application.properties
│   └── data1.sql
└── pom.xml          # Maven build config
```

### Prerequisites

- JDK 21
- Maven 3.6+

### Database

The backend ships configured with **H2**, an embedded database — no separate install needed to run it out of the box.

If you'd rather use MySQL, add the MySQL connector dependency to `pom.xml` and point `application.properties` at your instance instead:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/ecomdb
spring.datasource.username=root
spring.datasource.password=yourpassword
spring.jpa.hibernate.ddl-auto=update
```

### Run the app

```bash
cd Ecommerce-Backend
mvn spring-boot:run
```

On first run, `data1.sql` seeds some initial product data.

### API Reference

| Method | Endpoint | Description |
| ------ | -------- | ----------- |
| GET    | `/api/products` | Fetch all products |
| GET    | `/api/products/search?keyword=` | Search by name, description, brand, or category |
| GET    | `/api/product/{id}` | Get a single product by ID |
| GET    | `/api/product/{id}/image` | Get a product's image |
| POST   | `/api/product` | Add a new product (multipart: `product` JSON part + `imageFile`) |
| PUT    | `/api/product/{id}` | Update a product (multipart: `product` JSON part + `imageFile`) |
| DELETE | `/api/product/{id}` | Delete a product |

---

## 💻 Frontend — React + Vite

### Tech stack

- React 18.2.0
- Vite 5.2.8
- React Router 6.22.3
- Axios 1.6.8
- Bootstrap 5.3.3 + React-Bootstrap 2.10.2

### Directory structure

```
Ecommerce-Frontend/
├── public/
├── src/
│   ├── assets/
│   ├── components/      # AddProduct, Cart, CheckoutPopup, Home, Navbar, Product, UpdateProduct
│   ├── Context/          # Context.jsx — global product & cart state
│   ├── App.jsx
│   ├── App.css
│   ├── axios.jsx
│   ├── index.css
│   └── main.jsx
├── index.html
├── package.json
└── vite.config.js
```

### Prerequisites

- Node 18+

### Getting started

```bash
cd Ecommerce-Frontend
npm install
npm run dev
```

This launches the frontend at `http://localhost:5173`.

### Connecting to the backend

API calls are configured to hit `http://localhost:8080/api` (see `src/axios.jsx`). If your backend runs on a different host or port, update the `baseURL` there.

---

## ▶️ Running the Full Stack

1. Start the backend: `cd Ecommerce-Backend && mvn spring-boot:run` (defaults to `http://localhost:8080`)
2. In a second terminal, start the frontend: `cd Ecommerce-Frontend && npm run dev` (defaults to `http://localhost:5173`)
3. Open `http://localhost:5173` in your browser

---

## 🗺️ Roadmap

- User authentication / accounts
- Persistent order history (checkout currently updates stock directly rather than creating an order record)
- Payment integration

---

## 📄 License

No license file is currently included. If you plan to share or open-source this, consider adding one (MIT is a common choice for demo/learning projects like this).