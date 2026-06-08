# AI Agile Manager — Development Plan (v1.0)

[`docs/predictive-planning-analiz.md`](predictive-planning-analiz.md) v1.0
analizine birebir uyumlu, hackathon süresince 3 epic + 3 ekranı demo
edebilecek MVP geliştirme planı.

---

## 1. Genel Bakış

| # | Epic | Modül (UI) | Servis (Backend) |
|---|---|---|---|
| EPIC-1 | Predictive Planning | Planning Workspace | `PredictivePlanningService` |
| EPIC-2 | Task Decomposition & Smart Assignment | Task Decomposition + Assignment Center | `TaskDecompositionService`, `AssignmentService` |
| EPIC-3 | AI Sprint Review & Dashboard | Sprint Dashboard | `SprintReviewService` |

**Stack:** React (UI) + Spring Boot (API) + Jira REST + LLM (OpenAI).
**Kısıt:** Jira **read-only** — yazma operasyonu yok.

**Core Design Principle (analiz §5):**

> **LLM = Decision Engine. Backend = Control Layer.**
> LLM hiçbir zaman doğrudan kullanıcıya cevap dönmez. Backend; veriyi toplar,
> prompt oluşturur, JSON doğrular, sonucu normalize eder.

---Backlog'u jiradan okurken  jira_util projesinin altındaki  GET /api/issues/search operasyonu kullan.
Parametre olarakda "İlgili Squad " = 'CHICAGOBILLS' AND status != Closed kullan.
Jira tasklarını task decomposition yaparken jira_util projesinin altındaki GET /api/issues/{key} kullanabilirsin.


## 2. Mevcut Durum (Baseline)

| Bileşen | Durum | Not |
|---|---|---|
| Spring Boot Jira delegasyon servisi | ✅ Hazır | OAuth ROPC bearer, port `:8080` |
| `/api/issues/*` (read + transition + comment) | ✅ Hazır | Bu epic'lerde sadece read kullanılır |
| `jira_util/demo.ps1` | ✅ Hazır | Manual smoke test menüsü |
| React frontend | ❌ Yok | Sıfırdan kurulacak |
| AI layer (Prompt/Validator/Parser/Fallback) | ❌ Yok | Yeni modüller |
| Sprint/velocity/health endpoint'leri | ❌ Yok | Yeni controller'lar |
| Skill matrix data | ❌ Yok | YAML config eklenecek |

---

## 3. Hedef Mimari (analiz §3-4)

```
┌──────────────────────────────────────┐
│ React Frontend                       │
│  • Planning Workspace                │
│  • Task Decomposition & Assignment   │
│  • Sprint Dashboard                  │
└─────────────────┬────────────────────┘
                  │ HTTPS + Bearer
┌─────────────────▼────────────────────┐
│ Spring Boot Backend                  │
│  Controllers:                        │
│   - PlanningController               │
│   - TaskController                   │
│   - ReviewController                 │
│  Services:                           │
│   - PredictivePlanningService        │
│   - TaskDecompositionService         │
│   - AssignmentService                │
│   - SprintReviewService              │
│   - JiraService (var, genişletilir)  │
│   - VelocityService                  │
│   - LlmService                       │
└──────┬──────────────────────┬────────┘
       │                      │
       ▼                      ▼
┌─────────────────┐   ┌────────────────────────┐
│ Jira Integration│   │ AI Layer               │
│ Layer (mevcut)  │   │  - Prompt Builder      │
└────────┬────────┘   │  - Response Validator  │
         │            │  - JSON Parser         │
         ▼            │  - Fallback Manager    │
   ┌──────────┐       └─────────┬──────────────┘
   │ Jira REST│                 ▼
   │  + Agile │       ┌───────────────────┐
   └──────────┘       │  OpenAI   │
                      └───────────────────┘
```

---

## 4. Çalışma Paketleri

### WP-A — Backend: Jira Read Genişletme  *(EPIC-1 ve EPIC-3 ortak)*
- `JiraService` içine sprint endpoint sarmalı (`/rest/agile/1.0/board/{id}/sprint`).
- Closed sprint issue'larını çekme.
- Story point custom field tespiti ve config.

### WP-B — Backend: AI Layer  *(analiz §4 AI Layer + §31)*
- `LlmService` interface, `OpenAiClient` (default),  `StubClient` (offline) implleri.
- `PromptBuilder` — analiz §30 standardı (Role/Context/Input/Rules/Output Schema).
- `ResponseValidator` — schema + range validation.
- `JsonParser` — robust extraction, retry.
- `FallbackManager` — deterministik default'lar.

### WP-C — Backend: EPIC-1 Servisleri
- `PredictivePlanningService` — sizing flow (§11).
- `BlockerAnalysisService` (alt servis veya method) — §13.
- `VelocityService` — son N sprint average (§10).

### WP-D — Backend: EPIC-2 Servisleri
- `SkillMatrixProvider` — YAML yükler (§17).
- `TaskDecompositionService` — story → tech task'lar (§18).
- `AssignmentService` — scoring formülü (§21) + LLM önerisi.

### WP-E — Backend: EPIC-3 Servisleri
- `SprintReviewService` — planned vs actual istatistik.
- `HealthScoreCalculator` — 4-bileşen ağırlıklı formül (§27).
- `ExecutiveSummaryService` — LLM ile yönetici özeti (§29).

### WP-F — Frontend: React App
- Vite + React 18 + TypeScript.
- 3 sayfa: Planning Workspace, Task Decomposition & Assignment, Sprint Dashboard.
- Login + Bearer interceptor.

### WP-G — Integration & Demo
- StubClient + sample data (LLM erişimi yokken demo akıcı).
- Demo dry-run, sunum scripti (§34).

---

## 5. P0 / P1 / P2 Önceliklendirme

| Paket | P0 (MVP demo) | P1 (zaman varsa) | P2 (hackathon sonrası) |
|---|---|---|---|
| WP-A | ✓ closed sprint listesi, SP field | sprint state filtresi | board auto-discovery |
| WP-B | ✓ Openai veya Stub + parser + 1 retry | 2 provider birden, observability | streaming, telemetry |
| WP-C | ✓ sizing + blocker | similar-issues otomatik | embedding-based retrieval |
| WP-D | ✓ decompose + owner + alternative | load chart UI | tarihsel assignment trend |
| WP-E | ✓ summary widgets + health score + executive özet | velocity trend chart | carry over heatmap |
| WP-F | ✓ login + 3 ekran iskelet | Tailwind, loading states | dark mode, i18n |
| WP-G | ✓ stub fallback + dry-run | screen-shot deck | otomatik e2e test |

**P0 toplam ≈ 32 SP** — 3-4 kişiyle 8 saat içinde sığar.

---

## 6. Zaman Çizelgesi (≈8 saatlik hackathon)

| Faz | Süre | Paralel iş | Çıktı |
|---|---|---|---|
| 0. Kurulum | 30 dk | Tümü: SP field tespiti + OpenAi API key + repo branch | `application.yml` güncel |
| 1. Backend EPIC-1 | 90 dk | Dev-1 (WP-A, WP-C) | `/api/velocity`, `/api/ai/predictive-sizing` 200 OK |
| 2. Backend EPIC-2 | 60 dk | Dev-1 (WP-D + skill YAML) | `/api/ai/decompose-task`, `/api/ai/suggest-assignment` |
| 3. Backend EPIC-3 | 60 dk | Dev-1 (WP-E) | `/api/ai/sprint-review` + `/api/sprints/{id}/health` |
| 4. UI iskelet | 60 dk | Dev-2 (WP-F) | Vite + login + 3 route |
| 5. Screen-1 | 60 dk | Dev-2 | Planning Workspace canlı |
| 6. Screen-2 | 45 dk | Dev-2 | Task Decomposition & Assignment canlı |
| 7. Screen-3 | 45 dk | Dev-2 | Sprint Dashboard canlı |
| 8. Demo cilası | 30 dk | Dev-3 (WP-G stub + dry-run) | Demo akıcı |
| 9. Sunum | 15 dk | Tümü | — |

Tek kişiyle: P0'lara odaklan, P1/P2 ertelenir.

---

## 7. Endpoint Tasarımı (analiz §32 ile birebir)

### AI uçları
| Method | Path | İstek | Yanıt (özet) |
|---|---|---|---|
| POST | `/api/ai/predictive-sizing` | `{issueKey}` | `{predictedStoryPoint, confidenceScore, riskLevel, reasoning}` |
| POST | `/api/ai/blocker-analysis` | `{issueKey}` | `{rootCause, riskLevel, recommendations[]}` |
| POST | `/api/ai/decompose-task` | `{storyKey}` | `{storyKey, tasks:[{type,title,description,estimateHours,dependencies[]}]}` |
| POST | `/api/ai/suggest-assignment` | `{tasks:[...]}` | `[{task, owner, alternative, reason}]` |
| POST | `/api/ai/sprint-review` | `{sprintId}` | `{summaryTitle, whatWeAchieved, risks[], recommendations[]}` |

### Destek uçları (read-only Jira ve hesaplama)
| Method | Path | Açıklama |
|---|---|---|
| GET | `/api/sprints?boardId=&state=closed` | Sprint listesi |
| GET | `/api/sprints/{id}/issues` | Sprint issue'ları |
| GET | `/api/sprints/{id}/health` | Health score breakdown |
| GET | `/api/velocity?boardId=&last=4` | Velocity raporu |
| GET | `/api/team/skills` | Skill matrix |

Hepsi `Authorization: Bearer <token>` zorunlu.

---

## 8. Veri Modeli (Java records — analiz §12-29 ile birebir)

```java
// EPIC-1
record Sprint(Long id, String name, String state, Instant startDate, Instant endDate) {}
record SprintIssue(String key, String summary, Double storyPoint,
                   String status, String statusCategory) {}
record VelocityReport(List<SprintVelocity> sprints, double average) {}
record SprintVelocity(String name, double done) {}

record SizingEstimate(int predictedStoryPoint, int confidenceScore,
                      String riskLevel, String reasoning) {}                 // §12

record BlockerAnalysis(String rootCause, String riskLevel,
                       List<String> recommendations) {}                       // §13

// EPIC-2
record Developer(String name, List<String> skills,
                 int capacity, int currentLoad) {}                            // §17
record DecomposedTask(String type, String title, String description,
                      double estimateHours, List<String> dependencies) {}
record Assignment(String task, String owner,
                  String alternative, String reason) {}                       // §22

// EPIC-3
record SprintSummary(int plannedSp, int completedSp, int carryOverSp,
                     int blockedCount, double completionRate) {}
record SprintHealth(int velocityAchievement, int carryOver,
                    int blockedTasks, int capacityBalance, int healthScore) {}// §27
record ExecutiveSummary(String summaryTitle, String whatWeAchieved,
                        List<String> risks, List<String> recommendations) {}  // §29
```

---

## 9. AI Prompt Tasarımı (analiz §30 — LLM Communication Standard)

Her prompt **5 standart bölüm** kullanır:

```
ROLE     : You are a Senior Agile Coach / Scrum Master / Tech Lead / Engineering Manager.
CONTEXT  : We are analyzing Jira sprint data for an AI-assisted planning tool.
INPUT    : <JSON data block>
RULES    : - Use Fibonacci (1,2,3,5,8,13) where size applies.
           - Do NOT invent missing data; leave fields empty or null.
           - Return JSON only, no prose.
OUTPUT SCHEMA: <exact field list>
```

### 9.1 Predictive Sizing  *(analiz §12)*

```
ROLE    : You are an experienced Scrum Master.
CONTEXT : Estimating story points for a Jira issue using historical data.
INPUT   : {
  "issue": {"key":"...","summary":"...","description":"...","priority":"..."},
  "historicalSimilarIssues": [{"key","summary","storyPoint"},...],
  "teamVelocityAvg": 28.5
}
RULES   : Use Fibonacci 1,2,3,5,8,13. Confidence 0-100. Risk Low|Medium|High.
OUTPUT SCHEMA: { predictedStoryPoint, confidenceScore, riskLevel, reasoning }
```

### 9.2 Blocker Analysis  *(analiz §13)*

```
ROLE    : You are an Agile Coach analyzing blocked work.
INPUT   : { "issue": {"key","status","description","recentComments":[...]}}
RULES   : Risk = Low|Medium|High. recommendations is a 3-item array of next steps.
OUTPUT SCHEMA: { rootCause, riskLevel, recommendations[] }
```

### 9.3 Task Decomposition  *(analiz §18-19)*

```
ROLE    : You are a senior tech lead.
CONTEXT : Decompose a Jira story into technical subtasks.
INPUT   : { "story": {"key","summary","description"}}
RULES   : Allowed types: Frontend|Backend|Database|Integration|Testing|DevOps|Documentation.
          estimateHours between 0.5 and 16. dependencies reference task titles.
OUTPUT SCHEMA: { storyKey, tasks: [ {type,title,description,estimateHours,dependencies[]} ] }
```

### 9.4 Assignment Suggestion  *(analiz §20-22)*

```
ROLE    : You are a Team Lead allocating work to developers.
CONTEXT : Deterministic score = skillMatch*0.5 + availableCapacity*0.3 + availability*0.2.
INPUT   : {
  "tasks": [{title,type,estimateHours},...],
  "team":  [{name,skills,capacity,currentLoad}],
  "scores": [{task,topCandidates:[{name,score}]}]   ← backend hesaplar
}
RULES   : Use provided scores; pick top as owner, second as alternative.
OUTPUT SCHEMA: [ { task, owner, alternative, reason } ]
```

### 9.5 Sprint Review  *(analiz §29)*

```
ROLE    : You are an Engineering Manager.
CONTEXT : Summarize a completed sprint for executives.
INPUT   : { "sprint":{...,"plannedSp":30,"completedSp":25,"carryOverSp":5,"blockedCount":2,"healthScore":83}}
RULES   : summaryTitle ≤ 10 words. risks and recommendations are 2-3 item arrays each.
OUTPUT SCHEMA: { summaryTitle, whatWeAchieved, risks[], recommendations[] }
```

---

## 10. LLM Response Validation Pipeline (analiz §31)

```
LLM raw text
   │
   ▼
JSON Parse  ── fail ──▶ retry (1 kez) ── fail ──▶ Fallback
   │
   ▼
Schema Validation  (required fields)
   │
   ▼
Range Validation   (e.g. confidenceScore 0-100, riskLevel ∈ {Low,Medium,High})
   │
   ▼
Normalize          (default null → "")
   │
   ▼
Response döner
```

**Fallback örnekleri:**
- Sizing fallback: `predictedStoryPoint = velocityAvg / planlanan task sayısı`, `confidenceScore = 30`, `riskLevel = "High"`, `reasoning = "LLM unavailable, statistical fallback."`
- Blocker fallback: `rootCause = "Unknown - LLM unavailable"`, `recommendations = ["Manual investigation required"]`.
- Decompose fallback: 1 generic task `Backend / TODO`.
- Assignment fallback: ham deterministic skor en yüksek olan owner (LLM reason'ı atlanır).

---

## 11. Skill Matrix (analiz §17)

`src/main/resources/team.yml`:
```yaml
team:
  - name: Ahmet
    skills: [Java, Spring, Oracle]
    capacity: 20         # haftalık saat
    currentLoad: 12
  - name: Ayşe
    skills: [React, TypeScript, CSS]
    capacity: 20
    currentLoad: 6
  - name: Mehmet
    skills: [PostgreSQL, SQL, Java]
    capacity: 20
    currentLoad: 16
```

`SkillMatrixProvider` startup'ta yükler, REST ile düzenlenebilir hale gelir (P1).

**Atama skor formülü (analiz §21):**
```
score = skillMatch * 0.5 + availableCapacity * 0.3 + availability * 0.2

skillMatch         = |task.requiredSkills ∩ dev.skills| / max(1, |task.requiredSkills|)
availableCapacity  = max(0, (capacity - currentLoad)) / capacity
availability       = 1.0                                              # P1: tatil takvimi
```

En yüksek skor → owner, ikinci → alternative.
LLM yalnızca "reason" cümlesini üretir (analiz §22 reason field'ı).

---

## 12. Sprint Health Score (analiz §27)

```
healthScore =  velocityAchievement * 0.40
            +  carryOverScore      * 0.20
            +  blockedScore        * 0.20
            +  capacityBalance     * 0.20
```

| Bileşen | Hesap |
|---|---|
| `velocityAchievement` | `min(100, 100 * completedSp / plannedSp)` |
| `carryOverScore`      | `max(0, 100 - 100 * carryOverSp / plannedSp)` |
| `blockedScore`        | `max(0, 100 - 10 * blockedCount)` |
| `capacityBalance`     | `100 - stdev(developerLoadPercents) * 2` |

Örnek (analiz §27): 85, 70, 80, 90 → `0.4*85 + 0.2*70 + 0.2*90 + 0.2*80 = 83`.

---

## 13. Konfigürasyon Eklemeleri (`application.yml`)

```yaml
jira:
  base-url: https://jira.turkcell.com.tr
  story-point-field: customfield_10026       # T-1 ile netleştirilecek
  default-board-id: 123                       # team agile board id

llm:
  provider: ${LLM_PROVIDER:openai}              # openai  | stub
  api-key: ${OPENAI_API_KEY:}                   # env var ile ver, repoda saklama
  model: gpt-4o-mini                            # alternatif: gpt-4o, gpt-4-turbo
  base-url: ${LLM_BASE_URL:https://api.openai.com/v1}
  response-timeout-seconds: 30
  response-format: json_object                  # OpenAI JSON mode (response_format)
  temperature: 0.2                              # düşük → daha deterministik JSON
  retry-on-parse-failure: true
  similar-issues-limit: 5
  organization: ${OPENAI_ORG_ID:}               # opsiyonel

team:
  skill-matrix-resource: classpath:team.yml
```

Secrets env var ile: `LLM_API_KEY`. Repo'ya commit edilmeyecek.

---

## 14. Detaylı Task Listesi (P0)

| ID | Görev | SP | Bağımlı |
|---|---|---|---|
| T-1 | Story point custom field tespiti, `application.yml` güncelle | 0.5 | — |
| T-2 | `Sprint` record + `AgileClient` (closed sprint list) | 1.5 | T-1 |
| T-3 | `VelocityService` + `GET /api/velocity` | 1.5 | T-2 |
| T-4 | `LlmService` interface + `OpenAiClient` + `StubClient` | 1.5 | — |
| T-5 | `PromptBuilder` + `ResponseValidator` + `JsonParser` + `FallbackManager` | 2 | T-4 |
| T-6 | `PredictivePlanningService` + `POST /api/ai/predictive-sizing` | 2.5 | T-3, T-5 |
| T-7 | `BlockerAnalysisService` + `POST /api/ai/blocker-analysis` | 1.5 | T-5 |
| T-8 | `SkillMatrixProvider` + `team.yml` + `GET /api/team/skills` | 1 | — |
| T-9 | `TaskDecompositionService` + `POST /api/ai/decompose-task` | 2 | T-5 |
| T-10 | `AssignmentService` (skor + LLM hybrid) + `POST /api/ai/suggest-assignment` | 2.5 | T-8, T-9 |
| T-11 | `SprintReviewService` summary stats | 2 | T-2 |
| T-12 | `HealthScoreCalculator` + `GET /api/sprints/{id}/health` | 1.5 | T-11 |
| T-13 | `ExecutiveSummaryService` + `POST /api/ai/sprint-review` | 1.5 | T-5, T-12 |
| T-14 | React app iskeleti (Vite + TS + Router) | 1 | — |
| T-15 | Login ekranı + Bearer interceptor + 401 logout | 1.5 | T-14 |
| T-16 | Screen-1 Planning Workspace (backlog + velocity widget + sizing + blocker) | 3 | T-6, T-7, T-15 |
| T-17 | Screen-2 Task Decomposition + Assignment Center | 2.5 | T-9, T-10, T-15 |
| T-18 | Screen-3 Sprint Dashboard (5 widget + executive summary) | 3 | T-11, T-12, T-13, T-15 |
| T-19 | Stub mode + sample data + demo dry-run | 1 | hepsi |

**Toplam: ≈ 32 SP**

### P1 (zaman varsa)

| ID | Görev | SP |
|---|---|---|
| T-20 | Velocity trend chart (Recharts) | 1 |
| T-21 | Capacity utilization bar chart | 1 |
| T-22 | Carry over trend (son 2 sprint) | 1 |
| T-23 | Tailwind + ux polish | 2 |
| T-24 | Similar-issues otomatik retrieval (TF-IDF) | 3 |
| T-25 | Loading states + error boundaries | 1 |

---

## 15. Riskler ve Hafifletme

| Risk | Olasılık | Etki | Hafifletme |
|---|---|---|---|
| Story point custom field key tenant-spesifik | Yüksek | Yüksek | T-1 ilk; config ile dışsallaştırıldı |
| Jira Agile API erişimi yok / lisans farkı | Orta | Yüksek | StubClient + sample sprint verisi (T-19) |
| LLM API key yok / kota bitik | Orta | Yüksek | `LLM_PROVIDER=stub` mode + sabit örnek yanıtlar |
| LLM JSON dışı dönüş | Orta | Orta | §31 pipeline: parse-retry-fallback |
| Skill matrix gerçekçi olmazsa atama saçma | Orta | Düşük | YAML manuel doldurulur (demo ekibi) |
| 3 ekran 4 saatte bitmez | Yüksek | Yüksek | P0/P1 ayrımı + 1 ekran %100 olmadan diğerine geçme |
| CORS UI ↔ API | Düşük | Düşük | Mevcut SecurityConfig permissive |
| Demo ortamında Wi-Fi → Jira erişimsiz | Düşük | Yüksek | Stub mode + cache'lenmiş örnek yanıtlar |

---

## 16. Definition of Done (analiz §35'e bağlı)

EPIC-1:
- [ ] Jira backlog backend üzerinden okunuyor.
- [ ] Velocity son 4 sprint için hesaplanıyor.
- [ ] `POST /api/ai/predictive-sizing` geçerli JSON döner: `predictedStoryPoint`, `confidenceScore` 0-100, `riskLevel` ∈ {Low,Medium,High}, `reasoning` non-empty.
- [ ] Blocker analizi 3 öneri üretir.

EPIC-2:
- [ ] `POST /api/ai/decompose-task` 3-7 tech task döner.
- [ ] Her task için owner + alternative + reason var.
- [ ] Skor formülü §21'e uygun.

EPIC-3:
- [ ] Sprint summary planned vs actual gösteriyor.
- [ ] Health score formülü %100 doğru (§27 örneğiyle 83 dönmeli).
- [ ] Executive summary 4 alan dolu döner (summaryTitle, whatWeAchieved, risks, recommendations).

Genel (analiz §35 başarı metrikleri):
- [ ] Prediction Accuracy: sample 10 issue üzerinden manuel kontrol ≥ %70 hit.
- [ ] Task Generation Time < 5 sn (timer log).
- [ ] Assignment Accuracy: 10 task üzerinden ≥ %80 doğru atama.
- [ ] Dashboard Response < 3 sn.
- [ ] Sprint Health Calculation Accuracy = %100 (deterministik).
- [ ] 3 ekran login sonrası gezilebiliyor, demo akıcı (§17 senaryo).

---

## 17. Demo Senaryosu (analiz §34 — jüri sunumu, ≈5 dk)

**Hazırlık:**
- Terminal 1: `cd D:\vibecoding-hackaton ; mvn spring-boot:run` → `Started JiraApiApplication`.
- Terminal 2: `cd frontend ; npm run dev` → `localhost:3000`.

**Akış:**

1. **Login** — `TCUTOMBUL` / parola → bearer (arka planda).
2. **Screen-1 Planning Workspace**
   - Proje key gir → backlog yüklenir (15+ task).
   - Üstte: "Average Velocity: 28.5 SP (last 4 sprints)".
   - Bir task seç → **"AI Sizing"** → kart: `SP=8, confidence=85, risk=Medium`, kısa reasoning.
   - Aynı task → **"Blocker Analysis"** → `rootCause` + 3 öneri.
3. **Screen-2 Task Decomposition & Assignment**
   - Aynı story key → **"Decompose"** → 5-7 tech task (Backend, Frontend, Testing, …).
   - Her task altında: `Owner: Ahmet / Alternative: Mehmet / Reason: Java+Spring expertise, low load`.
4. **Screen-3 Sprint Dashboard**
   - Closed sprint seç → widget'lar dolar:
     - Sprint Summary: Planned 30 / Done 25 / Carry 5 / Blocked 2
     - Planned vs Actual / Velocity Trend (P1) / Carry Over Trend (P1)
     - Health Score: **83/100** (analiz §27 örneği)
     - Executive Summary: `summaryTitle`, `whatWeAchieved`, `risks`, `recommendations`.

**Kapanış cümlesi:**
> *"AI Agile Manager; Jira read-only delegasyon servisimiz üzerinde, sizing
> geçmiş Done task'lardan, atama skill+capacity hesabından, executive summary
> LLM'den geliyor. LLM karar üretir, backend kontrol eder — yazma yok."*

---

## 18. Hackathon Sonrası Roadmap

- Jira yazma uçları (önerilen SP'yi tek tıkla Jira'ya yaz).
- Vector-based similar issue retrieval (TF-IDF yerine embeddings).
- Multi-tenant skill matrix (DB'ye taşıma).
- Sprint goal vs actual karşılaştırma.
- Burndown chart.
- Slack/Teams entegrasyonu (executive summary'i kanala post et).
- Real OAuth Authorization Code Flow (ROPC yerine).
- Token persistence (Redis).
- Cycle time, lead time analizleri (analiz §9'da geçti, MVP dışı).
