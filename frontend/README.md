# Tenantly Frontend

React + TypeScript + Vite dashboard for the Tenantly CRM API.

## Local development

Start the backend on port 8080, then run:

```powershell
npm ci
npm run dev
```

The Vite server proxies `/api` requests to `http://localhost:8080`. Open `http://localhost:5173` and sign in with a tenant slug, email, and password. You can register a tenant through the Swagger UI at `http://localhost:8080/swagger-ui.html`.

For the full local stack, use the repository root instructions. Docker Compose serves the built frontend at `http://localhost:5173` and proxies API requests to the backend.

## Browser tests

With the backend and its PostgreSQL, Redis, and Kafka services running:

```powershell
npm ci
npx playwright install chromium
npm run test:e2e
```

The E2E tests create isolated PRO tenants through the registration API, then verify login, lead conversion, and opportunity stage updates. Set `API_URL` or `FRONTEND_URL` to target a different local test stack.

## Session handling

Access tokens live in memory. The refresh token is held in `sessionStorage` so a page reload can recover the current tab's session; logout revokes it through the API. The API currently returns tokens in JSON rather than setting an HttpOnly cookie, so the browser app uses this tab-scoped approach.
