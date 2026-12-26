const predictions = { history: [], board: null };

function renderPredictions() {
  const board = predictions.board;
  if (!board) return;
  const { cycle, currentInnings: innings } = board.match;
  const over = board.openOver;
  const user = session.read();
  const mine = predictions.history.find((p) => p.cycle === cycle && p.innings === innings && p.over === over);
  $('openOver').textContent = over || '–';
  $('lockStatus').textContent = !user ? 'Log in to predict.'
    : !over ? 'Predictions are closed until the next innings.'
    : mine ? `Submitted: ${mine.bucket}. It locks in when over ${over} starts.`
    : `Open. Locks when the first ball of over ${over} is bowled.`;
  $('buckets').replaceChildren(...['0-5', '6-10', '11+'].map((bucket) => el('button', {
    class: 'btn btn-accent px-4', disabled: !user || !over || !!mine,
    onclick: () => submitPrediction(innings, over, bucket),
  }, bucket)));
  $('myPredictions').replaceChildren(predictions.history.length
    ? table(['Over', 'Innings', 'Pick', 'Status', 'Points'], predictions.history.slice(0, 10).map((p) =>
        [p.over, p.innings, p.bucket, p.status === 'PENDING' ? 'Locked or waiting' : p.status, p.points]))
    : el('span', { class: 'text-secondary' }, 'None yet.'));
}

async function submitPrediction(innings, over, bucket) {
  try {
    predictions.history.unshift(await api(`/api/matches/${encodeURIComponent(MATCH_ID)}/predictions`,
      { method: 'POST', body: { innings, over, bucket } }));
    renderPredictions();
  } catch (error) {
    $('lockStatus').textContent = error.message;
  }
}

async function loadMyPredictions() {
  if (!session.read()) return;
  try {
    predictions.history = (await api('/api/me')).history.filter((p) => p.matchId === MATCH_ID);
    renderPredictions();
  } catch { /* the nav already reflects an expired session */ }
}
