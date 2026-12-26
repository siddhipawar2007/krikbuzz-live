async function askMatch(question) {
  const log = $('askLog');
  const reply = el('div', { class: 'mb-3' }, 'Checking the match data…');
  log.append(el('div', { class: 'text-end accent' }, question), reply);
  try {
    if (!session.read()) throw new Error('Log in to ask questions.');
    reply.textContent = (await api(`/api/matches/${encodeURIComponent(MATCH_ID)}/ask`, { method: 'POST', body: { question } })).answer;
  } catch (error) {
    reply.textContent = error.message;
  }
  log.scrollTop = log.scrollHeight;
}

$('askForm').addEventListener('submit', (event) => {
  event.preventDefault();
  const question = $('question').value.trim();
  if (question) askMatch(question);
  $('question').value = '';
});

['Who is the top scorer?', 'What is the current score?', 'How many runs in the previous over?'].forEach((q) =>
  $('suggestions').append(el('button', { class: 'btn btn-sm btn-outline-light', type: 'button', onclick: () => askMatch(q) }, q)));
