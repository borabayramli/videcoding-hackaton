import { FormEvent, useState } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { login, errorMessage } from '../api';
import { isAuthenticated } from '../auth';

export default function LoginPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? '/planning';

  const [username, setUsername] = useState<string>(
    sessionStorage.getItem('last_user') ?? 'TCUTOMBUL'
  );
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (isAuthenticated()) {
    navigate(from, { replace: true });
    return null;
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(username.trim(), password);
      sessionStorage.setItem('last_user', username.trim());
      navigate(from, { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="login-shell">
      <form className="login-box" onSubmit={onSubmit}>
        <h1>AI Agile Manager</h1>
        <p className="sub">Jira credentials → bearer token (OAuth ROPC).</p>

        <div className="form-row">
          <label>Username</label>
          <input
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            autoFocus
            autoComplete="username"
            required
          />
        </div>
        <div className="form-row">
          <label>Password</label>
          <input
            type="password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            autoComplete="current-password"
            required
          />
        </div>

        {error && <div className="error">{error}</div>}

        <div className="form-actions">
          <button type="submit" disabled={busy} style={{ width: '100%' }}>
            {busy ? <span className="spinner" /> : null}
            {busy ? 'Login...' : 'Giriş yap'}
          </button>
        </div>

        <div className="divider" />
        <div className="muted" style={{ fontSize: 12 }}>
          Backend: <span className="code">http://localhost:8080</span>
        </div>
      </form>
    </div>
  );
}
