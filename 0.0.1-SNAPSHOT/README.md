# SearchHub catalog

SearchHub has independently runnable Spring Boot auth and catalog services plus a React/Bootstrap client. Auth owns the `auth` Mongo database; catalog owns `catalog`. They may use one local MongoDB instance with separate databases.

## Run locally

Requirements: Java 21, Node.js 20.19+ and MongoDB 6+.

1. Start MongoDB on `localhost:27017`.
2. From the project root, run `.\mvnw.cmd spring-boot:run` for the catalog API on port 8080.
3. In another terminal, run `.\mvnw.cmd -f auth-service\pom.xml spring-boot:run` for auth on port 8081.
4. In `frontend`, run `npm.cmd install` and `npm.cmd run dev`.
5. Open `http://localhost:5173`.

The local seed creates 50,000 generated products, seven deterministic fixtures, and two demo accounts:

| Username | Password | Role |
|---|---|---|
| `viewer` | `ViewerDemo123!` | VIEWER |
| `admin` | `AdminDemo123!` | ADMIN |

These are training credentials only. Set the same random `JWT_SECRET` of at least 32 bytes for both services and disable/change fixture seeding for any non-lab deployment. `MONGODB_URI` and `CATALOG_DATABASE` configure catalog; `MONGODB_URI` and `AUTH_DATABASE` configure auth. Catalog seed setup is controlled by `SEED_ENABLED`.

## API

- `POST /api/auth/login` authenticates BCrypt credentials and returns a 30-minute signed bearer token.
- `GET /api/products/search` searches active products with a literal normalized name prefix, optional exact category, and bounded server-side pagination.
- `PATCH /api/products/{id}/visibility` sets only the `active` field and is restricted to ADMIN.

The search uses exact Mongo counts and Mongo-side sort/skip/limit. Its indexes are `(active, nameKey, _id)` for uncategorized prefix searches and `(active, category, nameKey, _id)` when category is constrained; both align the equality predicates before prefix/order fields. Prefix input is escaped as a literal regex, never interpreted as caller-supplied regex syntax. Exact counts and deep `skip` can become costly at larger scales; the API caps page at 1000 and size at 100. Cursor pagination or approximate counts would change the required response contract and are not used.

## Tests

Run catalog unit tests with `.\mvnw.cmd test` and auth unit tests with `.\mvnw.cmd -f auth-service\pom.xml test`. The Playwright suite uses intercepted API responses and exercises viewer paging, invalid credentials, admin visibility controls, stale responses, empty results, and 401 handling:

```powershell
cd frontend
npm.cmd install
npm.cmd run test:e2e
```

Mongo-backed API integration tests and a live performance run require a running local MongoDB and are not included in the unit-test evidence.

## Local benchmark

With both APIs and MongoDB running and the catalog seeded, run `node scripts/benchmark.mjs` (or set `SEARCHHUB_URL`, `SEARCHHUB_AUTH_URL`, `SEARCHHUB_USER`, `SEARCHHUB_PASSWORD`, `SEARCHHUB_RUNS`, and `SEARCHHUB_WARMUP`). It runs five warmups by default, then reports hardware, expected fixture seed size, active documents matched, measured run count, p50, p95, and max for sequential broad searches. To inspect the corresponding plan with `mongosh`:

```javascript
db.getSiblingDB("catalog").products
  .find({ active: true })
  .sort({ nameKey: 1, _id: 1 })
  .limit(20)
  .explain("executionStats")
```

No latency or query-plan results are recorded here: they must be measured against the actual local MongoDB instance and machine, not inferred from source.
