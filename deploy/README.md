# Deploying to a VM (VirtualBox / Ubuntu and remote VMs)

The project is split into two GitHub repositories:

- **Backend:** `elhilali-youssef/quran-platform-backend` (this repository; `frontend/` is ignored).
- **Frontend:** `elhilali-youssef/quran-platform-frontend` (standalone Angular workspace).

Replace the owner/repository names if you rename either repository.

## 1. What the pipelines do

Backend (`.github/workflows/ci.yml`):

1. **test** (every push/PR): `mvn -B -ntp verify`, then `python3 scripts/merge-openapi.py --check`.
2. **images** (push to `main` or manual run): builds the root `Dockerfile` once per service
   (`access-service`, `quran-service`, `classroom-service`, `learning-service`,
   `notification-service`, `reporting-service`, `admin-service`, `platform-gateway`) and pushes
   to GHCR as `ghcr.io/<owner>/<backend-repo>-<service>:sha-<commit>` and `:latest`.
3. **deploy** (push to `main` or manual run): **skipped by default.** When the repository
   variable `DEPLOY_ENABLED=true` is set, it SSHes to the VM, syncs
   `docker-compose.prod.yml`, `infra/` and `deploy/.env.production.example`, logs in to GHCR,
   pulls the backend/infrastructure images and runs `docker compose -f docker-compose.prod.yml
   up -d` for the backend + infrastructure services.

Frontend (`frontend/.github/workflows/ci.yml`, in the frontend repository):

1. **test** (every push/PR): `npm ci`, `python3 scripts/generate-models.py --check`,
   `npm test -- --watch=false`, `npm run build`.
2. **image** (push to `main` or manual run): builds `frontend/Dockerfile` (Angular production
   bundle served by nginx, with `/api` proxied to `platform-gateway:8080`) and pushes
   `ghcr.io/<owner>/<frontend-repo>:sha-<commit>` and `:latest`.
3. **deploy** (push to `main` or manual run): **skipped by default** for the same reason. When
   `DEPLOY_ENABLED=true`, it SSHes to the VM and runs
   `docker compose -f docker-compose.prod.yml pull frontend` and `up -d frontend`.

Why the deploy jobs are off by default: GitHub-hosted Actions runners run on the public
internet and **cannot reach a VirtualBox VM behind NAT or a private LAN IP**. The test and image
jobs still run normally, so the recommended workflow for a VirtualBox VM is the manual
pull-based deployment in section 2.

## 2. Recommended for VirtualBox: manual pull-based deployment

Images are built and pushed to GHCR by GitHub Actions. The VM pulls them itself. This works
through VirtualBox NAT because all connections are outbound from the VM.

### 2.1 VirtualBox settings

Give the VM:

- **4–6 GB RAM** (4 GB is a minimum; the stack runs PostgreSQL, Keycloak, seven services, the
  gateway and nginx)
- **2+ CPUs**
- **25 GB disk**

Recommended network: keep **NAT** and add port forwarding in VirtualBox → VM → Settings →
Network → Adapter 1 → Advanced → Port Forwarding:

| Name | Protocol | Host Port | Guest Port |
| --- | --- | ---: | ---: |
| SSH | TCP | 2222 | 22 |
| HTTP | TCP | 8080 | 80 |

From the host laptop:

- App URL: `http://localhost:8080`
- SSH: `ssh -p 2222 <vm-user>@localhost`

If host port `8080` is already in use, pick another host port (for example `18080`) and use
that port in the browser URL and in `APP_CORS_ALLOWED_ORIGINS`.

**Alternative — Bridged Adapter:** switch Adapter 1 to Bridged Adapter. The VM gets its own LAN
IP (find it with `ip -4 addr show`). Use `APP_PORT=80` and open `http://<vm-ip>` from devices on
the same network. That exact URL must be set in `APP_CORS_ALLOWED_ORIGINS`.

### 2.2 Prepare Ubuntu inside the VM

The VM needs outbound internet access (GHCR pulls and the Warsh/EveryAyah imports). On the VM:

```bash
sudo apt update
sudo apt install -y git curl openssh-server
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker "$USER"
sudo systemctl enable --now docker ssh
```

Log out and back in (or run `newgrp docker`), then verify:

```bash
docker compose version
```

If the Docker convenience script does not yet recognize your Ubuntu release, use Ubuntu's
packages instead:

```bash
sudo apt install -y docker.io docker-compose-v2
sudo usermod -aG docker "$USER"
sudo systemctl enable --now docker
```

Allow the guest firewall ports (if `ufw` is enabled):

```bash
sudo ufw allow OpenSSH
sudo ufw allow 80/tcp
```

Do not expose PostgreSQL, Keycloak, the gateway or the service ports publicly.

### 2.3 Clone the deployment files and create `.env` on the VM

```bash
git clone https://github.com/elhilali-youssef/quran-platform-backend.git ~/quran-platform
cd ~/quran-platform
cp deploy/.env.production.example .env
nano .env
```

The deployment only needs `docker-compose.prod.yml`, `infra/` and `.env`; cloning the backend
repository provides the compose file, infra files and env template together.

Set at minimum, in `~/quran-platform/.env`:

```env
GHCR_OWNER=elhilali-youssef
BACKEND_IMAGE_PREFIX=ghcr.io/elhilali-youssef/quran-platform-backend
FRONTEND_IMAGE=ghcr.io/elhilali-youssef/quran-platform-frontend
IMAGE_TAG=latest

APP_PORT=80
APP_CORS_ALLOWED_ORIGINS=http://localhost:8080
APP_AUTH_COOKIE_SECURE=false

POSTGRES_PASSWORD=<long random value>
APP_INTERNAL_API_KEY=<long random value>
APP_TOKEN_SECRET=<long random value>

KEYCLOAK_ADMIN=admin
KEYCLOAK_ADMIN_PASSWORD=<long random value>
KEYCLOAK_BFF_CLIENT_SECRET=dev-only-change-me-bff-secret
KEYCLOAK_ADMIN_CLIENT_SECRET=dev-only-change-me-admin-secret
```

Generate random values with `openssl rand -hex 24` (or `openssl rand -hex 32`). Notes:

- `APP_CORS_ALLOWED_ORIGINS` must be the **exact browser origin**. For the NAT example that is
  `http://localhost:8080`; for Bridged use `http://<vm-ip>`; for a different host port use
  `http://localhost:<host-port>`.
- Keep `KEYCLOAK_BFF_CLIENT_SECRET` and `KEYCLOAK_ADMIN_CLIENT_SECRET` equal to the values in
  `infra/keycloak/realm-export.json` for the test VM (`dev-only-change-me-bff-secret` and
  `dev-only-change-me-admin-secret`). Before any real production use, rotate them in Keycloak
  (or the realm export) and `.env` together.
- `APP_AUTH_COOKIE_SECURE=false` is required while testing over plain HTTP; set it to `true`
  only when the public URL is HTTPS.
- Do not commit `.env`; it is excluded by `.gitignore`.

### 2.4 Give the VM access to the GHCR images

GHCR packages created by Actions are **private by default**. Choose one:

- **Make the packages public:** GitHub → your avatar → **Packages** → open each package →
  **Package settings** → **Change visibility** → Public. There are 8 backend service packages
  and 1 frontend package.
- **Log in on the VM with a token:** create a classic GitHub PAT with the `read:packages` scope
  and run on the VM:

  ```bash
  read -rs -p "GHCR PAT: " GHCR_PAT; echo
  printf '%s' "$GHCR_PAT" | docker login ghcr.io -u elhilali-youssef --password-stdin
  ```

  Use the token, not your GitHub account password. Docker saves the login under
  `~/.docker/config.json` for later pulls.

### 2.5 Start the stack and verify

Wait until all `images` / `image` jobs in both GitHub Actions runs are green. On the VM:

```bash
cd ~/quran-platform
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
docker compose -f docker-compose.prod.yml ps
```

Watch the first startup (Warsh text and EveryAyah audio are imported into the `quran-data`
volume and can take several minutes):

```bash
docker compose -f docker-compose.prod.yml logs -f quran-service
```

From the host laptop:

```bash
curl http://localhost:8080/healthz    # should print: ok
```

Then open `http://localhost:8080/` in the browser. For Bridged networking, use
`http://<vm-ip>` in place of `http://localhost:8080`.

The frontend nginx proxies `/api/` to `platform-gateway:8080` over the Compose network, so
browser requests are same-origin and Keycloak is never exposed to the browser.

### 2.6 First admin user

1. Open the app and register a normal account.
2. Grant it the platform-admin role in Keycloak. Keycloak is bound to the VM's loopback, so use
   an SSH tunnel from the host.

   NAT port-forward setup (`2222` → guest SSH):

   ```bash
   ssh -p 2222 -L 18081:127.0.0.1:8081 <vm-user>@localhost
   ```

   Bridged setup:

   ```bash
   ssh -L 18081:127.0.0.1:8081 <vm-user>@<vm-ip>
   ```

3. Open `http://localhost:18081`, log in with `KEYCLOAK_ADMIN` /
   `KEYCLOAK_ADMIN_PASSWORD`, choose realm `quran-platform` → **Users** → select your user →
   **Role mapping** → assign `PLATFORM_ADMIN`.
4. Sign out of the app and log in again so the new token includes the role.

### 2.7 Updates, rollback, logs and data

Every push to `main` in either repository runs tests and pushes fresh GHCR images (the deploy
jobs stay skipped while `DEPLOY_ENABLED` is unset). To deploy the new `latest` images on the VM:

```bash
cd ~/quran-platform
docker compose -f docker-compose.prod.yml pull
docker compose -f docker-compose.prod.yml up -d
```

After pulling compose/infra changes from Git, run the same commands.

- **Logs/status:**
  ```bash
  docker compose -f docker-compose.prod.yml ps
  docker compose -f docker-compose.prod.yml logs -f quran-service
  ```
- **Rollback / pin a version:** set `IMAGE_TAG=sha-<commit>` in `.env` (use a backend commit SHA
  for backend services and a frontend SHA for the frontend service), then run
  `docker compose -f docker-compose.prod.yml pull <services>` and
  `docker compose -f docker-compose.prod.yml up -d <services>`.
- **Data:** PostgreSQL, Keycloak's dev file store, and service `/data` uploads live in named
  Docker volumes (`postgres-data`, `keycloak-data`, `quran-data`, `classroom-data`,
  `learning-data`). They survive container recreation. Back them up before relying on them.

## 3. Optional: automated SSH deploy from GitHub Actions

Only use this when the VM is reachable from GitHub Actions (for example a cloud VM with a
public IP, or a VM connected through Tailscale/another tunnel). It does **not** work with a
VirtualBox NAT VM or an ordinary private LAN IP.

Add these in **both** repositories under **Settings → Secrets and variables → Actions**:

| Kind | Name | Value |
| --- | --- | --- |
| Secret | `VM_HOST` | Public IP or hostname reachable from the runner |
| Secret | `VM_USER` | SSH user that can run `docker compose` without `sudo` |
| Secret | `VM_SSH_KEY` | Private SSH key for that user |
| Secret | `VM_PORT` | Optional, defaults to `22` |
| Variable | `VM_APP_DIR` | Optional, defaults to `quran-platform` relative to the SSH user's home |
| Variable | `DEPLOY_ENABLED` | `true` to enable the deploy jobs |

The deploy jobs use the workflow's automatic `GITHUB_TOKEN` (`packages: write`, already set) to
log in to GHCR. Create `.env` on the VM first as in section 2.3; the backend job will sync
`docker-compose.prod.yml`, `infra/` and `.env.production.example` and then pull/start the backend
services. The frontend job only updates the `frontend` service.

For a VirtualBox VM behind NAT that still needs automated deploys, the alternative is to install
a **GitHub self-hosted Actions runner inside the VM** and run the deploy job there (the runner
connects outbound to GitHub). That requires changing the deploy jobs' `runs-on` target.

## 4. Repositories and OpenAPI contract sync

The backend `.gitignore` excludes `frontend/`, and the frontend has its own `.git` repository.
Keep the frontend's contract snapshot in sync after backend API changes:

```bash
# in the frontend repository
cp /path/to/quran-platform-backend/docs/openapi.yaml docs/openapi.yaml
python3 scripts/generate-models.py
```

Frontend CI runs `python3 scripts/generate-models.py --check` and fails if `docs/openapi.yaml`
and `src/app/core/api/models.ts` drift.

## 5. Production notes

- **Rotate all dev defaults** before exposing anything beyond a test VM: PostgreSQL password,
  Keycloak admin password, internal API key, token secret, and the two Keycloak client secrets
  (update Keycloak/realm export and `.env` together).
- **Keycloak:** the Compose file uses `start-dev` with a persistent `keycloak-data` volume (H2
  file store) for easy testing. Replace it with a production Keycloak backed by PostgreSQL
  before relying on it.
- **HTTPS:** put a TLS-terminating reverse proxy (for example Caddy) in front of the VM and
  set `APP_CORS_ALLOWED_ORIGINS=https://<domain>` and `APP_AUTH_COOKIE_SECURE=true`.
- **EveryAyah terms:** EveryAyah audio is non-commercial-use only. Keep the visible reciter
  credits, EveryAyah.com attribution and link-back, and do not alter the audio. Disable or
  replace the default audio source before any commercial deployment.
- **KFGQPC text:** keep the KFGQPC Warsh attribution and license notices; see the root
  `README.md` → *Known limitations / production hardening*.
