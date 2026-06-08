import { useEffect, useState } from 'react';
import {
  analyzeBlocker,
  errorMessage,
  getBacklog,
  getVelocity,
  predictSizing,
} from '../api';
import {
  BlockerAnalysis,
  JiraIssue,
  SizingEstimate,
  VelocityReport,
} from '../types';

const DEFAULT_JQL =
  '"İlgili Squad" = "CHICAGOBILLS" AND status != Closed ORDER BY priority DESC, updated DESC';

export default function PlanningPage() {
  const [jql, setJql] = useState('');
  const [velocity, setVelocity] = useState<VelocityReport | null>(null);
  const [issues, setIssues] = useState<JiraIssue[]>([]);
  const [total, setTotal] = useState(0);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [selected, setSelected] = useState<JiraIssue | null>(null);

  const [sizing, setSizing] = useState<SizingEstimate | null>(null);
  const [sizingBusy, setSizingBusy] = useState(false);
  const [sizingError, setSizingError] = useState<string | null>(null);

  const [blocker, setBlocker] = useState<BlockerAnalysis | null>(null);
  const [blockerBusy, setBlockerBusy] = useState(false);
  const [blockerError, setBlockerError] = useState<string | null>(null);

  useEffect(() => {
    getVelocity().then(setVelocity).catch(() => {});
    loadBacklog('');
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function loadBacklog(overrideJql: string) {
    setLoading(true);
    setError(null);
    setSelected(null);
    setSizing(null);
    setBlocker(null);
    try {
      const r = await getBacklog(overrideJql || undefined, 50);
      setIssues(r.issues || []);
      setTotal(r.total || 0);
    } catch (err) {
      setError(errorMessage(err));
      setIssues([]);
      setTotal(0);
    } finally {
      setLoading(false);
    }
  }

  async function runSizing() {
    if (!selected) return;
    setSizingBusy(true);
    setSizingError(null);
    setSizing(null);
    try {
      setSizing(await predictSizing(selected.key));
    } catch (err) {
      setSizingError(errorMessage(err));
    } finally {
      setSizingBusy(false);
    }
  }

  async function runBlocker() {
    if (!selected) return;
    setBlockerBusy(true);
    setBlockerError(null);
    setBlocker(null);
    try {
      setBlocker(await analyzeBlocker(selected.key));
    } catch (err) {
      setBlockerError(errorMessage(err));
    } finally {
      setBlockerBusy(false);
    }
  }

  function selectIssue(i: JiraIssue) {
    setSelected(i);
    setSizing(null); setSizingError(null);
    setBlocker(null); setBlockerError(null);
  }

  return (
    <>
      <h1 className="page-title">Planning Workspace</h1>
      <p className="page-sub">EPIC-1 · Backlog + AI Sizing + Blocker Analysis</p>

      <div className="grid-3">
        <div className="stat">
          <div className="label">Avg Velocity</div>
          <div className="value accent">{velocity ? velocity.average.toFixed(1) : '—'}</div>
          <div className="muted" style={{ fontSize: 11 }}>SP / sprint (configured window)</div>
        </div>
        <div className="stat">
          <div className="label">Backlog</div>
          <div className="value">{total}</div>
          <div className="muted" style={{ fontSize: 11 }}>open issues</div>
        </div>
        <div className="stat">
          <div className="label">Squad JQL</div>
          <div className="value" style={{ fontSize: 14 }}>CHICAGOBILLS</div>
          <div className="muted" style={{ fontSize: 11 }}>configurable in application.yml</div>
        </div>
      </div>

      <div className="card" style={{ marginTop: 16 }}>
        <h3>Backlog Filter</h3>
        <div className="form-row">
          <label>JQL override (boş = configured default)</label>
          <input
            placeholder={DEFAULT_JQL}
            value={jql}
            onChange={(e) => setJql(e.target.value)}
          />
        </div>
        <div className="form-actions">
          <button onClick={() => loadBacklog(jql)} disabled={loading}>
            {loading ? <span className="spinner" /> : null}
            {loading ? 'Yükleniyor...' : 'Yükle'}
          </button>
          <button className="secondary" onClick={() => { setJql(''); loadBacklog(''); }}>
            Default'a dön
          </button>
        </div>
        {error && <div className="error">{error}</div>}
      </div>

      <div className="grid-2">
        <div className="card">
          <h3>Backlog ({issues.length})</h3>
          {loading && <div className="skeleton" style={{ height: 40 }} />}
          {!loading && issues.length === 0 && <div className="muted">Sonuç yok.</div>}
          {!loading && issues.length > 0 && (
            <div style={{ maxHeight: 480, overflow: 'auto' }}>
              <table>
                <thead>
                  <tr>
                    <th>Key</th>
                    <th>Summary</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody>
                  {issues.map((i) => (
                    <tr
                      key={i.key}
                      onClick={() => selectIssue(i)}
                      className={selected?.key === i.key ? 'selected' : ''}
                      style={{ cursor: 'pointer' }}
                    >
                      <td className="code">{i.key}</td>
                      <td>{(i.fields.summary ?? '').slice(0, 60)}</td>
                      <td><span className="pill">{i.fields.status?.name ?? '—'}</span></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="card">
          <h3>Seçili Issue</h3>
          {!selected && <div className="muted">Soldan bir issue seç.</div>}
          {selected && (
            <>
              <div style={{ marginBottom: 12 }}>
                <div className="code accent">{selected.key}</div>
                <div style={{ fontSize: 15, fontWeight: 600, marginTop: 4 }}>
                  {selected.fields.summary}
                </div>
                <div className="meta" style={{ marginTop: 4 }}>
                  <span className="pill">{selected.fields.issuetype?.name}</span>{' '}
                  <span className="pill">{selected.fields.status?.name}</span>{' '}
                  {selected.fields.priority?.name && <span className="pill">{selected.fields.priority.name}</span>}
                </div>
              </div>
              <div className="form-actions">
                <button onClick={runSizing} disabled={sizingBusy}>
                  {sizingBusy ? <span className="spinner" /> : null}
                  AI Sizing
                </button>
                <button className="secondary" onClick={runBlocker} disabled={blockerBusy}>
                  {blockerBusy ? <span className="spinner" /> : null}
                  Blocker Analysis
                </button>
              </div>
              <div className="divider" />

              {/* Sizing result */}
              {sizingError && <div className="error">Sizing: {sizingError}</div>}
              {sizing && (
                <div className="card" style={{ background: 'var(--panel-2)', marginBottom: 8 }}>
                  <h3>AI Sizing</h3>
                  <div className="row">
                    <div className="stat">
                      <div className="label">Story Point</div>
                      <div className="value accent">{sizing.predictedStoryPoint}</div>
                    </div>
                    <div className="stat">
                      <div className="label">Confidence</div>
                      <div className="value">{sizing.confidenceScore}<small className="muted">/100</small></div>
                    </div>
                    <div className="stat">
                      <div className="label">Risk</div>
                      <div className="value">
                        <span className={`pill ${sizing.riskLevel.toLowerCase()}`}>{sizing.riskLevel}</span>
                      </div>
                    </div>
                  </div>
                  <p style={{ marginTop: 12, marginBottom: 0 }}>{sizing.reasoning}</p>
                </div>
              )}

              {/* Blocker result */}
              {blockerError && <div className="error">Blocker: {blockerError}</div>}
              {blocker && (
                <div className="card" style={{ background: 'var(--panel-2)' }}>
                  <h3>Blocker Analysis</h3>
                  <div className="row" style={{ marginBottom: 8 }}>
                    <div style={{ flex: 2 }}>
                      <div className="label" style={{ color: 'var(--text-dim)', fontSize: 11 }}>Root cause</div>
                      <div>{blocker.rootCause}</div>
                    </div>
                    <div style={{ flex: 0 }}>
                      <span className={`pill ${blocker.riskLevel.toLowerCase()}`}>{blocker.riskLevel}</span>
                    </div>
                  </div>
                  <div className="label" style={{ color: 'var(--text-dim)', fontSize: 11 }}>Recommendations</div>
                  <ul style={{ marginTop: 4 }}>
                    {blocker.recommendations.map((r, idx) => <li key={idx}>{r}</li>)}
                  </ul>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </>
  );
}
