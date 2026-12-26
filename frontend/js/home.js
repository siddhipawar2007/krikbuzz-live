const crest = (name) => el('span', { class: 'crest' }, name.split(' ').map((w) => w[0]).join(''));
const scoreText = (m) => `${m.currentScore}/${m.wickets} (${m.currentOver} ov)`;

function matchCard(m, big) {
  const live = m.status === 'LIVE';
  return el('div', { class: `card ${big ? 'card-glow p-4' : 'p-3'} mb-3` },
    el('div', { class: 'mb-2' }, el('span', { class: `badge ${live ? 'live-badge' : 'text-bg-secondary'}` }, m.status)),
    el('div', { class: 'd-flex align-items-center gap-2 mb-2' }, crest(m.teamA), el('strong', {}, m.teamA)),
    el('div', { class: 'd-flex align-items-center gap-2 mb-2' }, crest(m.teamB), el('strong', {}, m.teamB)),
    live ? el('div', { class: big ? 'score' : 'h5' }, scoreText(m)) : null,
    live ? el('div', { class: 'text-secondary mb-2' }, `${m.currentInnings === 1 ? m.teamA : m.teamB} batting`) : null,
    m.result ? el('div', { class: 'accent' }, m.result) : null,
    m.status !== 'UPCOMING' ? el('a', { class: 'btn btn-accent mt-2', href: `match.html?id=${encodeURIComponent(m.id)}` }, 'View Match') : null);
}

async function refresh() {
  try {
    const [matches, news] = await Promise.all([api('/api/matches'), api('/api/news')]);
    const by = (s) => matches.filter((m) => m.status === s);
    const demo = matches.find((m) => m.id === 'demo');
    $('featured').replaceChildren(demo ? matchCard(demo, true) : '');
    const fill = (id, list, empty) => $(id).replaceChildren(...(list.length ? list.map((m) => matchCard(m)) : [el('p', { class: 'text-secondary' }, empty)]));
    fill('live', by('LIVE'), 'No live match right now.');
    fill('upcoming', by('UPCOMING'), 'No fixtures scheduled.');
    // Finished demo innings are the match history.
    $('results').replaceChildren(...(news.length ? news.slice(0, 4).map((n) => el('div', { class: 'card p-3 mb-2' },
      el('strong', {}, `${n.battingTeam} ${n.runs}/${n.wickets}`), el('small', { class: 'text-secondary' }, `Match ${n.cycle}, innings ${n.number}`)))
      : [el('p', { class: 'text-secondary' }, 'No completed innings yet.')]));
    $('news').replaceChildren(...(news.length ? news.map((n) => el('div', { class: 'col-md-6' }, el('article', { class: 'card p-3 h-100' },
      el('h3', { class: 'h6' }, n.summary), el('ul', { class: 'small text-secondary mb-0' }, n.highlights.map((h) => el('li', {}, h))))))
      : [el('p', { class: 'text-secondary' }, 'Highlights appear when the first innings ends.')]));
  } catch (error) {
    $('featured').replaceChildren(el('div', { class: 'alert alert-danger' }, error.message));
  }
}
refresh();
setInterval(refresh, 5000);
