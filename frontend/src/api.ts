// Axios client with bearer interceptor + helper methods.

import axios, { AxiosError } from 'axios';
import {
  Assignment,
  BlockerAnalysis,
  DecomposedTask,
  DecompositionResult,
  Developer,
  JiraIssue,
  JiraSearchResponse,
  OAuthTokenResponse,
  SizingEstimate,
  SprintHealth,
  SprintReviewResult,
  SprintSummary,
  VelocityReport,
} from './types';
import { clearSession, getSession, setSession } from './auth';

const api = axios.create({
  baseURL: '',                          // proxied by Vite to localhost:8080
  timeout: 60_000,
});

api.interceptors.request.use((config) => {
  const s = getSession();
  if (s && config.headers) {
    config.headers.Authorization = `Bearer ${s.token}`;
  }
  return config;
});

api.interceptors.response.use(
  (res) => res,
  (err: AxiosError) => {
    if (err.response?.status === 401) {
      // Session expired or revoked
      clearSession();
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login';
      }
    }
    return Promise.reject(err);
  },
);

// ----- Auth -----

export async function login(username: string, password: string): Promise<void> {
  const body = new URLSearchParams();
  body.set('grant_type', 'password');
  body.set('username', username);
  body.set('password', password);
  const res = await api.post<OAuthTokenResponse>('/oauth/token', body, {
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
  });
  const d = res.data;
  setSession({
    token: d.access_token,
    username: d.username || username,
    expiresAt: Date.now() + d.expires_in * 1000,
  });
}

export async function logout(): Promise<void> {
  const s = getSession();
  if (s) {
    const body = new URLSearchParams();
    body.set('token', s.token);
    try { await api.post('/oauth/revoke', body, { headers: { 'Content-Type': 'application/x-www-form-urlencoded' } }); }
    catch { /* best effort */ }
  }
  clearSession();
}

// ----- Backlog -----

export function getBacklog(jql?: string, maxResults = 50): Promise<JiraSearchResponse> {
  const params: Record<string, string | number> = { maxResults };
  if (jql) params.jql = jql;
  return api.get<JiraSearchResponse>('/api/agile/backlog', { params }).then((r) => r.data);
}

export function getIssue(key: string): Promise<JiraIssue> {
  return api.get<JiraIssue>(`/api/issues/${encodeURIComponent(key)}`).then((r) => r.data);
}

// ----- AI endpoints -----

export function predictSizing(issueKey: string): Promise<SizingEstimate> {
  return api.post<SizingEstimate>('/api/ai/predictive-sizing', { issueKey }).then((r) => r.data);
}

export function analyzeBlocker(issueKey: string): Promise<BlockerAnalysis> {
  return api.post<BlockerAnalysis>('/api/ai/blocker-analysis', { issueKey }).then((r) => r.data);
}

export function decomposeTask(storyKey: string): Promise<DecompositionResult> {
  return api.post<DecompositionResult>('/api/ai/decompose-task', { storyKey }).then((r) => r.data);
}

export function suggestAssignment(tasks: DecomposedTask[]): Promise<{ assignments: Assignment[] }> {
  return api.post<{ assignments: Assignment[] }>('/api/ai/suggest-assignment', { tasks }).then((r) => r.data);
}

export function sprintReview(sprintId: string): Promise<SprintReviewResult> {
  return api.post<SprintReviewResult>('/api/ai/sprint-review', { sprintId }).then((r) => r.data);
}

// ----- Stats -----

export function getVelocity(): Promise<VelocityReport> {
  return api.get<VelocityReport>('/api/velocity').then((r) => r.data);
}

export function getTeamSkills(): Promise<Developer[]> {
  return api.get<Developer[]>('/api/team/skills').then((r) => r.data);
}

export function getSprintSummary(sprintId: string): Promise<SprintSummary> {
  return api.get<SprintSummary>(`/api/sprints/${encodeURIComponent(sprintId)}/summary`).then((r) => r.data);
}

export function getSprintHealth(sprintId: string): Promise<SprintHealth> {
  return api.get<SprintHealth>(`/api/sprints/${encodeURIComponent(sprintId)}/health`).then((r) => r.data);
}

// ----- Error helper -----

export function errorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    const data = err.response?.data as any;
    if (data?.error_description) return data.error_description;
    if (data?.message) return data.message;
    if (data?.jiraResponse?.errorMessages?.[0]) return data.jiraResponse.errorMessages[0];
    return err.message;
  }
  return String(err);
}
