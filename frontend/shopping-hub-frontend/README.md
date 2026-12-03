# ShoppingHub — Front End

React 19 + Vite single-page application for ShoppingHub.

See the [main README](../../README.md) for the full setup, and
[docs/PROJECT_DOCUMENTATION.md](../../docs/PROJECT_DOCUMENTATION.md#10-front-end-design) for the front-end design.

```bash
npm install
cp .env.example .env   # optional: VITE_API_URL (default http://localhost:8081/api)
npm run dev            # http://localhost:5173  (the backend must be running)
npm run lint
npm run build          # production build in dist/
```

| File | Purpose |
|------|---------|
| `src/api.js` | Axios instance: base URL, JWT interceptor, global 401 handling, error messages |
| `src/authUtils.js` | Token storage and expiry check |
| `src/format.js` | ₹ prices, dates, offline image placeholder |
| `src/*Dashboard.jsx` | One dashboard per role (customer, seller, admin) |
