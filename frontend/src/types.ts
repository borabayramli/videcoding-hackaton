// Backend yanıt tipleri — Spring Boot record sınıflarıyla 1:1.

export interface SizingEstimate {
  predictedStoryPoint: number;
  confidenceScore: number;
  riskLevel: 'Low' | 'Medium' | 'High';
  reasoning: string;
}

export interface BlockerAnalysis {
  rootCause: string;
  riskLevel: 'Low' | 'Medium' | 'High';
  recommendations: string[];
}

export interface DecomposedTask {
  type: string;
  title: string;
  description: string;
  estimateHours: number;
  dependencies: string[];
}

export interface DecompositionResult {
  storyKey: string;
  tasks: DecomposedTask[];
}

export interface Assignment {
  task: string;
  owner: string;
  alternative: string | null;
  reason: string;
}

export interface Developer {
  name: string;
  skills: string[];
  capacity: number;
  currentLoad: number;
  availability: number;
}

export interface SprintSummary {
  plannedSp: number;
  completedSp: number;
  carryOverSp: number;
  blockedCount: number;
  completionRate: number;
}

export interface SprintHealth {
  velocityAchievement: number;
  carryOver: number;
  blockedTasks: number;
  capacityBalance: number;
  healthScore: number;
}

export interface ExecutiveSummary {
  summaryTitle: string;
  whatWeAchieved: string;
  risks: string[];
  recommendations: string[];
}

export interface SprintReviewResult {
  sprintId: string;
  summary: SprintSummary;
  health: SprintHealth;
  executive: ExecutiveSummary;
}

export interface VelocityReport {
  sprints: { name: string; done: number }[];
  average: number;
}

// Raw Jira issue (passthrough). Fields are tenant-specific, only the
// commonly-used keys are typed.
export interface JiraIssue {
  key: string;
  fields: {
    summary?: string;
    description?: string;
    status?: { name?: string; statusCategory?: { key?: string } };
    issuetype?: { name?: string };
    priority?: { name?: string };
    assignee?: { displayName?: string };
    [key: string]: unknown;
  };
}

export interface JiraSearchResponse {
  total: number;
  issues: JiraIssue[];
}

export interface OAuthTokenResponse {
  access_token: string;
  token_type: string;
  expires_in: number;
  username: string;
}
