# OLGAX HR Frontend

The `hr-frontend` package is the web interface for the OLGAX HR Management System. It is built with Next.js 16 App Router, React 19, TypeScript, Tailwind CSS 4, Base UI, and Lucide React.

The UI provides:

- Employee directory, search, creation, editing, profile viewing, and deletion
- Department management
- Salary structures and deduction configuration
- Payroll run creation, approval, payment status, payslips, and PDF downloads
- Contractor payment management and sandbox synchronization

## Prerequisites

- Node.js 20 or 22
- npm
- The Spring Boot backend available locally or through Docker Compose

## Local development

From this directory:

```bash
npm install
npm run dev
```

Open <http://localhost:3000>.

The development server expects the backend at `http://localhost:8080/api/v1`. The same-origin `/api/v1` rewrite is configured in `next.config.ts`; `API_INTERNAL_URL` controls the server-side proxy destination.

```powershell
$env:API_INTERNAL_URL="http://localhost:8080"
npm run dev
```

```bash
API_INTERNAL_URL=http://localhost:8080 npm run dev
```

Some existing client components also use `http://127.0.0.1:8080/api/v1` directly. Keep the backend available on port `8080` when running the frontend locally.

## Available scripts

| Command | Purpose |
| --- | --- |
| `npm run dev` | Start the Next.js development server |
| `npm run build` | Create a production build |
| `npm run start` | Start the built standalone application |
| `npm run lint` | Run ESLint |

## Docker

For the complete application stack, use the repository-root Compose file:

```bash
docker compose up -d --build
```

The frontend container uses `API_INTERNAL_URL=http://backend:8080` and proxies browser requests from `/api/v1` to the Spring Boot service over the Compose network.

See [DEPLOYMENT.md](../DEPLOYMENT.md) for environment variables, backup/restore procedures, and deployment guidance.

## Project layout

```text
hr-frontend/
├── app/
│   ├── layout.tsx       # Shared navigation and metadata
│   ├── page.tsx         # Employee management
│   ├── departments/     # Department management
│   └── payroll/         # Payroll and contractor UI
├── components/          # Domain and reusable UI components
├── lib/                 # Shared frontend utilities
├── public/              # Static assets
└── next.config.ts        # API rewrite and Next.js configuration
```
