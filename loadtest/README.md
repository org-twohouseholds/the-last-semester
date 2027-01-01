# Load test

Simulates many players at the same time against the game server and measures response
times, error rate and requests per second. Written for [k6](https://k6.io).

**Never run it against the production server.** Real players would suffer, and the
database would fill up with test accounts. Use the local setup below.

## What the script does

`game.js` lets every virtual user play like the client:

1. `POST /api/character/select` (random character)
2. `POST /api/lobby/join`
3. `GET /api/lobby` every **1 s** (like `LobbyPoller`)
4. Shop phase: `GET /api/shop`, then `POST /api/shop/buy` after 1–4 s
5. Fight phase: `GET /api/fight` every **0.5 s** (like `BattleScreen`) and one
   `POST /api/fight/select` per turn after 1–4 s, with an ability the player can afford
6. Lobby phase `FINISHED`: `POST /api/lobby/quit`, then the next game starts

Before the test, `setup()` creates one account per virtual user (`lt_0001`, `lt_0002`, …)
or logs in if it already exists. Each player needs its own account, because a login
replaces the account's session token.

`409 Conflict` answers that are part of the normal game flow are not counted as errors,
but as `conflicts_409`.

### Game facts that shape the load

| | Value | Source |
|---|---|---|
| Players per lobby | 2 | `Lobby.maxPlayers` |
| Bots fill the lobby after | 60 s | `Server.START_LOBBY_AFTER_MILLIS` |
| Shop phase | max. 15 s | `BalanceConfig.SHOP_MILLIS` |
| Turn | max. 12 s | `Match.TURN_DURATION_MILLIS` |
| Fight phase | max. 150 s | `BalanceConfig.FIGHT_MILLIS` |
| Lobby poll / match poll | 1 s / 0.5 s | `LobbyPoller`, `BattleScreen` |
| Register / login | ~0.2 s / ~0.07 s each (Argon2) | measured locally |

So one player in a fight sends about 2 requests per second.

## Local test environment

### Requirements

- Docker with Docker Compose v2
- JDK 17 and the Android SDK (Gradle configures the `android` module even when only the
  server is built), the same as for normal development
- k6: install it ([k6 installation](https://grafana.com/docs/k6/latest/set-up/install-k6/))
  or use the Docker image `grafana/k6`

Ideally, run k6 on a different machine than the server. Otherwise k6 and the server share
the CPU and the numbers get worse than they are.

### 1. Create test secrets

The server needs three password files in `server/secrets/` (ignored by Git). Use any
values, they are only for this local database:

```sh
mkdir -p server/secrets
for s in db_pw db_root_pw db_tester_pw; do openssl rand -base64 24 > server/secrets/$s; done
chmod 644 server/secrets/*
```

The files must be readable for everyone (`644`): the server runs as the user `app`
inside its container. The same applies to `server/db/init.sql` and `server/db/tester.sh`;
after a normal `git clone` they already are.

### 2. Build and start the server

Only the database and the game server are started. The override file publishes the
server on `localhost:7070`, so Caddy (which would try to get a real certificate) is not
needed.

```sh
./gradlew :server:app:installDist
docker compose -p loadtest -f server/docker-compose.yml -f loadtest/docker-compose.loadtest.yml up -d --build db app
curl http://localhost:7070/protocol-version   # {"protocolVersion":"1.0.0"}
```

On Windows, run the commands in Git Bash.

### 3. Run the test

```sh
k6 run loadtest/game.js                                   # smoke: 2 players, 1 game
k6 run -e PROFILE=load loadtest/game.js                   # 100 players for 10 minutes
k6 run -e PROFILE=stress -e PLAYERS=200 loadtest/game.js  # 25 % → 50 % → 100 % of 200
k6 run -e PROFILE=login loadtest/game.js                  # 100 logins at the same moment
```

With Docker instead of an installed k6 (Linux):

```sh
docker run --rm --network host -v "$PWD/loadtest":/scripts:ro -e PROFILE=smoke grafana/k6 run /scripts/game.js
```

On macOS and Windows, replace `--network host` with `-e BASE_URL=http://host.docker.internal:7070`.

| Variable | Default | Meaning |
|---|---|---|
| `PROFILE` | `smoke` | `smoke`, `load`, `stress` or `login` |
| `PLAYERS` | `100` | concurrent players (`load`), maximum (`stress`), logins (`login`) |
| `DURATION` | `10m` | how long `load` keeps all players busy |
| `BASE_URL` | `http://localhost:7070` | server address |
| `PROTOCOL_VERSION` | `1.0.0` | must match `Protocol.VERSION` |
| `USER_PREFIX` | `lt` | prefix of the test accounts |

Each game has a 12-minute deadline starting before character selection. The smoke
test allows 13 minutes per iteration, including a minute for cleanup. During ramp-down
and at scenario end, `load` and `stress` give ongoing iterations the same 13-minute
grace period. Allow up to 13 minutes beyond the scheduled stages, plus account setup.

Targets agreed by the team, checked as thresholds in `game.js`:

- **100 concurrent players** (default of `PLAYERS`)
- `p(95)` of polling requests (lobby, fight, shop) below **300 ms**
- `p(95)` of actions (join, buy, select, quit) below **500 ms**
- less than **1 %** failed requests

k6 exits with an error if one of them is missed.

### 4. Watch the server while the test runs

```sh
docker stats                                   # CPU and memory of app and db
docker compose -p loadtest -f server/docker-compose.yml logs -f app
```

Things that may become a bottleneck:

- password hashing (Argon2) on register and login
- the global lock `synchronized (lobbies)` that every lobby, shop and fight request takes
- the database connection pool (HikariCP default: 10 connections)

### 5. Stop and reset

```sh
docker compose -p loadtest -f server/docker-compose.yml -f loadtest/docker-compose.loadtest.yml down -v
```

`-v` also deletes the database volume, including all test accounts.

## What to write down after a run

- profile, number of players, duration, machine(s) used
- `http_req_duration` p(95) for `kind:poll` and `kind:action`, `http_req_failed`, `http_reqs`
- `games_finished`, `games_aborted`, `conflicts_409`
- highest CPU and memory of `app` and `db` from `docker stats`
- the number of players at which response times or errors started to rise
