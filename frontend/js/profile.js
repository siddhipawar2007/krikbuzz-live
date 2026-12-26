(async () => {
  const box = $('profile');
  if (!session.read()) { location.href = 'login.html'; return; }
  try {
    const { user, stats, history } = await api('/api/me');
    const stat = (label, value) => el('div', { class: 'col-6 col-md-3' }, el('div', { class: 'card p-3' },
      el('div', { class: 'small text-secondary' }, label), el('div', { class: 'h3 mb-0' }, String(value))));
    box.replaceChildren(el('h1', { class: 'h3' }, user.name), el('p', { class: 'text-secondary' }, user.email),
      el('div', { class: 'row g-3 mb-3' }, stat('Total points', stats?.points ?? 0), stat('Correct picks', stats?.correct ?? 0),
        stat('Accuracy', `${stats?.accuracy ?? 0}%`), stat('Rank', stats ? `#${stats.rank}` : '–')),
      el('h2', { class: 'section-title' }, 'Prediction history'),
      el('div', { class: 'card p-2' }, history.length
        ? table(['Match', 'Innings', 'Over', 'Pick', 'Status', 'Points'],
            history.map((p) => [p.cycle, p.innings, p.over, p.bucket, p.status, p.points]))
        : el('p', { class: 'm-2 text-secondary' }, 'No predictions yet.')));
  } catch (error) {
    box.textContent = error.message;
  }
})();
