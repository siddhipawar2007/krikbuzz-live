const form = $('loginForm') || $('signupForm');
const isSignup = form.id === 'signupForm';

form.addEventListener('submit', async (event) => {
  event.preventDefault();
  if (isSignup) $('confirm').setCustomValidity($('confirm').value === $('password').value ? '' : 'mismatch');
  form.classList.add('was-validated');
  if (!form.checkValidity()) return;

  const button = form.querySelector('button');
  const label = button.textContent;
  button.disabled = true;
  button.replaceChildren(el('span', { class: 'spinner-border spinner-border-sm me-2' }), 'Please wait');
  $('error').classList.add('d-none');
  try {
    const body = { email: $('email').value.trim(), password: $('password').value };
    if (isSignup) body.name = $('name').value.trim();
    session.write(await api(isSignup ? '/api/auth/signup' : '/api/auth/login', { method: 'POST', body }));
    location.href = 'match.html';
  } catch (error) {
    $('error').textContent = error.message;
    $('error').classList.remove('d-none');
    button.disabled = false;
    button.textContent = label;
  }
});
