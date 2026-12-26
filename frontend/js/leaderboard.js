async function loadLeaderboard() {
  const box = $('leaderboard');
  try {
    const rows = await api(`/api/matches/${encodeURIComponent(MATCH_ID)}/leaderboard`);
    box.replaceChildren(rows.length
      ? table(['Rank', 'Fan', 'Points', 'Correct', 'Accuracy'],
          rows.slice(0, 100).map((r) => [r.rank, r.username, r.points, r.correct, `${r.accuracy}%`]),
          (i) => rows[i].rank <= 3 ? `podium-${rows[i].rank}` : '')
      : el('p', { class: 'text-secondary m-2' }, 'No scored predictions yet.'));
  } catch (error) {
    box.textContent = error.message;
  }
}
if (!$('score')) { loadLeaderboard(); setInterval(loadLeaderboard, 10000); }
