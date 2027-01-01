// Load test for the game server (k6, https://k6.io).
//
// Every virtual user (VU) plays like the client does:
// select character -> join lobby -> poll lobby every 1 s -> shop -> fight
// (poll the match every 0.5 s, submit one ability per turn) -> quit.
//
// Usage: see loadtest/README.md. Options are environment variables:
//   BASE_URL          server address              (default http://localhost:7070)
//   PROTOCOL_VERSION  value of the protocol header (default 2.0.0)
//   PROFILE           smoke | load | stress | login (default smoke)
//   PLAYERS           concurrent players for load, maximum for stress (default 100)
//   DURATION          how long load keeps PLAYERS busy                 (default 10m)
//   USER_PREFIX       prefix of the test accounts                      (default lt)

import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';
import exec from 'k6/execution';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:7070';
const PROTOCOL_VERSION = __ENV.PROTOCOL_VERSION || '2.0.0';
const PROFILE = __ENV.PROFILE || 'smoke';
const PLAYERS = parseInt(__ENV.PLAYERS || '100', 10);
const DURATION = __ENV.DURATION || '10m';
const USER_PREFIX = __ENV.USER_PREFIX || 'lt';
const PASSWORD = 'load-test-password-123'; // 15+ characters, like the server requires

// Same intervals as the client (LobbyPoller, BattleScreen).
const LOBBY_POLL_SECONDS = 1;
const FIGHT_POLL_SECONDS = 0.5;
// The server always has 8 selectable characters (GameContent.IMPLEMENTED_CHARACTERS).
const CHARACTER_IDS = [0, 1, 2, 3, 4, 5, 6, 7];
// 60 s lobby + 3 s preview + three rounds of shop, fight and transitions
// (15 + 150 + 4.5 + 9.5 + 4.5 s each), plus polling and network margin.
const MAX_GAME_SECONDS = 12 * 60;
const GAME_ITERATION_DURATION = `${MAX_GAME_SECONDS + 60}s`; // allow time for cleanup

const gamesFinished = new Counter('games_finished');
const gamesAborted = new Counter('games_aborted');
const conflicts = new Counter('conflicts_409');
const gameDuration = new Trend('game_duration', true);

// Number of test accounts: one per concurrent player (a login replaces the session token,
// so two VUs must never share an account).
const ACCOUNTS = PROFILE === 'smoke' ? 2 : PLAYERS;

const profiles = {
  // 2 players play one game against each other: checks that the script works.
  smoke: {
    game: { executor: 'per-vu-iterations', vus: 2, iterations: 1, maxDuration: GAME_ITERATION_DURATION, exec: 'playGame' },
  },
  // Ramp up to PLAYERS, keep them playing for DURATION, ramp down.
  load: {
    game: {
      executor: 'ramping-vus', exec: 'playGame', startVUs: 0,
      gracefulRampDown: GAME_ITERATION_DURATION,
      gracefulStop: GAME_ITERATION_DURATION,
      stages: [
        { duration: '2m', target: PLAYERS },
        { duration: DURATION, target: PLAYERS },
        { duration: '1m', target: 0 },
      ],
    },
  },
  // Increase the players step by step up to PLAYERS to find where the server breaks.
  stress: {
    game: {
      executor: 'ramping-vus', exec: 'playGame', startVUs: 0,
      gracefulRampDown: GAME_ITERATION_DURATION,
      gracefulStop: GAME_ITERATION_DURATION,
      stages: [
        { duration: '2m', target: Math.ceil(PLAYERS * 0.25) },
        { duration: '3m', target: Math.ceil(PLAYERS * 0.25) },
        { duration: '2m', target: Math.ceil(PLAYERS * 0.5) },
        { duration: '3m', target: Math.ceil(PLAYERS * 0.5) },
        { duration: '2m', target: PLAYERS },
        { duration: '5m', target: PLAYERS },
        { duration: '1m', target: 0 },
      ],
    },
  },
  // Every account logs in once, all at the same time (password hashing is the costly part).
  login: {
    login: { executor: 'per-vu-iterations', vus: PLAYERS, iterations: 1, maxDuration: '5m', exec: 'loginBurst' },
  },
};

if (!profiles[PROFILE]) {
  throw new Error(`Unknown PROFILE "${PROFILE}". Use smoke, load, stress or login.`);
}

export const options = {
  scenarios: profiles[PROFILE],
  setupTimeout: '15m', // registering many accounts takes a while (password hashing)
  thresholds: {
    // Targets agreed by the team.
    http_req_failed: ['rate<0.01'],
    'http_req_duration{kind:poll}': ['p(95)<300'],
    'http_req_duration{kind:action}': ['p(95)<500'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'max'],
};

// 409 Conflict is a normal game answer in some places (e.g. "Not in a match" while the
// shop is still open, "turn is no longer current"). Counted separately, not as an error.
const OK_OR_CONFLICT = http.expectedStatuses({ min: 200, max: 299 }, 409);

function headers(token) {
  const h = { 'protocol-version': PROTOCOL_VERSION, 'Content-Type': 'application/json' };
  if (token) {
    h.Authorization = `Bearer ${token}`;
  }
  return h;
}

function request(method, path, token, body, name, kind, allowConflict) {
  const params = {
    headers: headers(token),
    tags: { name: name || path, kind },
  };
  if (allowConflict) {
    params.responseCallback = OK_OR_CONFLICT;
  }
  const payload = body === undefined ? null : JSON.stringify(body);
  const res = http.request(method, `${BASE_URL}${path}`, payload, params);
  if (res.status === 409) {
    conflicts.add(1, { name: name || path });
  }
  return res;
}

function json(res) {
  try {
    return res.json();
  } catch (e) {
    return null;
  }
}

function pick(list) {
  return list[Math.floor(Math.random() * list.length)];
}

function username(i) {
  return `${USER_PREFIX}_${String(i).padStart(4, '0')}`;
}

// Runs once before the test: creates the accounts, or logs in if they already exist.
export function setup() {
  const res = http.get(`${BASE_URL}/protocol-version`);
  if (res.status !== 200 || json(res)?.protocolVersion !== PROTOCOL_VERSION) {
    throw new Error(`Server at ${BASE_URL} not reachable or protocol is not ${PROTOCOL_VERSION}: ${res.status} ${res.body}`);
  }

  const tokens = [];
  for (let i = 1; i <= ACCOUNTS; i++) {
    const body = { username: username(i), password: PASSWORD };
    let r = request('POST', '/api/auth/register', null, body, 'setup register', 'setup', true);
    if (r.status === 409) { // account exists from an earlier run
      r = request('POST', '/api/auth/login', null, body, 'setup login', 'setup');
    }
    const token = json(r)?.session_token;
    if (!token) {
      throw new Error(`Could not get a session token for ${username(i)}: ${r.status} ${r.body}`);
    }
    tokens.push(token);
  }
  return { tokens };
}

// One iteration = one complete game of one player.
export function playGame(data) {
  const token = data.tokens[(exec.vu.idInTest - 1) % data.tokens.length];
  const started = Date.now();

  request('POST', '/api/character/select', token, { character_id: pick(CHARACTER_IDS) },
    'POST /api/character/select', 'action');

  let res = request('POST', '/api/lobby/join', token, undefined, 'POST /api/lobby/join', 'action', true);
  if (res.status === 409) { // still in a lobby from an aborted iteration: leave and rejoin
    request('POST', '/api/lobby/quit', token, undefined, 'POST /api/lobby/quit', 'action', true);
    res = request('POST', '/api/lobby/join', token, undefined, 'POST /api/lobby/join', 'action');
  }
  if (!check(res, { 'joined lobby': (r) => r.status === 204 })) {
    gamesAborted.add(1);
    sleep(5);
    return;
  }

  let shopVersionBought = -1;
  const deadline = started + MAX_GAME_SECONDS * 1000;
  let finished = false;
  while (Date.now() < deadline) {
    res = request('GET', '/api/lobby', token, undefined, 'GET /api/lobby', 'poll', true);
    if (res.status === 409) { // Lost membership does not establish a tournament result.
      break;
    }
    const lobby = json(res);
    if (!lobby) {
      sleep(LOBBY_POLL_SECONDS);
      continue;
    }

    if (lobby.phase === 'SHOP' && lobby.stateVersion !== shopVersionBought) {
      shopVersionBought = lobby.stateVersion;
      shop(token);
    } else if (lobby.phase === 'FIGHT') {
      fight(token, lobby.lobbyId, deadline);
    } else if (res.status === 200 && lobby.phase === 'FINISHED') {
      finished = true;
      break;
    }
    sleep(LOBBY_POLL_SECONDS);
  }

  if (finished) {
    gamesFinished.add(1);
    gameDuration.add(Date.now() - started);
  } else {
    gamesAborted.add(1);
  }
  request('POST', '/api/lobby/quit', token, undefined, 'POST /api/lobby/quit', 'action', true);
}

function shop(token) {
  const res = request('GET', '/api/shop', token, undefined, 'GET /api/shop', 'poll', true);
  const s = json(res);
  if (res.status !== 200 || !s || s.selectedOfferIndex !== null || s.offers.length === 0) {
    return;
  }
  sleep(1 + Math.random() * 3); // player reads the offers
  request('POST', '/api/shop/buy', token,
    { lobbyId: s.lobbyId, stateVersion: s.stateVersion, offerIndex: Math.floor(Math.random() * s.offers.length) },
    'POST /api/shop/buy', 'action', true);
}

// Polls the match like BattleScreen until it is finished, submitting one ability per turn.
function fight(token, lobbyId, deadline) {
  let submittedTurn = 0;
  let thinkUntil = 0;
  while (Date.now() < deadline) {
    const res = request('GET', '/api/fight', token, undefined, 'GET /api/fight', 'poll', true);
    if (res.status !== 200) {
      return; // 409 "Not in a match" (e.g. eliminated) or lobby gone
    }
    const m = json(res);
    if (!m || m.status === 'FINISHED') {
      return;
    }
    if (m.mySubmittedAbility === null && submittedTurn !== m.turnNumber) {
      if (thinkUntil === 0) {
        thinkUntil = Date.now() + 1000 + Math.random() * 3000; // player chooses an ability
      } else if (Date.now() >= thinkUntil) {
        const energy = m.self ? m.self.currentEnergy : 0;
        const affordable = m.myAbilities.filter((a) => a.energyCost <= energy);
        const ability = pick(affordable.length > 0 ? affordable : m.myAbilities);
        request('POST', '/api/fight/select', token,
          { lobbyId, matchId: m.matchId, turn: m.turnNumber, ability },
          'POST /api/fight/select', 'action', true);
        submittedTurn = m.turnNumber;
        thinkUntil = 0;
      }
    }
    sleep(FIGHT_POLL_SECONDS);
  }
}

// PROFILE=login: all accounts log in at the same moment.
export function loginBurst() {
  const i = exec.vu.idInTest;
  const res = request('POST', '/api/auth/login', null, { username: username(i), password: PASSWORD },
    'POST /api/auth/login', 'action');
  check(res, { 'logged in': (r) => r.status === 200 });
}
