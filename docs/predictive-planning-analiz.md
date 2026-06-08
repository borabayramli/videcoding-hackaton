AI AGILE MANAGER
Product Analysis & Architecture Document
Version 1.0
IFTS AI Hackathon
________________________________________
1. Executive Summary
AI Agile Manager, Jira üzerinde çalışan Scrum/Kanban ekiplerinin sprint planlama, görev kırılımı, kaynak atama ve sprint değerlendirme süreçlerini yapay zeka desteğiyle optimize eden karar destek platformudur.
Ürün üç temel modülden oluşmaktadır:
1.	Predictive Planning
2.	Task Decomposition & Smart Assignment
3.	AI Sprint Review & Executive Dashboard
Temel amaç:
Planlama ve raporlama için harcanan zamanı azaltmak, takımın odağını geliştirmeye ve değer üretmeye yönlendirmek.
________________________________________
2. Product Vision
Bugün ekipler:
•	Story point tahminlerini manuel yapıyor.
•	Sprint kapasitesini manuel hesaplıyor.
•	Teknik görev kırılımını manuel hazırlıyor.
•	İş dağılımını tecrübeye göre yapıyor.
•	Sprint review raporlarını manuel oluşturuyor.
AI Agile Manager:
•	Jira'yı okur.
•	Geçmiş sprintleri analiz eder.
•	Tahmin üretir.
•	Görevleri parçalar.
•	Kaynak önerir.
•	Yönetici raporu oluşturur.
________________________________________
3. High Level Architecture
React Frontend
      ↓
Spring Boot Backend
      ↓
Agile Intelligence Layer
      ↓
Jira Integration Layer
      ↓
Jira REST API

      ↓

LLM Integration Layer
      ↓
Gemini / OpenAI
________________________________________
4. Logical Architecture
Frontend Layer
React
Modüller:
•	Planning Workspace
•	Task Decomposition
•	Assignment Center
•	Sprint Dashboard
________________________________________
Backend Layer
Spring Boot
Servisler:
PlanningController
TaskController
ReviewController

PredictivePlanningService
TaskDecompositionService
AssignmentService
SprintReviewService

JiraService
VelocityService
LlmService
________________________________________
AI Layer
LLM doğrudan kullanılmaz.
AI katmanı aşağıdaki bileşenlerden oluşur:
Prompt Builder
Response Validator
JSON Parser
Fallback Manager
________________________________________
5. Core Design Principle
LLM karar üretir.
Backend kontrol eder.
Önemli kural:
LLM = Decision Engine

Backend = Control Layer
LLM hiçbir zaman doğrudan kullanıcıya cevap dönmez.
Backend:
•	Veriyi toplar
•	Prompt oluşturur
•	JSON doğrular
•	Sonucu normalize eder
________________________________________
EPIC-1
Predictive Planning
________________________________________
6. Business Problem
Story point tahminleri kişiye göre değişmektedir.
Takımlar:
•	Karmaşıklığı yanlış değerlendirebilmektedir.
•	Geçmiş sprint verilerinden faydalanamamaktadır.
•	Kapasitelerinin üzerinde planlama yapabilmektedir.
Sonuç:
•	Carry Over
•	Sprint Failure
•	Düşük öngörülebilirlik
________________________________________
7. Objective
AI destekli sizing önerisi sunmak.
Velocity bazlı planlama desteği vermek.
________________________________________
8. User Stories
US-101
As a Scrum Master
I want AI sizing recommendations
So that sprint planning becomes more objective.
________________________________________
US-102
As a Team Lead
I want blocker analysis
So that risks are identified early.
________________________________________
9. Jira Data Requirements
Issue
•	Key
•	Summary
•	Description
•	Labels
•	Priority
•	Components
•	Existing Story Point
Sprint
•	Sprint Name
•	Sprint State
Historical Data
•	Closed Sprint Issues
•	Velocity
•	Cycle Time
________________________________________
10. Velocity Calculation
Formula:
Velocity =
Completed Story Points
Example:
Sprint 20 = 26

Sprint 21 = 29

Sprint 22 = 31

Sprint 23 = 28
Average Velocity:
28.5
________________________________________
11. Predictive Sizing Flow
User selects Jira Issue
          ↓
Backend reads Jira Issue
          ↓
Backend loads historical issues
          ↓
Velocity calculated
          ↓
Prompt Builder
          ↓
LLM
          ↓
JSON Response
          ↓
Validation
          ↓
Frontend
________________________________________
12. Predictive Sizing Prompt
Inputs:
•	Summary
•	Description
•	Existing Story Point
•	Historical Similar Issues
•	Team Velocity
Outputs:
{
  "predictedStoryPoint": 8,
  "confidenceScore": 85,
  "riskLevel": "Medium",
  "reasoning": ""
}
________________________________________
13. Blocker Analysis
Input:
Waiting for API Contract
Output:
{
  "rootCause": "",
  "riskLevel": "",
  "recommendations": []
}
________________________________________
EPIC-2
Task Decomposition & Smart Assignment
________________________________________
14. Business Problem
Story'ler yeterince parçalanmadan sprint'e alınmaktadır.
Sonuç:
•	Belirsizlik
•	İş yükü dengesizliği
•	Gecikmeler
________________________________________
15. Objective
Story'yi teknik alt görevlere ayırmak.
Kaynak önerisi sunmak.
________________________________________
16. User Stories
US-201
As a Team Lead
I want AI to generate technical subtasks
So that implementation can start immediately.
________________________________________
US-202
As a Scrum Master
I want smart assignment suggestions
So that workload becomes balanced.
________________________________________
17. Team Skill Matrix
Her ekip üyesi için:
{
  "name": "Ahmet",
  "skills": [
    "Java",
    "Spring",
    "Oracle"
  ],
  "capacity": 20,
  "currentLoad": 12
}
________________________________________
18. Task Decomposition Flow
Selected Story
      ↓
Prompt Builder
      ↓
LLM
      ↓
Generated Technical Tasks
________________________________________
19. Generated Task Types
Frontend
Backend
Database
Integration
Testing
DevOps
Documentation
________________________________________
20. Assignment Flow
Generated Tasks
        ↓
Skill Matrix
        ↓
Capacity Check
        ↓
Prompt Builder
        ↓
LLM
        ↓
Assignment Suggestions
________________________________________
21. Assignment Scoring
Suggested Formula
Assignment Score

=
Skill Match * 50%

+
Available Capacity * 30%

+
Availability * 20%
________________________________________
22. Assignment Output
{
  "task": "Backend API Development",
  "owner": "Ahmet",
  "alternative": "Mehmet",
  "reason": ""
}
________________________________________
EPIC-3
AI Sprint Review & Dashboard
________________________________________
23. Business Problem
Sprint review hazırlıkları zaman almaktadır.
Yöneticiler sprint performansını hızlı görememektedir.
________________________________________
24. Objective
Yönetici seviyesinde sprint görünürlüğü sağlamak.
________________________________________
25. User Stories
US-301
As an Engineering Manager
I want AI generated sprint summaries
So that I can understand sprint outcomes quickly.
________________________________________
US-302
As a Scrum Master
I want sprint health metrics
So that I can identify improvement areas.
________________________________________
26. Dashboard Widgets
Sprint Summary
Completed Tasks
Completed Story Points
Blocked Tasks
________________________________________
Planned vs Actual
Planned SP
Completed SP
Variance
________________________________________
Velocity Trend
Last 5 Sprints
________________________________________
Carry Over Trend
Current
Previous
Trend
________________________________________
Sprint Health
Score
1-100
________________________________________
27. Sprint Health Score
Formula
Velocity Achievement
40%

Carry Over
20%

Blocked Tasks
20%

Capacity Balance
20%
Example:
Velocity Achievement = 85

Carry Over = 70

Blocked = 90

Capacity Balance = 80

Health Score = 83
________________________________________
28. Sprint Review Flow
Sprint Data
      ↓
Metrics Calculation
      ↓
Health Score
      ↓
Prompt Builder
      ↓
LLM
      ↓
Executive Summary
________________________________________
29. Executive Summary Output
{
  "summaryTitle": "",
  "whatWeAchieved": "",
  "risks": [],
  "recommendations": []
}
________________________________________
30. Backend ↔ LLM Communication Standard
Her AI çağrısı aşağıdaki şablonu kullanmalıdır.
Role
You are a Senior Agile Coach...
Context
We are analyzing Jira sprint data...
Input
JSON veri
Rules
•	Use Fibonacci
•	Do not invent missing data
•	Return JSON only
Output Schema
Beklenen JSON
________________________________________
31. LLM Response Validation
Backend:
1.	JSON parse eder
2.	Schema doğrular
3.	Eksik alan kontrolü yapar
4.	Hata varsa retry eder
5.	Fallback üretir
________________________________________
32. API Design
Planning
POST /api/ai/predictive-sizing
Decomposition
POST /api/ai/decompose-task
Assignment
POST /api/ai/suggest-assignment
Sprint Review
POST /api/ai/sprint-review
________________________________________
33. MVP Screens
Screen-1
Planning Workspace
Screen-2
Task Decomposition & Assignment
Screen-3
Sprint Review Dashboard
________________________________________
34. Demo Flow
1.	Jira backlog yüklenir
2.	Velocity hesaplanır
3.	AI story point önerir
4.	Story parçalanır
5.	Kaynak önerilir
6.	Sprint dashboard görüntülenir
7.	AI review raporu üretilir
________________________________________
35. Success Metrics
Prediction Accuracy > 70%
Task Generation Time < 5 sec
Assignment Accuracy > 80%
Dashboard Response < 3 sec
Planning Time Reduction > 50%
Sprint Health Calculation Accuracy = 100%
