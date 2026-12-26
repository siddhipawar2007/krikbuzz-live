const balls = new Map();   // seq -> ball, current match only
let cycle = null;

function renderBoard(board) {
  const m = board.match;
  if (cycle !== null && cycle !== m.cycle) {
    // The demo restarted: drop the previous match's deliveries, keep any new ones already received.
    for (const [seq, b] of balls) {
      if (b.cycle !== m.cycle) { balls.delete(seq); document.querySelectorAll(`[data-seq="${seq}"]`).forEach((n) => n.remove()); }
    }
  }
  cycle = m.cycle;
  predictions.board = board;
  const c = board.current;
  $('status').textContent = m.status;
  $('batting').textContent = board.battingTeam;
  $('bowlingTeam').textContent = board.bowlingTeam;
  $('score').textContent = `${c.runs}/${c.wickets}`;
  $('overs').textContent = `(${c.overs}/${board.maxOvers} ov)`;
  $('runRate').textContent = c.runRate.toFixed(2);
  $('chase').textContent = m.result || (m.target ? `Target ${m.target}` : '');
  $('first').textContent = board.previous ? `First innings ${board.previous.runs}/${board.previous.wickets}` : '';
  for (const [id, name] of [['striker', board.striker], ['nonStriker', board.nonStriker]]) {
    const figures = c.batting.find((b) => b.player === name);
    $(id).textContent = name || '–';
    $(`${id}Fig`).textContent = figures ? `${figures.runs} (${figures.balls})` : '0 (0)';
  }
  const bowl = c.bowling.find((b) => b.bowler === board.bowler);
  $('bowler').textContent = board.bowler || '–';
  $('bowlerFig').textContent = bowl ? `${bowl.wickets}/${bowl.runs} (${bowl.overs})` : '';
  $('recent').replaceChildren(...board.recent.map(ballChip));
  $('totals').textContent = `Extras ${c.totalExtras} · Fours ${c.fours} · Sixes ${c.sixes} · Boundaries ${c.fours + c.sixes}`;
  $('scorecard').replaceChildren(
    el('h2', { class: 'section-title' }, `${board.battingTeam} batting`),
    el('div', { class: 'card p-2 mb-3' }, table(['Player', 'R', 'B', '4s', '6s', 'SR', ''],
      c.batting.map((b) => [b.player, b.runs, b.balls, b.fours, b.sixes, b.strikeRate, b.dismissal]))),
    el('h2', { class: 'section-title' }, `${board.bowlingTeam} bowling`),
    el('div', { class: 'card p-2' }, table(['Bowler', 'O', 'M', 'R', 'W', 'Econ'],
      c.bowling.map((b) => [b.bowler, b.overs, b.maidens, b.runs, b.wickets, b.economy]))));
  renderPredictions();
}

/* REST balls use runs for bat runs; WebSocket events use runs for the total. Normalise to bat runs. */
const fromSocket = (e) => ({ ...e, runs: e.batRuns });

function feedItem(b) {
  return el('li', { class: 'list-group-item d-flex gap-3 align-items-start', 'data-seq': b.seq }, ballChip(b),
    el('div', {}, el('div', { class: 'small text-secondary' },
      `Innings ${b.innings} · ${b.over - 1}.${b.ball} · ${b.bowler} to ${b.batsman}`
      + (b.wicket ? ' · WICKET' : '') + (b.extrasType !== 'NONE' ? ` · ${b.extrasType.replace('_', ' ')} ${b.extras}` : '')
      + ` · ${b.runs + b.extras} run(s)`),
      el('div', { class: 'commentary-text' }, b.commentary || 'Commentary on the way…')));
}

function addBall(b) {
  if (balls.has(b.seq)) return;
  balls.set(b.seq, b);
  for (const [id, max] of [['liveFeed', 12], ['commentary', 200]]) {
    $(id).prepend(feedItem(b));
    while ($(id).childElementCount > max) $(id).lastChild.remove();
  }
}

function setCommentary({ seq, text }) {
  document.querySelectorAll(`[data-seq="${Number(seq)}"] .commentary-text`).forEach((n) => { n.textContent = text; });
}

async function start() {
  const base = `/api/matches/${encodeURIComponent(MATCH_ID)}`;
  const reload = async () => renderBoard(await api(base));
  try {
    await reload();
    // Show the last 30 balls, then let the socket replay anything newer than them.
    const recent = predictions.board.recent;
    const latest = recent.length ? recent[recent.length - 1].seq : 0;
    (await api(`${base}/balls?since=${Math.max(0, latest - 30)}`)).balls
      .filter((b) => b.cycle === cycle).forEach(addBall);
    const lastSeq = balls.size ? Math.max(...balls.keys()) : latest;
    await Promise.all([loadChat(), loadLeaderboard(), loadMyPredictions()]);
    let opened = false;
    connectFeed(MATCH_ID, lastSeq, {
      onBall: (e) => addBall(fromSocket(e)),
      onEvent: (type, data) => {
        if (type === 'scoreboard') renderBoard(data);
        else if (type === 'commentary') setCommentary(data);
        else if (type === 'chat') addChat(data);
        else if (type === 'leaderboard') { loadLeaderboard(); loadMyPredictions(); }
      },
      onState: (up) => {
        $('connection').textContent = up ? '● Connected' : 'Reconnecting…';
        if (up && opened) { reload(); loadChat(); loadMyPredictions(); }
        opened = opened || up;
      },
    });
  } catch (error) {
    $('connection').textContent = error.message;
  }
}
start();
