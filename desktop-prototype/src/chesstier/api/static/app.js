const UNICODE = {
  p: "♟", r: "♜", n: "♞", b: "♝", q: "♛", k: "♚",
  P: "♙", R: "♖", N: "♘", B: "♗", Q: "♕", K: "♔",
};

const boardEl = document.getElementById("board");
const phaseEl = document.getElementById("phase");
const profileEl = document.getElementById("profile");
const eventsEl = document.getElementById("events");
const coachOutput = document.getElementById("coach-output");

let highlightSquares = new Set();
let chess = new Chess();

function renderBoard(fen) {
  if (fen) chess.load(fen);
  boardEl.innerHTML = "";
  const board = chess.board();
  for (let r = 0; r < 8; r++) {
    for (let c = 0; c < 8; c++) {
      const sq = document.createElement("div");
      const isLight = (r + c) % 2 === 0;
      sq.className = `square ${isLight ? "light" : "dark"}`;
      const file = String.fromCharCode(97 + c);
      const rank = 8 - r;
      const name = `${file}${rank}`;
      if (highlightSquares.has(name)) sq.classList.add("highlight");
      const piece = board[r][c];
      sq.textContent = piece ? UNICODE[piece.type === piece.type.toUpperCase() ? piece.type.toUpperCase() : piece.type] : "";
      if (piece) {
        sq.textContent = piece.color === "w"
          ? UNICODE[piece.type.toUpperCase()]
          : UNICODE[piece.type];
      }
      boardEl.appendChild(sq);
    }
  }
}

function pushEvent(text) {
  const li = document.createElement("li");
  li.textContent = text;
  eventsEl.prepend(li);
}

async function refreshStatus() {
  const res = await fetch("/api/status");
  const data = await res.json();
  profileEl.innerHTML = `
    <dt>Jogador</dt><dd>${data.profile.name}</dd>
    <dt>Rating estimado</dt><dd>${data.profile.estimated_rating}</dd>
    <dt>Elo do motor</dt><dd>${data.profile.engine_elo}</dd>
    <dt>Partidas</dt><dd>${data.profile.games_played} (V${data.profile.wins} D${data.profile.losses} E${data.profile.draws})</dd>
    <dt>Modo tabuleiro</dt><dd>${data.board_mode}${data.board_connected ? " · conectado" : ""}</dd>
  `;
  if (data.game) {
    phaseEl.textContent = `Fase: ${data.game.phase} · Você: ${data.game.user_color}`;
    renderBoard(data.game.fen);
  } else {
    phaseEl.textContent = "Nenhuma partida ativa";
    renderBoard();
  }
}

function connectWs() {
  const proto = location.protocol === "https:" ? "wss" : "ws";
  const ws = new WebSocket(`${proto}://${location.host}/ws/events`);
  ws.onmessage = (ev) => {
    const msg = JSON.parse(ev.data);
    if (msg.kind === "ping") return;
    if (msg.kind === "engine_move") {
      highlightSquares = new Set([msg.detail.from_sq, msg.detail.to_sq]);
      pushEvent(`Motor: ${msg.detail.san} (${msg.detail.uci})`);
    } else if (msg.kind === "user_move") {
      highlightSquares = new Set();
      pushEvent(`Você: ${msg.detail.san}`);
    } else if (msg.kind === "game_over") {
      pushEvent(`Fim: ${msg.detail.result}`);
    } else if (msg.kind === "coach_review") {
      coachOutput.textContent = msg.detail.review;
      pushEvent("Coach: revisão pós-partida disponível");
    } else {
      pushEvent(`${msg.kind}: ${JSON.stringify(msg.detail)}`);
    }
    refreshStatus();
  };
  ws.onclose = () => setTimeout(connectWs, 1500);
}

document.getElementById("btn-start-white").onclick = async () => {
  await fetch("/api/game/start", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ user_color: "white" }),
  });
  highlightSquares = new Set();
  await refreshStatus();
};

document.getElementById("btn-start-black").onclick = async () => {
  await fetch("/api/game/start", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ user_color: "black" }),
  });
  highlightSquares = new Set();
  await refreshStatus();
};

document.getElementById("btn-reset").onclick = async () => {
  await fetch("/api/game/reset", { method: "POST" });
  highlightSquares = new Set();
  await refreshStatus();
};

document.getElementById("sim-form").onsubmit = async (e) => {
  e.preventDefault();
  const uci = document.getElementById("uci").value.trim();
  const res = await fetch("/api/simulate/move", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ uci }),
  });
  if (!res.ok) {
    const err = await res.json();
    pushEvent(`Erro: ${err.detail}`);
  }
};

async function askCoach(path, body) {
  coachOutput.textContent = "Gerando…";
  const res = await fetch(path, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body || {}),
  });
  const data = await res.json();
  coachOutput.textContent = data.content;
}

document.getElementById("btn-lesson-opening").onclick = () =>
  askCoach("/api/coach/lesson", { topic: "Desenvolvimento e centro", phase: "opening" });
document.getElementById("btn-lesson-middlegame").onclick = () =>
  askCoach("/api/coach/lesson", { topic: "Planos e tática", phase: "middlegame" });
document.getElementById("btn-lesson-endgame").onclick = () =>
  askCoach("/api/coach/lesson", { topic: "Reis ativos e oposição", phase: "endgame" });
document.getElementById("btn-progress").onclick = () => askCoach("/api/coach/progress");

refreshStatus();
connectWs();
