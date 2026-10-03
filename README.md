# Game-Map-Project

Location-based map game: a React + Leaflet frontend and a Spring Boot backend.

```
backend/game-map/   Spring Boot API + WebSocket server (Java 21, Maven), port 8081
frontend/           React + TypeScript + Vite app, port 5173
postman/            Postman environments for testing the API
```

## Requirements

- **Java 21** (the backend will not build on older versions; check with `java -version`)
- **Node.js 20+** and npm (check with `node -v`)

You do not need to install Maven: the backend ships with the Maven wrapper (`mvnw`).

## Start the backend

```bash
cd backend/game-map
./mvnw spring-boot:run          # macOS / Linux
mvnw.cmd spring-boot:run        # Windows
```

The server runs on http://localhost:8081.

If `./mvnw` says "Permission denied", run `chmod +x mvnw` once.
If you have several JDKs installed, point Maven at Java 21, for example:
`JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./mvnw spring-boot:run`

## Start the frontend

In a second terminal:

```bash
cd frontend
npm install        # first time, or after package.json changes
npm run dev
```

Open http://localhost:5173. The frontend talks to the backend at `http://localhost:8081`,
so start the backend first.
