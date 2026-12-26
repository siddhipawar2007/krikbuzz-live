/* Shared helpers. All user-supplied text is inserted with textContent, never innerHTML. */
const $ = (id) => document.getElementById(id);
const MATCH_ID = new URLSearchParams(location.search).get('id') || 'demo';

/** el('div', {class: 'x', onclick: fn}, child, 'text') */
function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(attrs)) {
    if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
    else if (value !== false && value != null) node.setAttribute(key, value === true ? '' : value);
  }
  node.append(...children.flat().filter((c) => c != null && c !== false));
  return node;
}

const session = {
  read() { try { return JSON.parse(localStorage.getItem('krik-session')); } catch { return null; } },
  write(value) { try { localStorage.setItem('krik-session', JSON.stringify(value)); } catch { /* private mode */ } },
  clear() { try { localStorage.removeItem('krik-session'); } catch { /* private mode */ } },
};

async function api(path, { method = 'GET', body } = {}) {
  const headers = {};
  const current = session.read();
  if (current) headers.Authorization = `Bearer ${current.token}`;
  if (body) headers['Content-Type'] = 'application/json';
  const response = await fetch(path, { method, headers, body: body && JSON.stringify(body) });
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    if (response.status === 401 && current) { session.clear(); renderNav(); }
    throw Object.assign(new Error(data?.message || `Request failed (${response.status})`), { status: response.status });
  }
  return data;
}

const table = (headings, rows, rowClass = () => '') =>
  el('div', { class: 'table-responsive' }, el('table', { class: 'table table-sm align-middle mb-0' },
    el('thead', {}, el('tr', {}, headings.map((h) => el('th', {}, h)))),
    el('tbody', {}, rows.map((r, i) => el('tr', { class: rowClass(i) }, r.map((c) => el('td', {}, String(c))))))));

const ballLabel = (b) => b.wicket ? 'W'
  : ({ WIDE: 'Wd', NO_BALL: 'Nb', BYE: `${b.extras}b`, LEG_BYE: `${b.extras}lb` }[b.extrasType] ?? String(b.runs));
const ballClass = (b) => b.wicket ? 'out' : b.extrasType !== 'NONE' ? 'extra' : b.runs === 4 ? 'four' : b.runs === 6 ? 'six' : '';
const ballChip = (b) => el('span', { class: `ball ${ballClass(b)}` }, ballLabel(b));

function renderNav() {
  const user = session.read()?.user;
  const link = (href, text) => el('a', { class: 'nav-link d-inline-block px-2', href }, text);
  $('nav').replaceChildren(el('nav', { class: 'navbar sticky-top' }, el('div', { class: 'container gap-2' },
    el('a', { class: 'navbar-brand brand', href: 'index.html' }, el('i', { class: 'bi bi-broadcast accent me-1' }),
      'Krikbuzz ', el('span', {}, 'Live')),
    el('div', { class: 'd-flex align-items-center flex-wrap' },
      link('match.html', 'Match'), link('leaderboard.html', 'Leaderboard'),
      user ? link('profile.html', user.name) : null,
      user?.role === 'ADMIN' ? link('admin.html', 'Admin') : null,
      user ? el('button', { class: 'btn btn-sm btn-outline-light ms-2', onclick: () => { session.clear(); location.href = 'index.html'; } }, 'Log out')
        : [el('a', { class: 'btn btn-sm btn-outline-light ms-2', href: 'login.html' }, 'Log in'),
           el('a', { class: 'btn btn-sm btn-accent ms-2', href: 'signup.html' }, 'Sign up')]))));
}
renderNav();
