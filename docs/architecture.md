# AI Agile Manager — Mimari Dokümanı

> IFTS AI Hackathon · "AI-Powered Agile Manager" projesi için mimari özet.
> Bu doküman repo'daki kaynak kodun otomatik taranmasıyla üretildi
> (`pom.xml`, `src/main/java/**`, `frontend/src/**`, `src/main/resources/**`).

---

## 1. Bir Bakışta Sistem

**AI Agile Manager**, Turkcell Jira DC tenant'ı üzerinde **yalnızca okuma yapan**,
Scrum/Kanban yöneticilerine üç temel AI yeteneği sunan bir SPA + REST API
uygulamasıdır:

| Epic | Yetenek | Backend Servisi | Frontend Sayfası |
|---|---|---|---|
| EPIC-1 | Predictive Planning (Sizing + Blocker) | `PredictivePlanningService`, `BlockerAnalysisService` | `Planning.tsx` |
| EPIC-2 | Task Decomposition & Smart Assignment | `TaskDecompositionService`, `AssignmentService` | `Decomposition.tsx` |
| EPIC-3 | AI Sprint Review & Dashboard | `SprintReviewService`, `HealthScoreCalculator` | `Review.tsx` |

**Tasarım prensibi (development-plan §1):**
> **LLM = Decision Engine. Backend = Control Layer.**
> LLM hiçbir zaman doğrudan kullanıcıya cevap dönmez. Backend; veriyi toplar,
> prompt oluşturur, JSON doğrular, sonucu normalize eder, gerekirse fallback üretir.

**Kısıt:** Jira REST API üzerinde hiçbir POST/PUT/PATCH/DELETE çağrısı yok
(create/comment/transition/delete endpoint'leri kodda mevcut fakat AI akışları
tarafından **çağrılmıyor**; bunlar `jira_util` smoke test ve idari aksiyonlar için
bırakılmıştır).

---

## 2. Yüksek Seviyeli Mimari

```
┌─────────────────────────────────────────────────────────────┐
│  Browser  ·  React 18 + Vite SPA  (http://localhost:3000)   │
│  ┌────────────┐  ┌──────────────────┐  ┌────────────────┐   │
│  │ Planning   │  │ Decomposition    │  │ Sprint Review  │   │
│  └────────────┘  └──────────────────┘  └────────────────┘   │
│         │ axios + Bearer (sessionStorage)                   │
└─────────┼───────────────────────────────────────────────────┘
          │
          │ Vite dev proxy /api, /oauth → :8080
          ▼
┌─────────────────────────────────────────────────────────────┐
│  Spring Boot 3.3 / Java 21  (http://localhost:8080)         │
│                                                             │
│  ┌─────────────────────────┐   ┌─────────────────────────┐  │
│  │ Security Layer          │   │ Controllers             │  │
│  │  · SecurityConfig       │   │  · OAuthTokenController │  │
│  │  · BearerTokenFilter    │   │  · IssueController      │  │
│  │  · TokenStore (in-mem)  │   │  · BacklogController    │  │
│  │  · SquadResolver        │   │  · PlanningController   │  │
│  └────────┬────────────────┘   │  · TaskController       │  │
│           │                    │  · ReviewController     │  │
│           │                    │  · VelocityController   │  │
│           │                    └──────────┬──────────────┘  │
│           ▼                               ▼                 │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ Domain Services                                     │    │
│  │  · PredictivePlanningService                        │    │
│  │  · BlockerAnalysisService                           │    │
│  │  · TaskDecompositionService                         │    │
│  │  · AssignmentService                                │    │
│  │  · SprintReviewService                              │    │
│  │  · VelocityService                                  │    │
│  │  · HealthScoreCalculator                            │    │
│  │  · SkillMatrixProvider (team.yml)                   │    │
│  └────────┬───────────────────────┬────────────────────┘    │
│           │                       │                         │
│           ▼                       ▼                         │
│  ┌──────────────────┐   ┌──────────────────────────────┐    │
│  │ Jira Integration │   │ AI Layer                     │    │
│  │  · JiraClient    │   │  · LlmService (interface)    │    │
│  │  · GlobalExc..   │   │     ├ OpenAiClient (gpt-4o)  │    │
│  └────────┬─────────┘   │     └ StubClient (offline)   │    │
└───────────┼─────────────│  · PromptBuilder             │────┘
            │             │  · JsonParser                │
            │             │  · ResponseValidator         │
            │             │  · FallbackManager           │
            │             └────────────┬─────────────────┘
            ▼                          ▼
   ┌────────────────┐         ┌─────────────────┐
   │ Jira REST v2   │         │ OpenAI Chat API │
   │ jira.turkcell  │         │ json_object mode│
   └────────────────┘         └─────────────────┘
```

---

## 3. Teknoloji Yığını

### Backend
| Bileşen | Sürüm | Kaynak |
|---|---|---|
| Java | 21 | [pom.xml](../pom.xml#L21) |
| Spring Boot | 3.3.5 (Web, Security, Validation) | [pom.xml](../pom.xml#L9-L10) |
| `RestClient` | Spring 6 native HTTP client | [JiraClient.java:20-24](../src/main/java/com/turkcell/jiracli/jira/JiraClient.java#L20-L24) |
| Jackson | Spring Boot tarafından sağlanır | DTO ↔ JSON |
| SnakeYAML | Spring Boot tarafından sağlanır | [SkillMatrixProvider.java](../src/main/java/com/turkcell/jiracli/agile/decomposition/SkillMatrixProvider.java#L11) |
| Maven | `spring-boot-maven-plugin` | [pom.xml](../pom.xml#L49-L54) |

### Frontend
| Bileşen | Sürüm | Kaynak |
|---|---|---|
| React | 18.3 | [package.json:13](../frontend/package.json#L13) |
| Vite | 5.4 | [vite.config.ts](../frontend/vite.config.ts) |
| TypeScript | 5.6 | [package.json:21](../frontend/package.json#L21) |
| React Router | 6.26 | [package.json:15](../frontend/package.json#L15) |
| axios | 1.7 | [api.ts](../frontend/src/api.ts#L3) |

### AI
| Sağlayıcı | Model | Mod |
|---|---|---|
| OpenAI | `gpt-4o` (default, env ile değiştirilebilir) | Chat Completions + `response_format=json_object` |
| Stub | offline canned JSON | tests ve OPENAI_API_KEY yokken |

---

## 4. Backend Modül Haritası (Java)

Paket kökü: `com.turkcell.jiracli`

```
com.turkcell.jiracli
├── JiraApiApplication                — main(); @EnableScheduling
├── config
│   └── SecurityConfig                — stateless, CORS açık, BearerTokenFilter
├── auth                              — OAuth 2.0 ROPC bearer token akışı
│   ├── OAuthTokenController          — POST /oauth/token | /revoke
│   ├── BearerTokenFilter             — Authorization: Bearer ... → SecurityContext
│   ├── TokenStore                    — ConcurrentHashMap, TTL 3600s, @Scheduled cleanup
│   ├── JiraCredentials               — record: username + Basic header + expiresAt
│   ├── TokenResponse / OAuthErrorResponse
├── exception
│   └── GlobalExceptionHandler        — Jira & validation hatalarını normalize eder
├── jira                              — Jira REST delegation (read + tracked write)
│   ├── JiraClient                    — RestClient: me/issue/search/transition/...
│   ├── IssueController               — /api/issues/**  (CRUD + transitions + comments)
│   ├── BacklogController             — /api/agile/backlog (configurable JQL)
│   ├── SquadResolver / SquadProperties — kullanıcı gruplarından squad çıkarımı
│   └── dto/                          — CreateIssueRequest, CommentRequest, ...
└── agile                             — Hackathon core: AI agile features
    ├── ai
    │   ├── LlmService                — interface
    │   ├── OpenAiClient              — @ConditionalOnProperty(llm.provider=openai)
    │   ├── StubClient                — @ConditionalOnProperty(llm.provider=stub)
    │   ├── PromptBuilder             — ROLE/CONTEXT/INPUT/RULES/SCHEMA bloklarını üretir
    │   ├── JsonParser                — clean JSON | ```json fence | balanced { } extractor
    │   ├── ResponseValidator         — shape check (sizing / blocker / decomposition / ...)
    │   └── FallbackManager           — LLM down → deterministik default cevaplar
    ├── planning                      — EPIC-1
    │   ├── PredictivePlanningService — issue + similar Done + velocity → sizing prompt
    │   ├── BlockerAnalysisService    — issue + son 5 yorum → blocker prompt
    │   └── PlanningController        — POST /api/ai/predictive-sizing | blocker-analysis
    ├── velocity                      — EPIC-1 destek
    │   ├── VelocityService           — closed-sprints JQL → toplam SP / sprint sayısı
    │   └── VelocityController        — GET /api/velocity
    ├── decomposition                 — EPIC-2
    │   ├── SkillMatrixProvider       — team.yml → List<Developer>
    │   ├── TaskDecompositionService  — story → 3-7 teknik subtask
    │   ├── AssignmentService         — deterministik skor + LLM reason
    │   └── TaskController            — /api/ai/decompose-task | suggest-assignment, /api/team/skills
    ├── review                        — EPIC-3
    │   ├── HealthScoreCalculator     — 4 boyutlu ağırlıklı sprint sağlık skoru
    │   ├── SprintReviewService       — sprint metrikleri + health + executive summary
    │   └── ReviewController          — /api/ai/sprint-review, /api/sprints/{id}/{summary|health}
    └── backlog
        └── BacklogController         — (yukarıda — `agile` altında değil, `jira` üst paketinde)
```

> Not: `BacklogController` fiziksel olarak `com.turkcell.jiracli.agile.backlog` paketinde
> yer alıyor; mantıken EPIC-1 backlog filtreleme akışına hizmet eder.

---

## 5. Kimlik Doğrulama Akışı (OAuth 2.0 ROPC)

```
[UI: Login] -- POST /oauth/token (grant_type=password, u, p) -->
[OAuthTokenController]
    └─ JiraClient.me(Basic u:p)                    # Jira'da gerçek validation
        └─ 401  → invalid_grant
        └─ 200  → TokenStore.issue(u, p)
                     ├─ UUID token üret
                     ├─ JiraCredentials(u, Basic header, expiresAt)
                     └─ ConcurrentHashMap'e koy
[UI] sessionStorage'a {token, username, expiresAt} yaz

Sonraki her istek:
[UI] Authorization: Bearer <uuid> -->
[BearerTokenFilter]
    └─ TokenStore.lookup(token)
        ├─ expired? → store'dan sil, 401
        └─ valid    → request.setAttribute("jiraCredentials", creds)
                       Spring Security: ROLE_USER
[Controller]
    @RequestAttribute(CREDENTIALS_ATTRIBUTE) JiraCredentials creds
    └─ JiraClient.<call>(creds.basicAuthHeader(), ...)   # Jira'ya Basic Auth ile gider
```

**Önemli özellikler:**
- Stateless Spring Security (no session, no CSRF, no form login)
- CORS `*` (hackathon scope) — `SecurityConfig.corsConfigurationSource()`
- Token TTL 3600s; `@Scheduled` her 300s expired token'ları siler
- Re-login için frontend axios interceptor 401 → `/login` redirect
- Token storage **in-memory** — restart ile tüm token'lar uçar (hackathon yeterli)

İlgili dosyalar:
[OAuthTokenController](../src/main/java/com/turkcell/jiracli/auth/OAuthTokenController.java),
[BearerTokenFilter](../src/main/java/com/turkcell/jiracli/auth/BearerTokenFilter.java),
[TokenStore](../src/main/java/com/turkcell/jiracli/auth/TokenStore.java),
[SecurityConfig](../src/main/java/com/turkcell/jiracli/config/SecurityConfig.java).

---

## 6. AI Katmanı (LLM Communication Standard)

`PromptBuilder` tüm prompt'ları **5 sabit blokla** üretir (development-plan §30):

```
ROLE
<kim olduğun bir cümle>

CONTEXT
<hangi işi yapıyoruz bir cümle>

INPUT
<pretty-printed JSON: trimleneneIssue + velocity + similar + ...>

RULES
- ...
- Return JSON only.

OUTPUT SCHEMA
{ "field": "...", ... }
```

### Akış (her AI çağrısı)
```
Service
  ├─ JiraClient'tan bağlam topla (issue, similar, comments, sprint data, team)
  ├─ PromptBuilder.build* (yukarıdaki şablon)
  ├─ LlmService.complete(prompt)            # OpenAI: response_format=json_object
  ├─ JsonParser.parse(raw)                  # 3 katmanlı: direct → ``` fence → balanced { }
  ├─ ResponseValidator.isValid*(node)       # required fields + enum/range
  │     └─ invalid → log + FallbackManager.*Fallback()
  └─ DTO record döndür
```

### Provider seçimi
[application.yml](../src/main/resources/application.yml#L30-L40):
```yaml
llm:
  provider: ${LLM_PROVIDER:openai}        # 'openai' | 'stub'
  api-key:  ${OPENAI_API_KEY:...}
  model:    gpt-4o
  base-url: https://api.openai.com/v1
  temperature: 0.2
```
`@ConditionalOnProperty` ile yalnız bir `LlmService` bean'i context'e girer.

### `PromptBuilder` modelleri
| Yöntem | Çağrıldığı yer | Çıktı şeması |
|---|---|---|
| `buildSizing(issue, similar, velocityAvg)` | `PredictivePlanningService` | `{predictedStoryPoint:int, confidenceScore:0-100, riskLevel:enum, reasoning}` |
| `buildBlocker(issue, recentComments)` | `BlockerAnalysisService` | `{rootCause, riskLevel, recommendations[3]}` |
| `buildDecomposition(story)` | `TaskDecompositionService` | `{storyKey, tasks[{type,title,description,estimateHours,dependencies[]}]}` |
| `buildAssignment(tasks, team, scoredCandidates)` | `AssignmentService` | `{assignments[{task,owner,alternative,reason}]}` |
| `buildSprintReview(sprintName, summary, health)` | `SprintReviewService` | `{summaryTitle, whatWeAchieved, risks[], recommendations[]}` |

`PromptBuilder.trimIssue()` ham Jira payload'ından sadece anlamlı alanları
seçer (key, summary, description 1200 char, status, priority, type, storyPoint,
labels) — token tüketimini düşürür.

---

## 7. Epic Akışları (Veri Akışı)

### EPIC-1 · Predictive Sizing
```
UI: Planning → "AI Sizing" butonu
  POST /api/ai/predictive-sizing  { issueKey }

PredictivePlanningService.estimate()
  ├─ VelocityService.average(creds)
  │     └─ JiraClient.search(closed-sprints-jql, 50)
  │     └─ Σ story-point / sprintCount  (fallback 28.5 if empty)
  ├─ JiraClient.issue(key)
  ├─ findSimilarDoneIssues(): project Done, limit 5
  ├─ PromptBuilder.buildSizing(...)
  ├─ LlmService.complete  →  json_object
  ├─ JsonParser.parse  →  validate
  └─ SizingEstimate {sp, confidence, risk, reasoning}
```

### EPIC-1 · Blocker Analysis
```
POST /api/ai/blocker-analysis  { issueKey }

BlockerAnalysisService.analyze()
  ├─ JiraClient.issue(key)
  ├─ recent 5 comments (her biri max 500 char)
  ├─ PromptBuilder.buildBlocker
  ├─ LlmService.complete → parse → validate
  └─ BlockerAnalysis {rootCause, riskLevel, recommendations[3]}
```

### EPIC-2 · Task Decomposition
```
POST /api/ai/decompose-task  { storyKey }

TaskDecompositionService.decompose()
  ├─ JiraClient.issue(storyKey)
  ├─ PromptBuilder.buildDecomposition (3-7 task, type whitelist)
  ├─ LlmService.complete → parse → validate
  └─ DecompositionResult {storyKey, tasks[]}
```

### EPIC-2 · Smart Assignment
```
POST /api/ai/suggest-assignment  { tasks: [...] }

AssignmentService.assign()
  ├─ SkillMatrixProvider.team()  (team.yml → List<Developer>)
  ├─ Her task için deterministik skor:
  │     score = 0.5*skillMatch + 0.3*availCap + 0.2*availability
  │     skillMatch: TYPE_TO_SKILLS[type] ∩ dev.skills
  │     availCap:  (capacity - currentLoad) / capacity
  ├─ Top-3 candidate listesi prompt'a girer
  ├─ PromptBuilder.buildAssignment
  ├─ LlmService.complete → parse → validate
  │     fail/invalid → deterministik fallback (top-1 = owner, top-2 = alt)
  └─ List<Assignment> {task, owner, alternative, reason}
```

### EPIC-3 · Sprint Review
```
POST /api/ai/sprint-review  { sprintId }

SprintReviewService.review()
  ├─ computeSummary(sprintId):
  │     JiraClient.search('sprint = "<id>"', 50)
  │     ├─ Σ plannedSp (tüm SP)
  │     ├─ Σ completedSp (status.statusCategory=done)
  │     ├─ carryOverSp = plannedSp - completedSp
  │     ├─ blockedCount (status contains "block" or flagged field)
  │     └─ completionRate
  ├─ HealthScoreCalculator.compute(summary, team)
  │     velocityAchievement = min(100, 100 * comp/planned)
  │     carryOver           = max(0, 100 - 100 * carry/planned)
  │     blocked             = max(0, 100 - 10 * blockedCount)
  │     capacityBalance     = 100 - 2 * stdev(loadPct)
  │     health = 0.40*v + 0.20*c + 0.20*b + 0.20*cap
  ├─ executive():
  │     PromptBuilder.buildSprintReview → LLM → parse → validate
  │     fail → FallbackManager.executiveSummaryFallback
  └─ SprintReviewResult {sprintId, summary, health, executive}
```

---

## 8. REST API Yüzeyi

Tümü `Authorization: Bearer <token>` gerektirir (sadece `/oauth/*` ve `/actuator/health` hariç).

| Metod & Path | Controller | Amaç |
|---|---|---|
| `POST /oauth/token` | OAuth | ROPC: Jira u/p → bearer token |
| `POST /oauth/revoke` | OAuth | Token sil |
| `GET  /api/issues/me` | Issue | `assignee = currentUser()` listesi |
| `GET  /api/issues/squad?group=&maxResults=` | Issue | Squad açık iş listesi (gruplar membersOf JQL) |
| `GET  /api/issues/search?jql=&maxResults=` | Issue | Serbest JQL search |
| `GET  /api/issues/{key}` | Issue | Tek issue |
| `POST /api/issues` | Issue | Issue oluştur (AI akışlarında kullanılmaz) |
| `DELETE /api/issues/{key}` | Issue | Issue sil (AI akışlarında kullanılmaz) |
| `GET  /api/issues/{key}/transitions` | Issue | Transition listesi |
| `POST /api/issues/{key}/transitions` | Issue | Transition uygula |
| `POST /api/issues/{key}/comments` | Issue | Yorum ekle |
| `GET  /api/agile/backlog?jql=&maxResults=` | Backlog | Configured/override JQL ile backlog |
| `POST /api/ai/predictive-sizing` | Planning | **EPIC-1** AI sizing |
| `POST /api/ai/blocker-analysis` | Planning | **EPIC-1** blocker root-cause |
| `POST /api/ai/decompose-task` | Task | **EPIC-2** story → subtasks |
| `POST /api/ai/suggest-assignment` | Task | **EPIC-2** owner/alt önerisi |
| `GET  /api/team/skills` | Task | Skill matrix dökümü |
| `GET  /api/velocity` | Velocity | Konfigure edilmiş penceredeki ortalama hız |
| `POST /api/ai/sprint-review` | Review | **EPIC-3** full review (summary+health+exec) |
| `GET  /api/sprints/{id}/summary` | Review | Sadece metrikler |
| `GET  /api/sprints/{id}/health` | Review | Sadece sağlık skoru |

---

## 9. Frontend Mimarisi

### Yapı
```
frontend/src
├── main.tsx        — React 18 StrictMode + BrowserRouter
├── App.tsx         — Route tablosu + ProtectedRoute + Shell (nav)
├── auth.ts         — sessionStorage tabanlı SessionInfo (token, user, exp)
├── api.ts          — axios instance + interceptors + helper API'leri
├── types.ts        — Backend record'larıyla 1:1 TS interface'leri
├── styles.css      — Tek dosya, dark theme + grid utilities
└── pages
    ├── Login.tsx
    ├── Planning.tsx       (EPIC-1)
    ├── Decomposition.tsx  (EPIC-2)
    └── Review.tsx         (EPIC-3)
```

### Önemli noktalar
- **Token interceptor:** her request'e `Authorization: Bearer ...` ekler;
  401 yakalanırsa sessionStorage temizlenir, `/login`'e yönlendirilir
  ([api.ts:26-46](../frontend/src/api.ts#L26-L46)).
- **Routing guard:** `ProtectedRoute` `isAuthenticated()` false ise `/login`'e
  redirect eder, son geldiği path'i `location.state.from` ile saklar
  ([App.tsx:10-16](../frontend/src/App.tsx#L10-L16)).
- **Vite dev proxy:** `/api` ve `/oauth` istekleri `http://localhost:8080`'e
  gider ([vite.config.ts:8-12](../frontend/vite.config.ts#L8-L12)). Browser
  CORS bypass, prod'da reverse-proxy gerekir.
- **Session scope:** `sessionStorage` (tab kapanınca silinir, localStorage
  bilinçli olarak tercih edilmedi).

---

## 10. Konfigürasyon ve Dış Bağımlılıklar

### `application.yml`
- `server.port=8080`
- `jira.base-url=https://jira.turkcell.com.tr`
- `jira.squad.system-group-patterns` — kullanıcı gruplarını filtrelemek için regex
- `auth.token-ttl-seconds=3600`, `auth.cleanup-interval-seconds=300`
- `llm.*` — provider/model/api-key/temperature
- `agile.backlog-jql` — squad bazlı default backlog filtresi
  (`text ~ "CHICAGOBILLS" AND statusCategory != Done`)
- `agile.closed-sprints-jql` — son 90 gün Done iş için JQL
- `agile.story-point-field=customfield_28820` — Turkcell DC tenant'a özgü, doğrulanmış
- `agile.velocity-last-n-sprints=4`
- `team.skill-matrix-resource=classpath:team.yml`

### `team.yml`
6 kişilik demo CHICAGOBILLS squad (Ahmet, Ayşe, Mehmet, Zeynep, Emre, Burak).
`SkillMatrixProvider` `@PostConstruct` ile bir kez yükler, hot reload yok.
Production'da YAML yerine DB/API beklentisi yorum satırında belirtilmiş.

### Çevresel değişkenler
| Değişken | Default | Açıklama |
|---|---|---|
| `LLM_PROVIDER` | `openai` | `stub` set edilirse OpenAI çağrısı yapılmaz |
| `OPENAI_API_KEY` | (yml içinde) | **Gerçek anahtar yml'de — production'da `.env`/secret'e taşınmalı** |
| `LLM_BASE_URL` | `https://api.openai.com/v1` | Self-hosted/Azure proxy için |
| `OPENAI_ORG_ID` | `""` | OpenAI organization header |

---

## 11. Operasyonel Yardımcılar

| Dosya | İşlev |
|---|---|
| [scripts/start-app.ps1](../scripts/start-app.ps1) | Backend + frontend ayrı pencerelerde başlatır (`all`/`backend`/`frontend`) |
| [scripts/stop-app.ps1](../scripts/stop-app.ps1) | 8080 ve 3000 portlarındaki süreçleri kapatır |
| [scripts/status.ps1](../scripts/status.ps1) | Port + process durumu |
| [jira_util/demo.ps1](../jira_util/demo.ps1) | Manuel REST smoke-test menüsü |

---

## 12. Hata Yönetimi (Defense-in-Depth)

| Katman | Sorumluluk | Davranış |
|---|---|---|
| Spring `@RestControllerAdvice` | Genel exception mapper | `HttpStatusCodeException` (Jira hatasını aynısıyla propagate eder), `RestClientException → 502`, validation → 400, vs. ([GlobalExceptionHandler.java](../src/main/java/com/turkcell/jiracli/exception/GlobalExceptionHandler.java)) |
| `JsonParser` | LLM'in yanlış formatlı çıktısı | 3 stratejili recovery; başarısızsa `InvalidLlmResponseException` |
| `ResponseValidator` | Şema uyumsuzluğu | service `isValid*` false → fallback'e düşer |
| `FallbackManager` | LLM çağrısı tamamen başarısız | Deterministik defaults (UI bunları "low confidence" gösterir) |
| Axios response interceptor | Frontend 401 | Session sil + redirect |

Bu zincir sayesinde **LLM tamamen erişilemese bile UI çalışır**: sizing
velocity heuristic'iyle, blocker generic uyarıyla, decomposition tek-task "manual
needed" mesajıyla, sprint review fallback özet ile döner.

---

## 13. Yapısal Notlar ve Bilinçli Tradeoff'lar

- **Read-only Jira:** Hackathon kuralı gereği AI akışları Jira'da hiçbir
  mutation yapmaz. `JiraClient`'taki create/comment/transition metodları
  `IssueController` üzerinden hala expose ediliyor — bunlar smoke test ve
  manuel kullanım için.
- **In-memory TokenStore:** Hackathon kapsamında yeterli; multi-instance deploy
  için Redis/JDBC gerekir.
- **Velocity yaklaşımı:** Tenant'ta Jira Software sprint API'sine erişim
  belirsiz olduğu için 90 günlük Done iş toplamı / `velocity-last-n-sprints`
  formülü kullanılıyor. Gerçek sprint API entegrasyonu yorum satırında TODO.
- **`customfield_28820`:** Story Point custom field ID'si tenant'a özgü; başka
  Jira instance'larda çalışmak için `agile.story-point-field` değiştirilmelidir.
- **OpenAI key yml içinde:** Demo kolaylığı için; production'da `.env`,
  Spring Cloud Config veya secret manager şart.
- **CORS `*`:** Hackathon scope. Prod'da origin allowlist gerekli.
- **Skill matrix statik YAML:** `SkillMatrixProvider` bunu `@PostConstruct` ile
  bir kez okur. Dinamik güncelleme için endpoint/DB lazım.
- **Stub fallback ladder:** `LLM_PROVIDER=stub` set edilirse OpenAI'ye hiç
  gidilmez — bu test/demo için tek başına yeterli ama gerçek confidence
  vermez. UI tarafı bunu özellikle göstermez; demoda dikkat.

---

## 14. Geliştirme & Demo Komutları

```powershell
# Backend + frontend birlikte
.\scripts\start-app.ps1

# Sadece backend
.\scripts\start-app.ps1 backend

# Sadece frontend (npm install gerekirse otomatik)
.\scripts\start-app.ps1 frontend

# Durum
.\scripts\status.ps1

# Kapat
.\scripts\stop-app.ps1
```

Backend: `http://localhost:8080` · Frontend: `http://localhost:3000`
Login: kişisel Jira credentials (ROPC).

---

## 15. İlgili Dokümanlar

- [docs/predictive-planning.md](predictive-planning.md) — EPIC-1 detaylı PRD prompt
- [docs/predictive-planning-analiz.md](predictive-planning-analiz.md) — analiz §1-32 (PromptBuilder kuralları, JQL örnekleri, health formülleri)
- [docs/development-plan.md](development-plan.md) — 4 saatlik geliştirme planı + mimari diyagramları
- [requirements/requirement1.txt](../requirements/requirement1.txt) — Hackathon brief
