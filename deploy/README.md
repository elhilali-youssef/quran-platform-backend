# Splitting into two GitHub repositories and deploying to a VM

This repository is the **backend** repository. The Angular application in `frontend/` is ignored
by the backend `.gitignore` and is meant to be its own Git repository; the backend CI/CD workflow
is in `.github/workflows/ci.yml`, and the frontend has its own workflow, Dockerfile and nginx
config inside `frontend/.github/workflows/ci.yml`, `frontend/Dockerfile` and `frontend/nginx.conf`.

## What the pipelines do

Backend (`.github/workflows/ci.yml`):

1. **test** (every push/PR): `mvn -B -ntp verify`, then `python3 scripts/merge-openapi.py --check`.
2. **images** (push to `main` or manual run): builds the root `Dockerfile` once per service
   (`access-service`, `quran-service`, `classroom-service`, `learning-service`,
   `notification-service`, `reporting-service`, `admin-service`, `platform-gateway`) and pushes
   to GHCR as `ghcr.io/<owner>/<backend-repo>-<service>:sha-<commit>` and `:latest`.
3. **deploy** (push to `main` or manual run): SSHes to the VM, syncs `docker-compose.prod.yml`,
   `infra/` and `deploy/.env.production.example`, logs in to GHCR, pulls the backend images and
   runs `docker compose -f docker-compose.prod.yml up -d` for the backend + infrastructure
   services. The VM must already have a `.env` file.

Frontend (`frontend/.github/workflows/ci.yml`):

1. **test** (every push/PR): `npm ci`, `python3 scripts/generate-models.py --check`,
   `npm test -- --watch=false`, `npm run build`.
2. **image** (push to `main` or manual run): builds `frontend/Dockerfile` (Angular production
   bundle served by nginx, with `/api` proxied to `platform-gateway:8080`) and pushes
   `ghcr.io/<owner>/<frontend-repo>:sha-<commit>` and `:latest`.
3. **deploy** (push to `main` or manual run): SSHes to the same VM and runs
   `docker compose -f docker-compose.prod.yml pull frontend` and `up -d frontend`.

The backend deploy only manages backend + infrastructure services, and the frontend deploy only
manages `frontend`, so the two repositories never need to check out each other. Run the backend
pipeline once (and create the VM `.env`) before the first frontend deploy.

## 1. Create and push the two repositories

No Git repository or remote exists yet. Create two empty repositories on GitHub (for example
`quran-backend` and `quran-frontend`) with default branch `main`; keep them private or public as
you prefer. The workflows derive image names from the repository owner and repository name, so
use those names in the VM `.env` below (or update `BACKEND_IMAGE_PREFIX` / `FRONTEND_IMAGE`).

Backend, from the repository root (the backend `.gitignore` already excludes `frontend/`,
build output, local data, `.env`, and tool attachments):

```bash
git init -b main
git add .
git status                 # confirm frontend/, targets, .env and data are NOT staged
git commit -m "Initial backend"
git remote add origin git@github.com:<owner>/<backend-repo>.git
git push -u origin main
```

The backend `.dockerignore` already excludes `infra/`, `docs/`, `scripts/`, etc. from the image
build; the deploy job syncs `infra/` separately.

Frontend, from the frontend directory (now its own repository root):

```bash
cd frontend
git init -b main
git add .
git status                 # confirm node_modules, dist, .angular and .claude are NOT staged
git commit -m "Initial frontend"
git remote add origin git@github.com:<owner>/<frontend-repo>.git
git push -u origin main
```

Only push the frontend after the backend pipeline has deployed the stack at least once (see
below). If you edit the backend OpenAPI contract, update this repository's snapshot manually:

```bash
# in the frontend repository
cp /path/to/backend/docs/openapi.yaml docs/openapi.yaml
python3 scripts/generate-models.py
```

`npm test`/CI's `generate-models.py --check` will fail if `src/app/core/api/models.ts` and
`docs/openapi.yaml` drift apart.

## 2. Configure GitHub secrets and variable (both repositories)

Add these under **Settings → Secrets and variables → Actions** in **both** repositories:

| Kind | Name | Value |
| --- | --- | --- |
| Secret | `VM_HOST` | VM public IP or hostname |
| Secret | `VM_USER` | SSH user (must be able to run `docker` and `docker compose`) |
| Secret | `VM_SSH_KEY` | Private SSH key (PEM/OpenSSH) for that user |
| Secret | `VM_PORT` | Optional, defaults to `22` |
| Variable | `VM_APP_DIR` | Optional, defaults to `quran-platform` (relative to the SSH user's home; an absolute path also works) |

The deploy job uses the workflow's automatic `GITHUB_TOKEN` to log in to GHCR (`docker login
ghcr.io`). That requires the workflow `packages: write` permission (already set). If the VM later
needs to pull images manually outside a workflow, either make both GHCR packages public
(**Packages → package → Package settings → Change visibility**) or create a classic PAT with
`read:packages` and run `docker login ghcr.io` on the VM once.

## 3. Prepare the VM (one time)

The VM needs Docker Engine with the Compose v2 plugin (`docker compose version`), SSH access, and
enough RAM for PostgreSQL, Keycloak, seven JVMs, the gateway and nginx (4 GB recommended;
2 GB may be tight with all services).

On the VM, allow only the public HTTP port in the firewall (and 443 later for TLS):

```bash
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
# Do NOT open 5432, 8080, 8081, 8101-8107 or 9000-9444.
```

The first backend workflow run will sync the deployment files and then stop with a message if
`.env` is missing. Do one of the following once:

- **Option A (workflow bootstrap):** let the first backend push run; after its deploy job stops
  with `Missing .../.env`, SSH to the VM:

  ```bash
  ssh <vm-user>@<vm-host>
  cd quran-platform                 # or $VM_APP_DIR
  cp .env.production.example .env
  nano .env                         # fill in every placeholder below
  ```

  Then re-run the **Backend CI/CD** workflow (Actions → Run workflow) or push a small commit.

- **Option B (manual copy before first push):** from your local backend checkout:

  ```bash
  ssh <vm-user>@<vm-host> 'mkdir -p quran-platform'
  scp docker-compose.prod.yml <vm-user>@<vm-host>:quran-platform/
  scp -r infra <vm-user>@<vm-host>:quran-platform/
  scp deploy/.env.production.example <vm-user>@<vm-host>:quran-platform/
  ssh <vm-user>@<vm-host> 'cd quran-platform && cp .env.production.example .env && nano .env'
  ```

In `.env`, at minimum set:

- `BACKEND_IMAGE_PREFIX=ghcr.io/<owner>/<backend-repo>` (the backend workflow pushes
  `<prefix>-<service>:latest`, matching the compose file).
- `FRONTEND_IMAGE=ghcr.io/<owner>/<frontend-repo>`.
- `APP_CORS_ALLOWED_ORIGINS=http://<vm-ip-or-domain>` (include `:port` if `APP_PORT` is not 80).
- Long random values for `POSTGRES_PASSWORD`, `APP_INTERNAL_API_KEY`, `APP_TOKEN_SECRET`,
  `KEYCLOAK_ADMIN_PASSWORD`. For example: `openssl rand -hex 32`.
- Keep `KEYCLOAK_BFF_CLIENT_SECRET` and `KEYCLOAK_ADMIN_CLIENT_SECRET` matching
  `infra/keycloak/realm-export.json` for a test VM (`dev-only-change-me-bff-secret` and
  `dev-only-change-me-admin-secret`). Before any real deployment, rotate the client secrets in
  Keycloak (or the realm export) and in `.env` together.
- `APP_AUTH_COOKIE_SECURE=false` while testing over plain HTTP; set it to `true` only with HTTPS.

Start order:

1. Push the backend repository and let **Backend CI/CD** pass (test → images → deploy).
2. Confirm the frontend has not started yet (expected): `docker compose -f docker-compose.prod.yml ps`.
3. Push the frontend repository and let **Frontend CI/CD** pass (test → image → deploy).
4. Open `http://<vm-ip-or-domain>/` in a browser. `curl http://<vm-ip-or-domain>/healthz`
   should return `ok`.

## 4. First admin user

1. Open the app and **register** a normal account.
2. Grant it the platform-admin role in Keycloak. Keycloak is only bound to VM loopback, so use an
   SSH tunnel from your machine:

   ```bash
   ssh -L 8081:127.0.0.1:8081 <vm-user>@<vm-host>
   ```

   Open `http://localhost:8081`, log in with `KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD`, choose
   realm `quran-platform` → **Users** → select your user → **Role mapping** → assign
   `PLATFORM_ADMIN`. Sign out of the app and log in again so the new token includes the role.

The app proxies `/api` through nginx on the same origin, so session cookies are first-party and
Keycloak is never exposed to the browser. The backend's Warsh text and EveryAyah audio are
imported on first start and cached in the `quran-data` volume; the first startup may take a
while. EveryAyah audio is non-commercial-use only — keep the visible attributions and link back.

## 5. Operations and production notes

- **Logs/status:** `cd ~/quran-platform && docker compose -f docker-compose.prod.yml ps` and
  `docker compose -f docker-compose.prod.yml logs -f quran-service`.
- **Updates:** push to `main` in either repository; its workflow tests, pushes a new image and
  restarts only its services.
- **Rollback:** set `IMAGE_TAG=sha-<commit>` in `.env` (use a backend SHA for backend services
  and a frontend SHA for the frontend service), then run
  `docker compose -f docker-compose.prod.yml pull <services> && docker compose -f docker-compose.prod.yml up -d <services>`.
- **Data:** PostgreSQL, Keycloak (dev H2 file store), and the service `/data` uploads live in
  named Docker volumes (`postgres-data`, `keycloak-data`, `quran-data`, `classroom-data`,
  `learning-data`). Back them up or move to managed services before relying on them.
- **HTTPS:** put a TLS-terminating reverse proxy (for example Caddy) in front of the VM's port 80
  or set `APP_PORT=127.0.0.1:8088` and proxy to it; then set
  `APP_CORS_ALLOWED_ORIGINS=https://<domain>` and `APP_AUTH_COOKIE_SECURE=true`.
- **Hardening:** rotate all dev defaults, replace `start-dev` H2 Keycloak with a production
  Keycloak/PostgreSQL setup, disable `APP_AUTO_PROVISION` where appropriate, and review
  `README.md` → *Known limitations / production hardening* (including the EveryAyah
  non-commercial terms and the KFGQPC attribution).
