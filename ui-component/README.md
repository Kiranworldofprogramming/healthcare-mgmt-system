# Hospital management: React app for the Spring Boot backend

A React front end that talks to `gateway-service`. It replaces the `ui-component` folder of the Java
project.

**Stack:** React, TypeScript, Vite, React Router.

## Run everything in Docker

1. In the Java project, rename the old `ui-component` folder to `ui-component-old`.
2. Put this `ui-component` folder in its place, next to `docker-compose.yml`.
3. Run `docker compose up -d --build`.
4. Open http://localhost:9090.

## Run only this app while developing

Needs Node.js 22.12 or newer, and the Java services running with the gateway on port 8080.

```bash
npm install
npm run dev     # http://localhost:5173
```

If the gateway runs somewhere else, copy `.env.example` to `.env` and change `BACKEND_URL`.

## How it works with the Java services

- **Login:** `auth-service` returns a token, which is sent with every request as
  `Authorization: Bearer <token>`. It is kept for the browser tab and expires after 24 hours.
- **Records:** a login finds its doctor or patient record by email. That is why an email cannot be
  changed after a record is added.
- **New doctors and patients:** the app adds the record, then creates a login for it with a temporary
  password that is shown once.
- **Patients cannot be deleted,** because `patient-service` has no endpoint for it.

- **Assistant:** `ai-service` must be running and have an AI key. See `README-ai.md`.
- **Guide:** `rag-service` must be running. See `README-rag.md`.
- **Home page chat:** answers about emergencies, symptoms and this website are prepared
  (`src/home/answers.ts`). Other questions go to the guide without a login, which answers them only from
  documents marked "Everyone". All visitors together may ask 100 questions a day
  (`RAG_VISITORS_PER_DAY` in `.env`, 0 turns them off), and `nginx.conf` slows each address to about 10 a
  minute. Behind another proxy, set `real_ip_header` there, or all visitors count as one address.
- **Pharmacy:** `pharmacy-service` and `payment-service` must be running. See `README-pharmacy.md`.
- **Payments:** `payment-service` must be running. See the README next to that folder.

## Security

This app shows each role only its own pages, but apart from `payment-service`, `pharmacy-service`
and `ai-service`, **the Java services do not
check who is calling**.
`GatewayConfig` never attaches `AuthenticationFilter`, and anyone can sign up as an admin by calling
`/api/auth/signup`. Keep the system off the internet until both are fixed.

## Where things are

```
src/api.ts               Every call to the backend
src/auth.tsx             Login and who is signed in
src/App.tsx              Pages for each role
src/AppointmentBook.tsx  Appointment list and its actions
src/Layout.tsx           The side menu's links for each role, and the phone menu
src/Header.tsx           Greeting, alerts and account menu
src/Footer.tsx           The bottom of every page but the landing page
src/theme.ts             The chosen colour and light or dark look, with ThemePicker.tsx
src/PopCard.tsx          Cards that pop out when clicked
src/home/                The home page's moving pictures and its chatbot (answers.ts has the answers)
src/pages/               One file per page (People.tsx is Patients, and shares parts with Doctors)
src/razorpay.ts          Opens Razorpay for card and UPI
src/forms.tsx, ui.tsx    Shared forms and dialogs
src/styles.css           All styling, with every shade worked out from one colour at the top
nginx.conf               Serves the app in Docker and forwards /api to the gateway
```
