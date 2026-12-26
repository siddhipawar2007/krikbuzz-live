/* The role check here only shapes the page. The server enforces ADMIN on every call. */
async function loadStatus() {
  try {
    const s = await api('/api/admin/status');
    $('adminError').classList.add('d-none');
    $('adminBody').classList.remove('d-none');
    const stat = (label, value) => el('div', { class: 'col-6 col-md-3' }, el('div', { class: 'card p-3 h-100' },
      el('div', { class: 'small text-secondary' }, label), el('div', { class: 'h5 mb-0' }, String(value))));
    $('stats').replaceChildren(stat('Match', `${s.match.status} · ${s.match.currentScore}/${s.match.wickets} (${s.match.currentOver})`),
      stat('Simulator', s.simulatorRunning ? 'Running' : 'Stopped'), stat('Connected fans', s.connectedFans),
      stat('Predictions', s.predictions), stat('Database', s.database),
      stat('Gemini', s.geminiConfigured ? 'Configured' : 'Not configured'),
      stat('Uptime', `${Math.floor(s.uptimeSeconds / 60)} min`));
    const item = (text) => el('li', { class: 'list-group-item small' }, text);
    $('adminBalls').replaceChildren(...s.recentBalls.slice().reverse().map((b) =>
      item(`#${b.seq} · ${b.over - 1}.${b.ball} · ${b.batsman} · ${ballLabel(b)}`)));
    $('adminChat').replaceChildren(...s.recentChat.slice().reverse().map((c) => item(`${c.username}: ${c.text}`)));
  } catch (error) {
    $('adminBody').classList.add('d-none');
    $('adminError').textContent = error.message;
    $('adminError').classList.remove('d-none');
  }
}

document.querySelectorAll('[data-action]').forEach((button) => button.addEventListener('click', async () => {
  const action = button.dataset.action;
  try {
    await api(action === 'ball' ? '/api/matches/demo/simulate' : `/api/admin/simulator/${action}`, { method: 'POST' });
  } catch (error) {
    alert(error.message);
  }
  loadStatus();
}));

loadStatus();
setInterval(loadStatus, 3000);
