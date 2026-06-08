import { useState } from 'react';
import { errorMessage, sprintReview } from '../api';
import { SprintReviewResult } from '../types';

export default function ReviewPage() {
  const [sprintId, setSprintId] = useState('Sprint-23');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<SprintReviewResult | null>(null);

  async function run() {
    if (!sprintId.trim()) return;
    setBusy(true);
    setError(null);
    setResult(null);
    try {
      setResult(await sprintReview(sprintId.trim()));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <h1 className="page-title">Sprint Review Dashboard</h1>
      <p className="page-sub">EPIC-3 · Sprint summary + health score + executive summary</p>

      <div className="card">
        <h3>Sprint Seç</h3>
        <div className="form-row">
          <label>Sprint id / name (Jira)</label>
          <input
            placeholder="Sprint-23 veya 12345"
            value={sprintId}
            onChange={(e) => setSprintId(e.target.value)}
          />
        </div>
        <div className="form-actions">
          <button onClick={run} disabled={busy}>
            {busy ? <span className="spinner" /> : null}
            Review oluştur
          </button>
        </div>
        {error && <div className="error">{error}</div>}
      </div>

      {result && (
        <>
          <div className="grid-4">
            <div className="stat">
              <div className="label">Planned SP</div>
              <div className="value">{result.summary.plannedSp}</div>
            </div>
            <div className="stat">
              <div className="label">Completed</div>
              <div className="value success">{result.summary.completedSp}</div>
            </div>
            <div className="stat">
              <div className="label">Carry Over</div>
              <div className="value warning">{result.summary.carryOverSp}</div>
            </div>
            <div className="stat">
              <div className="label">Blocked</div>
              <div className="value danger">{result.summary.blockedCount}</div>
            </div>
          </div>

          <div className="grid-2" style={{ marginTop: 16 }}>
            <div className="card">
              <h3>Sprint Health Score</h3>
              <div className="gauge">
                <div
                  className="ring"
                  style={{ ['--score' as any]: result.health.healthScore }}
                >
                  <div className="ring-inner">{result.health.healthScore}</div>
                </div>
                <div style={{ flex: 1 }}>
                  <HealthRow label="Velocity Achievement (40%)" value={result.health.velocityAchievement} />
                  <HealthRow label="Carry Over (20%)" value={result.health.carryOver} />
                  <HealthRow label="Blocked Tasks (20%)" value={result.health.blockedTasks} />
                  <HealthRow label="Capacity Balance (20%)" value={result.health.capacityBalance} />
                </div>
              </div>
            </div>

            <div className="card">
              <h3>Executive Summary</h3>
              <div style={{ fontSize: 16, fontWeight: 700, color: 'var(--accent)' }}>
                {result.executive.summaryTitle}
              </div>
              <p style={{ marginTop: 8 }}>{result.executive.whatWeAchieved}</p>

              <div className="divider" />
              <div className="label" style={{ color: 'var(--text-dim)', fontSize: 11 }}>Risks</div>
              <ul>
                {result.executive.risks.map((r, i) => <li key={i}>{r}</li>)}
              </ul>

              <div className="label" style={{ color: 'var(--text-dim)', fontSize: 11 }}>Recommendations</div>
              <ul>
                {result.executive.recommendations.map((r, i) => <li key={i}>{r}</li>)}
              </ul>
            </div>
          </div>
        </>
      )}

      {!result && !busy && (
        <div className="card">
          <div className="muted">
            Sprint review oluşturmak için yukarıdan bir sprint id/ad ver. Bu tenant'ta klasik Jira Software sprint'leri yok;
            stub fallback ile demo verisi görüntülenebilir.
          </div>
        </div>
      )}
    </>
  );
}

function HealthRow({ label, value }: { label: string; value: number }) {
  return (
    <div style={{ marginBottom: 6 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12, color: 'var(--text-dim)' }}>
        <span>{label}</span>
        <span style={{ color: 'var(--text)' }}>{value}</span>
      </div>
      <div style={{ height: 6, background: 'var(--panel-2)', borderRadius: 3, overflow: 'hidden' }}>
        <div
          style={{
            width: `${value}%`,
            height: '100%',
            background:
              value >= 75 ? 'var(--success)' :
              value >= 50 ? 'var(--warning)' :
              'var(--danger)',
          }}
        />
      </div>
    </div>
  );
}
