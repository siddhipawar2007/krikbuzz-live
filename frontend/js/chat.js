const seenChat = new Set();

function addChat(m) {
  if (seenChat.has(m.id)) return;
  seenChat.add(m.id);
  const log = $('chatLog');
  const atBottom = log.scrollHeight - log.scrollTop - log.clientHeight < 60;
  log.append(el('div', { class: 'mb-2' }, el('strong', { class: 'accent' }, m.username), ' ',
    el('small', { class: 'text-secondary' }, new Date(m.createdAt).toLocaleTimeString()), el('div', {}, m.text)));
  while (log.childElementCount > 200) log.firstChild.remove();
  if (atBottom) log.scrollTop = log.scrollHeight;
}

async function loadChat() {
  (await api(`/api/matches/${encodeURIComponent(MATCH_ID)}/chat`)).forEach(addChat);
}

$('chatForm').addEventListener('submit', async (event) => {
  event.preventDefault();
  const input = $('chatText');
  const text = input.value.trim();
  if (!text) return;
  $('chatError').classList.add('d-none');
  try {
    if (!session.read()) throw new Error('Log in to chat.');
    addChat(await api(`/api/matches/${encodeURIComponent(MATCH_ID)}/chat`, { method: 'POST', body: { text } }));
    input.value = '';
  } catch (error) {
    $('chatError').textContent = error.message;
    $('chatError').classList.remove('d-none');
  }
});
