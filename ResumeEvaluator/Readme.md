# 🚀 Dynamic Resume Analyzer

A Spring Boot + MongoDB resume evaluation system with AI-powered DevOps skill-gap analysis.

## 📁 Project Structure

```
ResumeEvaluator/
├── src/                        ← Spring Boot source code
│   └── main/java/com/resume/evaluator/
│       ├── controller/ResumeController.java   ← REST API + UI
│       ├── service/ResumeService.java         ← Scoring logic
│       ├── service/SkillGapService.java       ← Skill-gap engine (static + Gemini)
│       ├── model/Resume.java
│       ├── model/SkillGapAnalysis.java
│       └── repository/ResumeRepository.java
├── Dockerfile                  ← Multi-stage Docker build
├── docker-compose.yml          ← App + MongoDB containers
├── pom.xml                     ← Maven dependencies
└── .env                        ← API key (optional)
```

## ✅ Features

- Upload a `.txt` resume and select a target role
- Calculates a **match score** (0–100%)
- If score < 70%: shows **missing skills** with category, importance, reason & how to learn
- **Works without any API key** — uses built-in static skill maps
- Optionally uses **Google Gemini API** for AI-generated analysis if key is available
- Supports 7 roles: DevOps Engineer, Cloud Engineer, Cybersecurity, Java Developer,
  Data Scientist, Frontend Developer, RPA Developer

## 🚀 How to Run

### Prerequisites
- Docker Desktop (running)
- Maven (`mvn`)
- Java 17+

### Steps

```powershell
# 1. Navigate to project folder
cd C:\Users\gsarv\OneDrive\Desktop\ResumeEvaluator

# 2. Build the JAR
mvn clean package -DskipTests

# 3. Start the containers
docker compose up -d --build

# 4. Open in browser
start http://localhost:8081/api/resumes/ui
```

### To stop
```powershell
docker compose down
```

## 🔑 Gemini API Key (Optional)

Edit `.env` and add your key for AI-enhanced suggestions:
```
GEMINI_API_KEY=AIzaSy...your-key-here
```
Get a free key at: https://aistudio.google.com/app/apikey

Without a key, the system uses its built-in static skill database — fully functional.

## 🌐 Endpoints

| Method | URL | Description |
|--------|-----|-------------|
| GET | `/api/resumes/ui` | Web UI |
| POST | `/api/resumes/evaluate?role=DevOps+Engineer` | Evaluate resume JSON |

## 📤 Sample API Request

```bash
curl -X POST "http://localhost:8081/api/resumes/evaluate?role=DevOps+Engineer" \
  -H "Content-Type: application/json" \
  -d '{"candidateName":"John","content":"Java developer with Spring Boot and SQL..."}'
```

## 📥 Sample Response (score < 70)

```json
{
  "matchScore": 33,
  "feedback": "...",
  "skillGapAnalysis": {
    "match_score": 33,
    "missingSkills": [
      {
        "skill": "Docker",
        "category": "DevOps Tools",
        "importance": "high",
        "reason": "Containerisation is core to modern DevOps",
        "suggestion": "Build and run apps with Docker; try Docker Desktop"
      }
    ],
    "categorySummary": {
      "DevOps Tools": ["Docker", "Kubernetes", "Terraform"],
      "CI/CD": ["Jenkins", "GitHub Actions"],
      "Monitoring": ["Prometheus", "Grafana"]
    }
  }
}
```
