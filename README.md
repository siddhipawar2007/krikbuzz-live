# Krikbuzz Live

Real-time cricket match centre: live scores, ball-by-ball commentary, over predictions, leaderboard,
fan chat and a grounded AI assistant. Java 21, Spring Boot 3, MongoDB, Bootstrap 5, vanilla JavaScript.

## Verification status (read this first)

| Area | Status |
|---|---|
| Scoring, replay ordering, points, leaderboard, rate limit, moderation fallback, answer grounding | 43 JUnit 5 tests **passed** |
| `loadtest/LoadTest.java`, 50 clients | **Passed against a temporary stand-in server** (real replay/scoring classes, in-memory storage), not against Spring Boot + MongoDB |
| Home, match, scorecard, leaderboard, signup pages | Rendered on desktop and mobile widths against the same stand-in |
| Login, signup submit, predictions, chat, ask, profile, admin pages | **Not exercised** |
| Spring Boot layer, `pom.xml`, `ServiceTest`, `ApiContractTest` | **Never compiled or run** (no access to Maven Central or MongoDB where this was written) |
| Gemini calls | **Never called** |

Run `mvn test` first. Expect to fix some compile or configuration errors.

## Run locally

1. Install **JDK 21** (`java -version`), **Maven 3.9+** (`mvn -v`) and **MongoDB Community** (or create a free
   MongoDB Atlas cluster and use its connection string). The `krikbuzz` database, collections and indexes are
   created on first start.
2. `cp .env.example .env` and edit it. Spring does not read `.env` itself, so export it:

   macOS / Linux / Git Bash: `set -a; . ./.env; set +a` (quote any value containing `&` or spaces)

   PowerShell:
   ```powershell
   Get-Content .env | Where-Object { $_ -match '^\w+=' } | ForEach-Object { $k,$v = $_ -split '=',2; Set-Item "env:$k" $v }
   ```
3. `cd backend` then `mvn spring-boot:run`
4. Open http://localhost:8080

The frontend is packaged into the jar from `../frontend` and served by Spring Boot, so there is one origin and
no CORS setup. After editing frontend files, restart the app.

**Accounts.** The admin is whatever you set in `ADMIN_EMAIL` / `ADMIN_PASSWORD`. Register a fan on the
signup page (for example `fan@krikbuzz.local`). No password is stored in the code.

## Tests

| Command | What runs |
|---|---|
| `./run-core-tests.sh <junit-platform-console-standalone.jar>` | The 43 core tests, JDK only (Linux, macOS, Git Bash) |
| `cd backend && mvn test` | Core and Mockito tests |
| `MONGODB_TEST_URI=mongodb://localhost:27017/krikbuzz_test mvn test` | Also the API contract test |
| `java loadtest/LoadTest.java http://localhost:8080 50 60` | 50 WebSocket clients, 10 reconnecting; prints PASS or FAIL |

Not yet covered by tests: WebSocket through Spring, admin status, simulator innings transitions, Gemini failures.

## REST API

Send `Authorization: Bearer <token>` where auth is shown. Errors are `{"status","message","timestamp"}`.

| Method and path | Auth | Notes |
|---|---|---|
| GET `/api/health` | none | `{"status":"ok"}` |
| POST `/api/auth/signup` | none | `{name,email,password}` returns 201 `{token,user}`; 409 duplicate |
| POST `/api/auth/login` | none | `{token,user}`; 401, 429 |
| GET `/api/matches` | none | list |
| GET `/api/matches/{id}` | none | scoreboard and scorecard |
| GET `/api/matches/{id}/balls?since=&limit=` | none | `{"balls":[]}`, ascending, at most 5000 per call |
| POST `/api/matches/{id}/predictions` | fan | `{innings,over,bucket}`; 201, 409 locked or duplicate |
| GET `/api/matches/{id}/leaderboard` | none | ranked entries |
| GET `/api/matches/{id}/chat?page=&size=` | none | history |
| POST `/api/matches/{id}/chat` | fan | `{text}`; 201, 422 abusive, 429, 503 moderation down |
| POST `/api/matches/{id}/ask` | fan | `{question}` returns `{answer}` |
| POST `/api/matches/{id}/simulate` | admin | bowls one ball |
| GET `/api/me`, GET `/api/news` | fan, none | profile, innings summaries |
| GET `/api/admin/status`, POST `/api/admin/simulator/start` or `stop` | admin | dashboard |

```bash
curl -s localhost:8080/api/health
curl -s -X POST localhost:8080/api/auth/signup -H 'Content-Type: application/json' \
  -d '{"name":"Test Fan","email":"fan@krikbuzz.local","password":"local-fan-password"}'
```

## WebSocket

`ws://host/ws?matchId=demo&since=<last seq>`, server to client only. Try it in the browser console:
`new WebSocket('ws://localhost:8080/ws?matchId=demo&since=0').onmessage = e => console.log(e.data)`

- `ball`: `{type,seq,matchId,innings,over,ball,runs,wicket,score,wickets,...}`. `runs` is the total for the
  delivery; `batRuns` and `extras` split it.
- `scoreboard`, `commentary`, `chat`, `leaderboard`: `{type,data}`.

**Replay.** A ball is saved before it is published, and a client is registered before its history is queried.
Each client has one mailbox and only ever sends `lastSent + 1`; duplicates are dropped and gaps are re-read from
MongoDB. A slow client is caught up from the database instead of growing an unbounded queue.

## Design decisions

- **Stored balls are the truth.** The innings is rebuilt from them before every delivery.
- **Restarts keep history.** `seq` never resets; `cycle` increases each time the demo restarts. The prediction
  unique key therefore includes `cycle`.
- **One simulator.** A lease in the `locks` collection plus a unique `(matchId, seq)` index.
- **Predictions.** Only the next over is open. It locks just before its first ball is saved.
  An over cut short by the end of an innings is scored on the runs made; one never started is void.
- **Ask the Match.** Java recognises the question and computes the answer. The fan's text never reaches Gemini.
  Gemini only rephrases, and its wording is discarded if it adds a number or player. Only the listed kinds of
  question are supported.
- **Moderation.** Block list, then Gemini. If Gemini is unavailable, only simple cheering words are accepted.
- **Commentary** is asynchronous with rule-based fallback. At one ball every 2.5 s (24 a minute), a free Gemini
  quota may be exceeded, in which case many lines will be rule-based.
- **Tokens** are kept in `localStorage`; the UI inserts user text only with `textContent`.

## Deployment

`cd backend && mvn clean package`, then `java -jar target/krikbuzz-live-1.0.0.jar` with the variables set
in the host's environment. Use MongoDB Atlas (or a managed MongoDB) and put HTTPS in front; the page then uses
`wss` automatically. The host must support long-lived WebSocket connections.

## Scaling

No load beyond 50 clients has been tried, and nothing here shows it can serve 100,000 fans.

To run several instances:
1. After saving a ball, the simulator instance publishes it on a Redis channel `match:{id}`. Every instance
   subscribes and calls `hub.publish`. Redis pub/sub may drop messages; the sequence check repairs that from MongoDB
   when the next ball arrives.
2. Move rate limits to Redis, and publish chat and scoreboard events the same way.
3. Cache the scoreboard and recent balls; replace per-client replay queries with that cache to survive
   reconnect storms.
4. Replace the in-Java leaderboard (it reads every result) with incrementally updated per-user totals.
5. Use a MongoDB replica set, a load balancer with high connection limits, and load-test at each step.
