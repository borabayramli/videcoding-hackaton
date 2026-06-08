import { useEffect, useState } from 'react';
import {
  decomposeTask,
  errorMessage,
  getTeamSkills,
  suggestAssignment,
} from '../api';
import { Assignment, DecomposedTask, Developer } from '../types';

export default function DecompositionPage() {
  const [storyKey, setStoryKey] = useState('');
  const [decomposing, setDecomposing] = useState(false);
  const [decomposeError, setDecomposeError] = useState<string | null>(null);
  const [tasks, setTasks] = useState<DecomposedTask[]>([]);

  const [assigning, setAssigning] = useState(false);
  const [assignError, setAssignError] = useState<string | null>(null);
  const [assignments, setAssignments] = useState<Assignment[]>([]);

  const [team, setTeam] = useState<Developer[]>([]);

  useEffect(() => {
    getTeamSkills().then(setTeam).catch(() => setTeam([]));
  }, []);

  async function runDecompose() {
    if (!storyKey.trim()) return;
    setDecomposing(true);
    setDecomposeError(null);
    setTasks([]);
    setAssignments([]);
    try {
      const r = await decomposeTask(storyKey.trim());
      setTasks(r.tasks);
    } catch (err) {
      setDecomposeError(errorMessage(err));
    } finally {
      setDecomposing(false);
    }
  }

  async function runAssign() {
    if (tasks.length === 0) return;
    setAssigning(true);
    setAssignError(null);
    setAssignments([]);
    try {
      const r = await suggestAssignment(tasks);
      setAssignments(r.assignments);
    } catch (err) {
      setAssignError(errorMessage(err));
    } finally {
      setAssigning(false);
    }
  }

  function loadPct(d: Developer): number {
    return d.capacity > 0 ? Math.round((100 * d.currentLoad) / d.capacity) : 0;
  }

  return (
    <>
      <h1 className="page-title">Task Decomposition & Smart Assignment</h1>
      <p className="page-sub">EPIC-2 · Story → tech tasks → skill-based owner suggestion</p>

      <div className="card">
        <h3>Story Decomposition</h3>
        <div className="form-row">
          <label>Story key</label>
          <input
            placeholder="UF113031-70"
            value={storyKey}
            onChange={(e) => setStoryKey(e.target.value)}
          />
        </div>
        <div className="form-actions">
          <button onClick={runDecompose} disabled={decomposing}>
            {decomposing ? <span className="spinner" /> : null}
            Decompose
          </button>
        </div>
        {decomposeError && <div className="error">{decomposeError}</div>}
      </div>

      {tasks.length > 0 && (
        <div className="card">
          <h3>Tech Subtasks ({tasks.length})</h3>
          <table>
            <thead>
              <tr>
                <th>Type</th>
                <th>Title</th>
                <th>Description</th>
                <th>Est (h)</th>
                <th>Deps</th>
              </tr>
            </thead>
            <tbody>
              {tasks.map((t, i) => (
                <tr key={i}>
                  <td><span className="pill">{t.type}</span></td>
                  <td>{t.title}</td>
                  <td className="muted">{t.description}</td>
                  <td>{t.estimateHours}</td>
                  <td className="muted" style={{ fontSize: 11 }}>
                    {t.dependencies.length > 0 ? t.dependencies.join(', ') : '—'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className="form-actions" style={{ marginTop: 12 }}>
            <button onClick={runAssign} disabled={assigning}>
              {assigning ? <span className="spinner" /> : null}
              Suggest Assignment
            </button>
          </div>
          {assignError && <div className="error">{assignError}</div>}
        </div>
      )}

      {assignments.length > 0 && (
        <div className="card">
          <h3>Suggested Assignments</h3>
          <table>
            <thead>
              <tr>
                <th>Task</th>
                <th>Owner</th>
                <th>Alternative</th>
                <th>Reason</th>
              </tr>
            </thead>
            <tbody>
              {assignments.map((a, i) => (
                <tr key={i}>
                  <td>{a.task}</td>
                  <td><b>{a.owner}</b></td>
                  <td className="muted">{a.alternative ?? '—'}</td>
                  <td className="muted">{a.reason}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="card">
        <h3>Team Skill Matrix</h3>
        {team.length === 0 && <div className="muted">Skill matrix yüklenemedi.</div>}
        {team.length > 0 && (
          <table>
            <thead>
              <tr>
                <th>Developer</th>
                <th>Skills</th>
                <th>Load</th>
                <th>Capacity</th>
                <th>Availability</th>
              </tr>
            </thead>
            <tbody>
              {team.map((d) => (
                <tr key={d.name}>
                  <td><b>{d.name}</b></td>
                  <td style={{ fontSize: 12 }}>{d.skills.join(', ')}</td>
                  <td>
                    {d.currentLoad}/{d.capacity} h
                    &nbsp;
                    <span className={`pill ${loadPct(d) > 75 ? 'high' : loadPct(d) > 50 ? 'medium' : 'low'}`}>
                      {loadPct(d)}%
                    </span>
                  </td>
                  <td>{d.capacity} h</td>
                  <td>{Math.round(d.availability * 100)}%</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </>
  );
}
