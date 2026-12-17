# Alliances prototype

This is a clean project started separately from the uploaded archive. The archive remains unchanged.

## Structure

- `frontend/`: preserved landing page plus a redesigned responsive workspace. The workspace can run as a browser-only demo or use the new API.
- `backend/`: Spring Boot/MySQL API for accounts, profiles, posts, requests, mentorship, feedback, surveys, reactions, and conversations.
- `docs/`: product decisions and API outline.
- `backend/src/main/resources/db/schema.sql`: fresh MySQL schema designed for this rebuild, rather than copied from the old diagram.

Verification is intentionally postponed. Accounts have a role and profile, but no claim of college verification.

## Current demo

Serve `frontend/` on `http://127.0.0.1:5500` (for example, with VS Code Live Server), then open `index.html`. The landing page links to `workspace.html`. Leave Backend URL blank for the browser-only demo, or enter `http://localhost:8080` to use the API and MySQL. Browser-only records stay in local storage and are not shared with the backend.

## Backend setup

Requires Java 17, Maven, and MySQL. For a new local database, copy `.env.example` to `.env`, replace both sample passwords with local development values, then run `docker compose up -d mysql` from this folder. On first MySQL initialization, Compose applies `schema.sql` to the new `alliances` database. If you already have MySQL, create an empty database and apply `backend/src/main/resources/db/schema.sql` yourself instead.

After MySQL is running and the schema has been applied, open a PowerShell window in `backend/` and run:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/alliances?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC"
$env:DB_USER = "alliances_app"
$env:DB_PASSWORD = Read-Host "MySQL app-user password"
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
mvn spring-boot:run
```

Use the username and password you chose for your MySQL app user. If you use a different database name or port, update `DB_URL`. The JWT secret is generated for this server session and must remain available while the API is running. The app does not auto-create or alter tables. `GET /api/health` checks the database connection. Serve `frontend/` at `http://127.0.0.1:5500` (for example, with VS Code Live Server), open `index.html`, and set Backend URL to `http://localhost:8080` before creating an account. API routes and behavior are outlined in `docs/PRODUCT_AND_API.md`.

The Java source compiles and the browser JavaScript passes a syntax check. I could not run a live database walkthrough here because Docker Desktop’s engine is not running and no local MySQL server is available.
