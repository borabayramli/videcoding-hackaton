import { Navigate, NavLink, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { useEffect, useState } from 'react';
import LoginPage from './pages/Login';
import PlanningPage from './pages/Planning';
import DecompositionPage from './pages/Decomposition';
import ReviewPage from './pages/Review';
import { getSession, isAuthenticated } from './auth';
import { logout } from './api';

function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const location = useLocation();
  if (!isAuthenticated()) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  return <>{children}</>;
}

function Shell({ children }: { children: React.ReactNode }) {
  const navigate = useNavigate();
  const [username, setUsername] = useState<string>('');

  useEffect(() => {
    const s = getSession();
    if (s) setUsername(s.username);
  }, []);

  async function handleLogout() {
    await logout();
    navigate('/login');
  }

  return (
    <div className="app">
      <nav className="nav">
        <span className="brand">AI Agile Manager</span>
        <NavLink to="/planning"      className={({ isActive }) => (isActive ? 'active' : '')}>Planning</NavLink>
        <NavLink to="/decomposition" className={({ isActive }) => (isActive ? 'active' : '')}>Decomposition</NavLink>
        <NavLink to="/review"        className={({ isActive }) => (isActive ? 'active' : '')}>Sprint Review</NavLink>
        <div className="spacer" />
        <span className="user">{username}</span>
        <button className="secondary" onClick={handleLogout}>Çıkış</button>
      </nav>
      <div className="container">{children}</div>
    </div>
  );
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/" element={<Navigate to="/planning" replace />} />
      <Route
        path="/planning"
        element={
          <ProtectedRoute>
            <Shell><PlanningPage /></Shell>
          </ProtectedRoute>
        }
      />
      <Route
        path="/decomposition"
        element={
          <ProtectedRoute>
            <Shell><DecompositionPage /></Shell>
          </ProtectedRoute>
        }
      />
      <Route
        path="/review"
        element={
          <ProtectedRoute>
            <Shell><ReviewPage /></Shell>
          </ProtectedRoute>
        }
      />
      <Route path="*" element={<Navigate to="/planning" replace />} />
    </Routes>
  );
}
