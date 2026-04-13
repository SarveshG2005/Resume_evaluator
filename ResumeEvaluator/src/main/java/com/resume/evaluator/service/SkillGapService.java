package com.resume.evaluator.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resume.evaluator.model.SkillGapAnalysis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * Generates DevOps skill-gap analysis when matchScore < 70.
 * Strategy:
 *   1. Try Gemini API (gemini-2.0-flash-lite) if key is present and healthy.
 *   2. Fall back to static rule-based analysis — no API key required.
 */
@Service
public class SkillGapService {

    private static final Logger log = LoggerFactory.getLogger(SkillGapService.class);

    private static final int    THRESHOLD      = 70;
    private static final String MODEL          = "gemini-2.0-flash-lite";
    private static final String BASE_URL       =
            "https://generativelanguage.googleapis.com/v1/models/" + MODEL + ":generateContent?key=";
    private static final int    MAX_RETRIES    = 2;
    private static final long   RETRY_DELAY_MS = 3000;

    @Value("${gemini.api.key:}")
    private String geminiApiKey;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper  = new ObjectMapper();

    // ── Skill definitions per role ────────────────────────────────────────────

    /**
     * Each entry: { skillName, category, importance, reason, suggestion, keyword1, keyword2, ... }
     * Keywords are matched (case-insensitive) against the resume text.
     */
    private static final Map<String, List<String[]>> ROLE_SKILLS = new LinkedHashMap<>();

    static {
        // DevOps Engineer
        ROLE_SKILLS.put("devops engineer", List.of(
            s("Docker",       "DevOps Tools", "high",   "Containerisation is core to modern DevOps",          "Build and run apps with Docker; try Docker Desktop",          "docker"),
            s("Kubernetes",   "DevOps Tools", "high",   "Orchestrates containers at scale",                   "Deploy a sample app on Minikube locally",                     "kubernetes","k8s","kubectl"),
            s("Terraform",    "DevOps Tools", "high",   "Infrastructure-as-Code is a key DevOps practice",   "Provision AWS resources with Terraform free tier",            "terraform","iac"),
            s("Jenkins",      "CI/CD",        "high",   "Most widely used CI/CD automation server",           "Build a Jenkins pipeline for a GitHub repo",                  "jenkins","ci/cd","pipeline"),
            s("GitHub Actions","CI/CD",       "medium", "Cloud-native CI/CD integrated with GitHub",          "Add a GitHub Actions workflow to automate tests",             "github actions","workflow"),
            s("AWS",          "Cloud",        "high",   "Leading cloud platform required by most employers",  "Complete AWS Cloud Practitioner free course",                  "aws","amazon web services","ec2","s3","lambda"),
            s("Prometheus",   "Monitoring",   "medium", "Industry-standard metrics and alerting tool",        "Set up Prometheus with a Node Exporter on a VM",             "prometheus","metrics"),
            s("Grafana",      "Monitoring",   "medium", "Visualises metrics from Prometheus and other sources","Build a Grafana dashboard connected to Prometheus",          "grafana","dashboard"),
            s("Bash",         "Scripting",    "medium", "Shell scripting automates repetitive DevOps tasks",  "Write Bash scripts to automate server setup tasks",           "bash","shell script"),
            s("Ansible",      "DevOps Tools", "medium", "Agentless configuration management tool",            "Automate server config with Ansible playbooks",               "ansible","playbook")
        ));

        // Cloud Engineer
        ROLE_SKILLS.put("cloud engineer", List.of(
            s("AWS",          "Cloud",        "high",   "Dominant cloud platform; required for most roles",   "Earn AWS Cloud Practitioner or Solutions Architect cert",    "aws","ec2","s3","lambda","amazon web services"),
            s("Azure",        "Cloud",        "medium", "Second largest cloud; valued by enterprise clients", "Complete Microsoft Azure Fundamentals (AZ-900) free path",   "azure","microsoft cloud"),
            s("GCP",          "Cloud",        "medium", "Google Cloud growing fast in data/ML workloads",    "Try GCP free tier and complete Associate Cloud Engineer",    "gcp","google cloud","bigquery"),
            s("Terraform",    "DevOps Tools", "high",   "IaC is essential for reliable cloud provisioning",  "Write Terraform scripts to spin up AWS infrastructure",      "terraform","iac"),
            s("Kubernetes",   "DevOps Tools", "high",   "Managed K8s (EKS/AKS/GKE) used heavily in cloud",  "Deploy apps on EKS or GKE and manage scaling",               "kubernetes","k8s","kubectl","eks","aks","gke"),
            s("Docker",       "DevOps Tools", "high",   "Containers are the standard cloud runtime unit",    "Dockerise an app and push to ECR or Docker Hub",             "docker","container"),
            s("Prometheus",   "Monitoring",   "medium", "Cloud-native monitoring with alerting rules",        "Use AWS CloudWatch and Prometheus for unified monitoring",    "prometheus","cloudwatch","monitoring"),
            s("Python",       "Scripting",    "medium", "Used for cloud automation, SDKs and Lambda functions","Build a serverless function in Python on AWS Lambda",       "python","boto3","lambda"),
            s("GitHub Actions","CI/CD",       "medium", "Automates deploy pipelines to cloud environments",  "Create a GitHub Actions workflow that deploys to AWS",       "github actions","ci/cd")
        ));

        // Cybersecurity
        ROLE_SKILLS.put("cybersecurity", List.of(
            s("Network Security",  "DevOps Tools", "high",  "Understanding firewalls and network protocols is fundamental",  "Study CompTIA Network+ or Cisco CCNA fundamentals",         "firewall","vpn","network","tcp","osi"),
            s("SIEM / Splunk",     "Monitoring",   "high",  "SIEM tools are core to threat detection and response",          "Set up a free Splunk instance and ingest sample logs",      "siem","splunk","elk","log analysis"),
            s("Penetration Testing","DevOps Tools","high",  "Ethical hacking skills are in high demand",                     "Practice on HackTheBox or TryHackMe platforms",             "penetration","pentest","metasploit","burp suite","nmap"),
            s("Python",            "Scripting",    "medium","Python is the go-to language for security scripting",           "Write Python scripts for port scanning and log analysis",   "python","scripting","automation"),
            s("Linux",             "DevOps Tools", "high",  "Most servers and security tools run on Linux",                  "Practice Linux administration on Ubuntu or Kali Linux",     "linux","kali","bash","unix"),
            s("Cloud Security",    "Cloud",        "medium","Cloud misconfigurations are a leading attack vector",           "Study AWS Security Specialty or AZ-500 Azure Security",    "aws security","iam","cloud security","azure security"),
            s("Incident Response", "Monitoring",   "high",  "Ability to detect and respond to breaches is critical",        "Follow NIST Incident Response framework and simulate drills","incident response","forensics","threat hunting")
        ));

        // Java Developer
        ROLE_SKILLS.put("java developer", List.of(
            s("Spring Boot",   "DevOps Tools", "high",   "Industry-standard Java framework for REST APIs",     "Build a REST API with Spring Boot and H2 database",           "spring boot","spring framework","springboot"),
            s("Maven/Gradle",  "CI/CD",        "medium", "Build tools are essential in Java projects",          "Use Maven to manage dependencies and build lifecycles",        "maven","gradle","pom.xml","build tool"),
            s("JUnit / Mockito","CI/CD",       "high",   "Unit and integration testing is a must-have skill",  "Write unit tests with JUnit 5 and mock dependencies",         "junit","mockito","test","tdd"),
            s("Microservices", "DevOps Tools", "high",   "Java roles increasingly require microservice design","Build a microservices app with Spring Cloud",                 "microservice","rest api","api gateway","service mesh"),
            s("Docker",        "DevOps Tools", "medium", "Containerising Java apps is standard practice",      "Dockerise a Spring Boot app and push to Docker Hub",          "docker","container","dockerfile"),
            s("SQL/JPA",       "DevOps Tools", "high",   "Database skills are required for backend roles",     "Practice SQL queries and use Hibernate/JPA with Spring",      "sql","jpa","hibernate","jdbc","mysql","postgresql"),
            s("Git",           "CI/CD",        "high",   "Version control is a baseline requirement",          "Learn Git branching, pull requests and merge strategies",     "git","github","gitlab","bitbucket","version control"),
            s("CI/CD Pipeline","CI/CD",        "medium", "Automated builds and deploys improve delivery speed","Set up GitHub Actions or Jenkins for your Java project",      "jenkins","github actions","ci/cd","pipeline")
        ));

        // Data Scientist
        ROLE_SKILLS.put("data scientist", List.of(
            s("Python",        "Scripting",    "high",   "Python is the primary language for data science",    "Complete Python for Data Science course on Kaggle",           "python","pandas","numpy","scipy"),
            s("Machine Learning","DevOps Tools","high",  "ML model building is the core of data science",      "Build classification/regression models with scikit-learn",    "machine learning","ml","scikit","sklearn","model"),
            s("Deep Learning", "DevOps Tools", "medium", "Deep learning powers advanced AI applications",      "Build a neural network with TensorFlow or PyTorch",           "deep learning","tensorflow","pytorch","keras","neural network"),
            s("SQL",           "DevOps Tools", "high",   "SQL is essential for data extraction and analysis",  "Practice complex SQL queries and window functions on LeetCode","sql","database","query","mysql","postgresql"),
            s("Statistics",    "DevOps Tools", "high",   "Statistical knowledge underpins valid ML models",    "Study probability, hypothesis testing and regression deeply", "statistics","hypothesis","regression","probability","distribution"),
            s("Data Visualisation","Monitoring","medium","Communicating insights visually is a key skill",     "Build dashboards with Matplotlib, Seaborn or Tableau",        "matplotlib","seaborn","tableau","power bi","visualization"),
            s("Cloud ML",      "Cloud",        "medium", "AWS SageMaker, GCP Vertex AI used in production",   "Deploy a model to AWS SageMaker or Google Vertex AI",         "sagemaker","vertex","mlflow","azure ml"),
            s("Big Data",      "DevOps Tools", "medium", "Spark and Hadoop handle large-scale data processing","Build a Spark job to process large CSV datasets",             "spark","hadoop","kafka","big data","distributed")
        ));

        // Frontend Developer
        ROLE_SKILLS.put("frontend developer", List.of(
            s("React",         "DevOps Tools", "high",   "React is the most in-demand frontend framework",     "Build a project with React hooks, state, and routing",        "react","reactjs","jsx","hooks","redux"),
            s("TypeScript",    "Scripting",    "high",   "TypeScript is now expected in most frontend roles",  "Add TypeScript to an existing JavaScript project",            "typescript","ts","type safety"),
            s("CSS / Tailwind","DevOps Tools", "medium", "Modern styling skills improve UI quality",           "Build responsive layouts with Flexbox, Grid and Tailwind",    "css","tailwind","sass","scss","flexbox","grid"),
            s("REST APIs",     "DevOps Tools", "high",   "Consuming APIs is core to frontend development",     "Fetch data from a public API using fetch() or Axios",         "api","rest","axios","fetch","http"),
            s("Git",           "CI/CD",        "high",   "Version control is a baseline requirement",          "Learn Git branching and pull request workflows on GitHub",    "git","github","gitlab","version control"),
            s("Testing",       "CI/CD",        "medium", "Frontend testing ensures UI reliability",            "Write unit tests with Jest and component tests with RTL",     "jest","testing library","cypress","unit test","e2e"),
            s("Webpack/Vite",  "CI/CD",        "low",    "Build tooling knowledge speeds up development",      "Configure Vite for a React project with hot-module reload",   "webpack","vite","bundler","parcel"),
            s("Accessibility", "DevOps Tools", "medium", "WCAG compliance is increasingly required",          "Audit a site with Lighthouse and fix accessibility issues",   "accessibility","aria","wcag","a11y")
        ));

        // RPA Developer
        ROLE_SKILLS.put("rpa developer", List.of(
            s("UiPath",        "DevOps Tools", "high",   "UiPath is the leading RPA platform globally",        "Complete UiPath Academy Foundation course (free)",            "uipath","ui path","studio","orchestrator"),
            s("Automation Anywhere","DevOps Tools","high","Second largest RPA vendor widely adopted in banking","Complete Automation Anywhere Essentials training",            "automation anywhere","aa360","control room"),
            s("Blue Prism",    "DevOps Tools", "medium", "Blue Prism is common in enterprise financial firms", "Study Blue Prism Developer certification materials",          "blue prism","blueprism"),
            s("Python",        "Scripting",    "medium", "Python extends RPA bots with custom logic",          "Write Python scripts that integrate with RPA workflows",      "python","scripting"),
            s("VBA/Excel",     "Scripting",    "medium", "Many RPA processes automate Excel/Office tasks",     "Learn Excel VBA macros for automation foundations",           "vba","excel","macro","office automation"),
            s("SQL",           "DevOps Tools", "medium", "RPA bots often read/write to databases",            "Practice SQL for reading and updating database records",      "sql","database","query","mysql"),
            s("Process Design","DevOps Tools", "high",   "Business process mapping is core to RPA delivery",  "Create BPMN process diagrams for a real-world workflow",      "process design","bpmn","process mapping","pdd","sdd")
        ));
    }

    /** Helper to build a skill definition array */
    private static String[] s(String skill, String cat, String imp, String reason, String suggestion, String... keywords) {
        String[] arr = new String[5 + keywords.length];
        arr[0] = skill; arr[1] = cat; arr[2] = imp; arr[3] = reason; arr[4] = suggestion;
        System.arraycopy(keywords, 0, arr, 5, keywords.length);
        return arr;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    public SkillGapAnalysis analyze(String resumeText, String role, int matchScore) {

        if (matchScore >= THRESHOLD) {
            log.debug("Score {} >= threshold {}; skipping gap analysis.", matchScore, THRESHOLD);
            return null;
        }

        // Try Gemini first if key is configured
        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                String prompt  = buildPrompt(resumeText, role, matchScore);
                String rawJson = callGemini(prompt);
                SkillGapAnalysis result = parseResponse(rawJson, matchScore);
                if (result != null && result.getMissingSkills() != null && !result.getMissingSkills().isEmpty()) {
                    log.info("Gemini analysis succeeded with {} missing skills.", result.getMissingSkills().size());
                    return result;
                }
            } catch (Exception e) {
                log.warn("Gemini failed ({}); falling back to static analysis.", e.getMessage());
            }
        }

        // Static fallback — always works, no API key needed
        log.info("Using static skill-gap analysis for role: {}", role);
        return staticAnalyze(resumeText, role, matchScore);
    }

    // ── Static analysis ────────────────────────────────────────────────────────

    private SkillGapAnalysis staticAnalyze(String resumeText, String role, int matchScore) {
        String resumeLower = resumeText.toLowerCase();
        String roleLower   = role.toLowerCase().trim();

        // Find best-matching role key
        List<String[]> skillDefs = null;
        for (Map.Entry<String, List<String[]>> entry : ROLE_SKILLS.entrySet()) {
            if (roleLower.contains(entry.getKey()) || entry.getKey().contains(roleLower)) {
                skillDefs = entry.getValue();
                break;
            }
        }

        // Default to DevOps if no match found
        if (skillDefs == null) {
            skillDefs = ROLE_SKILLS.get("devops engineer");
            log.info("No exact role match for '{}'; defaulting to DevOps Engineer skills.", role);
        }

        List<SkillGapAnalysis.MissingSkill> missing   = new ArrayList<>();
        Map<String, List<String>>           catSummary = new LinkedHashMap<>();

        for (String[] def : skillDefs) {
            String skill      = def[0];
            String category   = def[1];
            String importance = def[2];
            String reason     = def[3];
            String suggestion = def[4];

            // Check if any keyword appears in the resume
            boolean found = false;
            for (int i = 5; i < def.length; i++) {
                if (resumeLower.contains(def[i].toLowerCase())) { found = true; break; }
            }

            if (!found) {
                SkillGapAnalysis.MissingSkill ms = new SkillGapAnalysis.MissingSkill();
                ms.setSkill(skill);
                ms.setCategory(category);
                ms.setImportance(importance);
                ms.setReason(reason);
                ms.setSuggestion(suggestion);
                missing.add(ms);
                catSummary.computeIfAbsent(category, k -> new ArrayList<>()).add(skill);
            }
        }

        SkillGapAnalysis analysis = new SkillGapAnalysis();
        analysis.setMatchScore(matchScore);
        analysis.setMissingSkills(missing);
        analysis.setCategorySummary(catSummary);
        return analysis;
    }

    // ── Gemini helpers ────────────────────────────────────────────────────────

    private String buildPrompt(String resume, String jobRole, int score) {
        return """
                You are a DevOps career coach.

                Match score: %d%%

                RESUME:
                %s

                JOB ROLE:
                %s

                Return STRICT JSON ONLY:

                {
                  "match_score": <int>,
                  "missing_skills": [
                    {
                      "skill": "<name>",
                      "category": "<DevOps Tools|Cloud|CI/CD|Monitoring|Scripting>",
                      "importance": "<high|medium|low>",
                      "reason": "<max 15 words>",
                      "suggestion": "<max 20 words>"
                    }
                  ],
                  "category_summary": {
                    "DevOps Tools": [],
                    "Cloud": [],
                    "CI/CD": [],
                    "Monitoring": [],
                    "Scripting": []
                  }
                }

                Rules:
                - Only include missing or weak skills
                - Keep responses concise
                - Use DevOps context
                - No explanations outside JSON
                - Omit empty categories
                """.formatted(score, resume, jobRole);
    }

    private String callGemini(String userPrompt) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> part    = Map.of("text", userPrompt);
        Map<String, Object> content = Map.of("parts", List.of(part));
        Map<String, Object> genCfg  = Map.of("temperature", 0.3);
        Map<String, Object> body    = new LinkedHashMap<>();
        body.put("contents",         List.of(content));
        body.put("generationConfig", genCfg);

        String url = BASE_URL + geminiApiKey;
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        Exception lastException = null;
        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            try {
                ResponseEntity<String> response = restTemplate.postForEntity(url, request, String.class);
                log.info("Gemini responded OK on attempt {}", attempt);
                JsonNode root = parseJson(response.getBody());
                return root.path("candidates").get(0)
                           .path("content").path("parts").get(0)
                           .path("text").asText();
            } catch (HttpClientErrorException e) {
                lastException = e;
                log.warn("Gemini attempt {}/{} failed — HTTP {} — {}",
                        attempt, MAX_RETRIES, e.getStatusCode(),
                        e.getResponseBodyAsString().substring(0, Math.min(200, e.getResponseBodyAsString().length())));
                if (e.getStatusCode().value() == 429 && attempt < MAX_RETRIES) {
                    try { Thread.sleep(RETRY_DELAY_MS); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
                } else {
                    break;
                }
            }
        }
        throw new RuntimeException("Gemini failed", lastException);
    }

    private SkillGapAnalysis parseResponse(String rawJson, int fallbackScore) {
        try {
            String clean = rawJson.replaceAll("(?s)```json\\s*", "").replaceAll("```", "").trim();
            JsonNode node = parseJson(clean);

            SkillGapAnalysis analysis = new SkillGapAnalysis();
            analysis.setMatchScore(node.path("match_score").asInt(fallbackScore));

            List<SkillGapAnalysis.MissingSkill> skills = new ArrayList<>();
            for (JsonNode s : node.path("missing_skills")) {
                SkillGapAnalysis.MissingSkill ms = new SkillGapAnalysis.MissingSkill();
                ms.setSkill(s.path("skill").asText());
                ms.setCategory(s.path("category").asText());
                ms.setImportance(s.path("importance").asText());
                ms.setReason(s.path("reason").asText());
                ms.setSuggestion(s.path("suggestion").asText());
                skills.add(ms);
            }
            analysis.setMissingSkills(skills);

            Map<String, List<String>> summary = new LinkedHashMap<>();
            node.path("category_summary").fields().forEachRemaining(entry -> {
                List<String> items = new ArrayList<>();
                entry.getValue().forEach(v -> items.add(v.asText()));
                summary.put(entry.getKey(), items);
            });
            analysis.setCategorySummary(summary);
            return analysis;

        } catch (Exception e) {
            log.error("Failed to parse Gemini JSON: {}", e.getMessage());
            return null;
        }
    }

    private JsonNode parseJson(String json) {
        try { return objectMapper.readTree(json); }
        catch (Exception e) { throw new RuntimeException("JSON parse error: " + e.getMessage(), e); }
    }
}
