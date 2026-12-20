# RetailPulse — Retail Analytics, Dataset Management & Demand Forecasting System

A full-stack retail analytics, inventory control, bulk dataset ingestion, and machine-learning demand forecasting platform designed for final-year undergraduate demonstration and cloud deployment.

## 1. Key Features

- **Live Executive Dashboard**: Real-time KPIs (total products, customers, transactions, revenue, stock units, low-stock alerts), sales trends, category revenue breakdown, and recent transactions directly from Neon PostgreSQL.
- **Product & Inventory Management**: Complete CRUD with SKU uniqueness validation, category filtering, reorder levels, low-stock detection, manual stock adjustments, and an `inventory_transactions` audit trail.
- **Customer Management**: Full CRUD with customer codes, search/city filters, and relational links to sales transactions.
- **Sales Management**: Live POS-style sale recording with automatic total calculation, real-time stock deduction, insufficient-stock blocking, and date/search history filters.
- **Bulk Dataset Management (CSV, XLSX, XLS)**:
  - Separate upload tabs for **Products**, **Customers**, **Sales**, **Inventory**, plus **Multi-Sheet Excel Workbook** upload (`Products`, `Customers`, `Sales`, `Inventory` sheets).
  - Pre-import **Preview & Row-Level Validation** before writing to the database.
  - Idempotent duplicate prevention (safe re-uploads) and Hibernate JDBC batch inserts inside `@Transactional`.
  - Downloadable CSV and Excel templates + `dataset_import_history` tracking.
- **Interactive Analytics**: Daily, weekly, and monthly revenue trends, best/least-selling products, category revenue, customer purchase analysis, and inventory valuation with date filters and clean empty states.
- **ML Demand Forecasting**: React -> Spring Boot -> Python FastAPI microservice using `RandomForestRegressor` (with calendar & lag features) for products with >= 14 days of history, automatic **Simple Moving Average baseline** fallback for limited history, holdout **MAE / RMSE / MAPE** evaluation metrics (>= 21 days), and automated restock/reorder recommendations.

## 2. Architecture

```text
React + Vite (Render Static Site)
        │  REST/JSON (VITE_API_URL)
        ▼
Java 17 Spring Boot API (Render Web Service)
   ├──► Neon PostgreSQL (Cloud Managed PostgreSQL via HikariCP + SSL)
   └──► Python FastAPI ML Service (Render Web Service, Scikit-learn Random Forest)
```

## 3. Technology Stack

| Layer | Technologies |
| :--- | :--- |
| Frontend | React 18, Vite 5, JavaScript, HTML5, CSS3, Recharts, Lucide React |
| Backend | Java 17, Spring Boot 3.3, Spring Data JPA, Maven, Apache POI, OpenCSV |
| Database | Neon PostgreSQL (PostgreSQL 15+) |
| ML Service | Python 3.11, FastAPI, Uvicorn, Pandas, NumPy, Scikit-learn |
| Deployment | Render (Static Site + 2 Docker Web Services) & Neon Cloud |

## 4. Folder Structure

```text
retail-analytics-system/
├── backend/                  # Java 17 Spring Boot REST API
│   ├── src/main/java/com/retailanalytics/
│   │   ├── config/           # CORS & RestTemplate config
│   │   ├── controller/       # REST Controllers
│   │   ├── dto/              # Request/Response & Dataset validation DTOs
│   │   ├── entity/           # JPA Entities
│   │   ├── exception/        # GlobalExceptionHandler & custom exceptions
│   │   ├── repository/       # Spring Data JPA repositories
│   │   └── service/          # Business logic & bulk dataset import engine
│   ├── src/test/             # JUnit 5 integration tests (H2 PostgreSQL mode)
│   ├── Dockerfile
│   └── pom.xml
├── frontend/                 # React + Vite SPA
│   ├── src/
│   │   ├── components/       # AlertBanner, EmptyState
│   │   ├── pages/            # All 8 sidebar modules
│   │   ├── services/api.js   # Centralized API client
│   │   └── styles/index.css  # Responsive dashboard styling
│   ├── package.json
│   └── vite.config.js
├── ml-service/               # Python FastAPI Forecasting Microservice
│   ├── app/                  # main.py, forecaster.py, schemas.py
│   ├── tests/                # Pytest suite
│   ├── Dockerfile
│   └── requirements.txt
├── database/schema.sql       # PostgreSQL relational schema & indexes
├── sample-data/              # Ready-to-upload CSVs, templates, and multi-sheet XLSX
├── render.yaml               # Render Blueprint deployment config
└── .env.example              # Sample environment variables (no secrets)
```

## 5. Local Setup Instructions

### Prerequisites
- Java 17 (JDK 17) & Maven 3.9+
- Node.js 18+ & npm
- Python 3.10+ & pip
- A free [Neon PostgreSQL](https://neon.tech) database (or local PostgreSQL 15+)

### Step 1: Database Setup (Neon PostgreSQL)
1. Create a free project on Neon and copy your connection details.
2. Run `database/schema.sql` in the Neon SQL Editor (or via `psql`).
3. Copy `.env.example` to `.env` and fill in:
   - `DB_URL=jdbc:postgresql://<your-neon-host>/<dbname>?sslmode=require`
   - `DB_USERNAME=<your-neon-user>`
   - `DB_PASSWORD=<your-neon-password>`
   - `DB_POOL_SIZE=5`

### Step 2: Start Python ML Service
```bash
cd ml-service
python -m venv venv
# Windows: venv\Scripts\activate | Linux/Mac: source venv/bin/activate
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```
Verify health at `http://localhost:8000/health`.

### Step 3: Start Spring Boot Backend
```bash
cd backend
# Export DB_URL, DB_USERNAME, DB_PASSWORD, ML_SERVICE_URL=http://localhost:8000, FRONTEND_URL=http://localhost:5173
mvn spring-boot:run
```
Verify health at `http://localhost:8080/api/health`.

### Step 4: Start React Frontend
```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```
Open `http://localhost:5173` in your browser.

## 6. Dataset Templates & Duplicate Handling

### Column Formats
- **Products**: `sku`, `product_name`, `category`, `price`, `stock_quantity`, `reorder_level`
- **Customers**: `customer_code`, `customer_name`, `email`, `phone`, `city`
- **Sales**: `transaction_id` (optional), `product_sku`, `customer_code` (optional), `quantity`, `sale_date` (`YYYY-MM-DD`), `unit_price` (optional)
- **Inventory**: `product_sku`, `available_stock`, `reorder_level`, `inventory_update_date`
- **Multi-Sheet Excel Workbook**: Single `.xlsx` file with sheets named `Products`, `Customers`, `Sales`, `Inventory` (see `sample-data/retail_complete_workbook.xlsx`).

### How Duplicate Sales Without Transaction IDs Are Handled
- When `transaction_id` is provided, uniqueness is enforced via `sales.external_transaction_id`.
- When `transaction_id` is **omitted**, the backend computes a deterministic SHA-256 `dedup_hash` over `product_sku | customer_code | sale_date | quantity | unit_price`. Re-uploading the same historical CSV/Excel file skips matching hashes automatically instead of duplicating rows.
- **Inventory Consistency**: Bulk historical sales imports (`source = DATASET_IMPORT`) are stored for analytics and ML forecasting **without subtracting current stock**, preventing repeated stock corruption if historical files are uploaded. Current stock levels are updated explicitly via **Inventory Management**, **Live Sales (`POST /api/sales`)**, or the **Inventory Dataset** upload.

## 7. Key REST API Endpoints

| Method | Endpoint | Description |
| :--- | :--- | :--- |
| GET | `/api/dashboard` | Live dashboard KPIs, trends, category sales, low-stock & recent sales |
| GET/POST/PUT/DELETE | `/api/products` | Product CRUD, search, category filter, low-stock list |
| GET/POST/PUT/DELETE | `/api/customers` | Customer CRUD, search & city filter |
| GET/POST | `/api/sales` | Sales history with filters & live sale recording (auto-deducts stock) |
| GET/PATCH | `/api/inventory/overview`, `/api/inventory/{id}` | Inventory overview, stock adjustment, audit trail |
| POST | `/api/datasets/preview` | Preview & validate CSV/XLSX/XLS/Workbook before import |
| POST | `/api/datasets/import` | Transactional bulk import with summary counts & row errors |
| GET | `/api/datasets/templates/{type}/{format}` | Download CSV or XLSX templates |
| GET | `/api/analytics` | Daily/weekly/monthly sales, best/least sellers, customer & inventory analytics |
| GET | `/api/forecast/{productId}?days=14` | Demand forecast + MAE/RMSE/MAPE + restock recommendation |

## 8. Render Deployment Guide

1. Push this repository to GitHub.
2. In Render Dashboard, click **New -> Blueprint** and connect your GitHub repo (`render.yaml` is automatically detected).
3. Enter the manual environment variables marked `sync: false`:
   - **`retail-backend`**: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `FRONTEND_URL` (set to your Render Static Site URL).
   - **`retail-frontend`**: `VITE_API_URL` (set to `https://<your-retail-backend>.onrender.com/api`).
4. Never place database passwords or private keys in `frontend` environment variables (`VITE_*` values are bundled into public browser JS).

### Free-Tier Cold Starts
Render free Web Services spin down after 15 minutes of inactivity. The first request after sleeping may take **30–50 seconds** to wake up. `RestClientConfig.java` uses a 60-second read timeout so the Java backend waits gracefully while the Python ML service wakes up.

## 9. Troubleshooting

- **CORS Error in Browser**: Verify `FRONTEND_URL` on the backend matches your exact frontend origin (without a trailing slash).
- **Neon SSL Error**: Ensure `DB_URL` ends with `?sslmode=require`.
- **Forecasting Service Unreachable**: Confirm `ML_SERVICE_URL` points to the running FastAPI service and retry once if Render free tier is waking from sleep.
- **Cannot Delete Product**: Products linked to historical sales cannot be deleted (`ON DELETE RESTRICT`) to preserve financial and forecasting history.
