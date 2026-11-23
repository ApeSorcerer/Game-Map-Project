# Game Map Project

A real-time, location-based multiplayer game hosting application built using React, TypeScript, Spring Boot, WebSockets and PostgreSQL.

The application is intended to be used by friend groups or event coordinators for hosting and playing games such as tag, hide & seek,<br>
airsoft, paintball, manhunt, etc. A 'host', that is, the person who creates the game and sets the rules, can create multiple game types <br>
by changing the game's settings. This was the objective for the application; you are not limited to playing one type of game.<br>
It is not *just* a 'tag app' or 'hide & seek app'.<br>

The application allows users to create and join multiplayer game rooms, organise into teams, configure game settings<br>
and 
interact through a shared live map. Players' locations are updated in real time, with visibility controlled by the 
game's<br> settings and team rules.
It serves as a central hub for viewing and interacting with the allowed play area, your teammates, <br>opponents,
your position with regard to the boundary while a game is active.
## Features

- **Game Rooms:** Create and join multiplayer rooms using unique room codes.
- **Team Management:** Create teams and assign players to different teams.
- **Live Location Tracking:** Real-time player location updates using WebSockets.
- **Location Visibility:** Configurable location visibility, including exact and approximate locations.
- **Game Boundaries:** Customisable map boundaries and boundary alerts.
- **Power-ups:** In-game power-ups that provide additional gameplay functionality.
- **Persistent Storage:** PostgreSQL database integration using Spring Data JPA.
- **Host Controls:** Hosts can configure game settings and manage the game.
- **Game Presets:** Hosts can save a game configuration and reuse it later using a sign in.
- **Shrinking Playable Zone**: Hosts can configure a shrinking boundary to force players closer together.

## Technologies Used

| Component | Technology |
|---|---|
| Frontend | React, TypeScript, Vite |
| Styling | Tailwind CSS |
| Mapping | Leaflet, OpenStreetMap |
| Backend | Java 21, Spring Boot |
| Communication | REST API, WebSockets |
| Database | PostgreSQL |
| ORM | Spring Data JPA, Hibernate |
| Package Manager | pnpm |
| External Access | Cloudflare Tunnel |

## Requirements

Before running the application, ensure you have installed:

- [Java JDK 21](https://adoptium.net/)
- [Node.js](https://nodejs.org/)
- [pnpm](https://pnpm.io/installation)
- [PostgreSQL](https://www.postgresql.org/)

The backend includes a Maven wrapper, so a separate Maven installation is not required.

## Database Setup

The application uses PostgreSQL to persist game data.

### 1. Install PostgreSQL

Download and install PostgreSQL from:

https://www.postgresql.org/download/

Make sure the PostgreSQL server is running.

### 2. Create the Database

Create a database called `game_map`.

This can be done through pgAdmin or using the PostgreSQL command line:

```sql
CREATE DATABASE game_map;
```

The application connects using the following default configuration:

- **Database:** `game_map`
- **Host:** `localhost`
- **Port:** `5432`
- **Username:** `postgres`

### 3. Configure the Database Password

The backend requires an environment variable called `DB_PASSWORD`, containing the password for your PostgreSQL user.

Set this variable before starting the backend.

**Windows PowerShell:**

```powershell
$env:DB_PASSWORD = "your_postgres_password"
```

**Windows Command Prompt:**

```cmd
set DB_PASSWORD=your_postgres_password
```

**Linux / macOS:**

```bash
export DB_PASSWORD="your_postgres_password"
```

Replace `your_postgres_password` with the password configured during PostgreSQL installation.

The environment variable must be set in the same terminal session used to launch the backend.

Hibernate automatically manages the database schema, so the tables will be created or updated when the backend starts.

## Running the Application Locally

The frontend and backend run separately during development. You will need two terminal windows.

### 1. Start the Backend

First, ensure PostgreSQL is running and that the `DB_PASSWORD` environment variable has been configured.

Navigate to the backend directory:

```powershell
cd backend/game-map
```

Start the Spring Boot application:

**Windows:**

```powershell
.\mvnw.cmd spring-boot:run
```

**Linux / macOS:**

```bash
./mvnw spring-boot:run
```

The backend runs on:

`http://localhost:8081`

### 2. Start the Frontend

Open a second terminal and navigate to the frontend directory:

```bash
cd frontend
```

Install the dependencies:

```bash
pnpm install
```

Start the Vite development server:

```bash
pnpm run dev
```

The frontend will be available at:

`http://localhost:5173`

Open this address in your browser to use the application.

The frontend communicates with the backend for API requests and WebSocket connections, so both applications must be running.

## Deployment / External Access Using Cloudflare Tunnel

Cloudflare Tunnel allows other people to access the application over the internet without needing to deploy the application to a separate hosting provider.

This project uses a Cloudflare Quick Tunnel, which generates a temporary public URL that forwards requests to the locally running backend.

### 1. Download Cloudflared

Download the Cloudflare Tunnel executable from the official Cloudflare website:

https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/downloads/

For Windows, download the 64-bit executable (usually named something like `cloudflared-windows-amd64.exe`).

### 2. Set Up the Cloudflare Folder

1. Create a folder called `Cloudflare` on your computer. For example, `C:\Cloudflare`.
2. Move the downloaded executable into this folder.
3. Rename the executable from `cloudflared-windows-amd64.exe` to `cloudflared.exe`.

The final file location should look like:

```text
C:\Cloudflare\cloudflared.exe
```

### 3. Prepare the Application

Before starting the tunnel:

1. Make sure PostgreSQL is running.
2. Start the Spring Boot backend.
3. Build the frontend so that the backend can serve the frontend files.

To build the frontend, navigate to the frontend directory and run:

```bash
pnpm install
pnpm run build
```

The production build is placed in the backend's static resources directory.

This is important because Cloudflare will forward requests to the Spring Boot backend on port `8081`, rather than directly to the Vite development server on port `5173`.

### 4. Start Cloudflare Tunnel

Open a new PowerShell terminal.

Navigate into the Cloudflare folder:

```powershell
cd C:\Cloudflare
```

Run the following command:

```powershell
.\cloudflared.exe tunnel --protocol http2 --url http://127.0.0.1:8081
```
**A Note:**
If you are on a network such as Eduroam, you will likely need a VPN to be able to establish the tunnel. 
We can confirm that Proton VPN, which is completely free, works for hosting on Eduroam.

Cloudflared will establish a tunnel and display a public URL similar to:

```text
https://example-name.trycloudflare.com
```

Share this URL with anyone who needs to access the application.

**Important:**
- Keep the Cloudflared terminal open while the application is being used.
- The backend must remain running.
- PostgreSQL must remain running.
- The generated URL is temporary and may change whenever a new tunnel is started.
- The Quick Tunnel does not require a Cloudflare account or a manually configured domain.

## Application Ports

| Service | Port | Address |
|---|---|---|
| Frontend (Vite development) | 5173 | `http://localhost:5173` |
| Backend (Spring Boot) | 8081 | `http://localhost:8081` |
| PostgreSQL | 5432 | `localhost:5432` |

## Important Notes

- PostgreSQL must be running before starting the backend.
- The `DB_PASSWORD` environment variable must be configured before launching Spring Boot.
- Both the frontend and backend must be running when using the application in development mode.
- For external access through Cloudflare, build the frontend and serve it through Spring Boot.
- If frontend changes are made after building, run `pnpm run build` again to update the version served by the backend.


