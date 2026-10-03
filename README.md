# Game-Map-Project

Location-based map game: a React + Leaflet frontend and a Spring Boot backend.
The backend serves both the API and the built frontend.

```
backend/game-map/   Spring Boot API + WebSocket server (Java 21, Maven), port 8081
frontend/           React + TypeScript + Vite app (dev server on port 5173)
postman/            Postman environments for testing the API
```

## Requirements

- **Java 21** (the backend will not build on older versions; check with `java -version`)
- **Node.js 20+** and **pnpm** (check with `node -v` and `pnpm -v`; install pnpm with `corepack enable`)

You do not need to install Maven: the backend ships with the Maven wrapper (`mvnw`).

## Development (hot reload)

Start the backend:

```bash
cd backend/game-map
./mvnw spring-boot:run          # macOS / Linux
mvnw.cmd spring-boot:run        # Windows
```

If `./mvnw` says "Permission denied", run `chmod +x mvnw` once.
If you have several JDKs installed, point Maven at Java 21, for example:
`JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./mvnw spring-boot:run`

In a second terminal, start the frontend dev server:

```bash
cd frontend
pnpm install       # first time, or after package.json changes
pnpm dev
```

Open http://localhost:5173. Vite forwards `/rooms` and the `/game` websocket to the backend on 8081,
so start the backend first.

## Running from the backend only

```bash
cd frontend && pnpm build          # outputs into backend/game-map/src/main/resources/static
cd ../backend/game-map && ./mvnw spring-boot:run
```

Open http://localhost:8081. Rerun `pnpm build` after frontend changes. Any path that isn't a file or API route
(e.g. `/room/123456`) returns `index.html`, so the frontend can handle its own routes on reload.
