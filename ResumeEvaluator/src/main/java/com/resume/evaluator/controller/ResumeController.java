package com.resume.evaluator.controller;

import com.resume.evaluator.model.Resume;
import com.resume.evaluator.model.SkillGapAnalysis;
import com.resume.evaluator.service.ResumeService;
import com.resume.evaluator.service.SkillGapService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/resumes")
public class ResumeController {

    private final ResumeService   resumeService;
    private final SkillGapService skillGapService;

    public ResumeController(ResumeService resumeService, SkillGapService skillGapService) {
        this.resumeService   = resumeService;
        this.skillGapService = skillGapService;
    }

    // ── UI endpoint (unchanged) ───────────────────────────────────────────────

    @GetMapping(value = "/ui", produces = MediaType.TEXT_HTML_VALUE)
    public String getGui() {
        return "<html><head><link href='https://cdn.jsdelivr.net/npm/bootstrap@5.3.0/dist/css/bootstrap.min.css' rel='stylesheet'></head>" +
               "<body class='bg-light'><div class='container mt-5'><div class='card shadow-lg p-4 mx-auto' style='max-width: 860px;'>" +
               "<h2 class='text-center mb-4'>🚀 Dynamic Resume Analyzer</h2>" +
               "<div class='row'><div class='col-md-6 mb-3'><label class='form-label font-weight-bold'>Target Role</label>" +
               "<select id='role' class='form-select'>" +
               "<option>Cybersecurity</option><option>RPA Developer</option><option>Java Developer</option>" +
               "<option>DevOps Engineer</option><option>Data Scientist</option><option>Frontend Developer</option><option>Cloud Engineer</option>" +
               "</select></div>" +
               "<div class='col-md-6 mb-3'><label class='form-label'>Candidate Name</label><input type='text' id='name' class='form-control'></div></div>" +
               "<div class='mb-3'><label class='form-label'>Upload Resume (.txt)</label><input type='file' id='fileInput' class='form-control' accept='.txt'></div>" +
               "<button onclick='process()' id='runBtn' class='btn btn-primary w-100 fw-bold'>Run Analysis</button>" +
               "<div id='res' class='mt-4 p-4 bg-white border rounded d-none text-center'>" +
               "<h5 class='text-muted'>Score for <span id='rRole' class='text-dark fw-bold'></span></h5>" +
               "<div class='display-1 text-primary my-2' id='rScore'></div>" +
               "<div id='rFeed' class='alert alert-info'></div></div>" +
               "<div id='gapSection' class='mt-4 d-none'></div>" +
               "</div></div>" +
               "<script>async function process(){" +
               "document.getElementById('runBtn').disabled=true; document.getElementById('runBtn').innerText='Analysing...';" +
               "const file = document.getElementById('fileInput').files[0];" +
               "const name = document.getElementById('name').value;" +
               "const role = document.getElementById('role').value;" +
               "if(!file || !name){alert('Please fill in all fields!'); document.getElementById('runBtn').disabled=false; document.getElementById('runBtn').innerText='Run Analysis'; return;}" +
               "const text = await file.text();" +
               "const d = {candidateName: name, content: text};" +
               "try{" +
               "const r = await fetch('/api/resumes/evaluate?role='+encodeURIComponent(role),{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(d)});" +
               "const res = await r.json();" +
               "document.getElementById('res').classList.remove('d-none');" +
               "document.getElementById('rRole').innerText = role;" +
               "const score = res.matchScore ?? res.score;" +
               "const scoreEl = document.getElementById('rScore');" +
               "scoreEl.innerText = score + '%';" +
               "scoreEl.className = 'display-1 my-2 fw-bold ' + (score>=70?'text-success':score>=50?'text-warning':'text-danger');" +
               "document.getElementById('rFeed').innerText = res.feedback;" +
               "const gap = res.skillGapAnalysis;" +
               "const gapSection = document.getElementById('gapSection');" +
               "if(gap && gap.missingSkills && gap.missingSkills.length>0){" +
               "  let html='<div class=\"card border-warning shadow-sm\">';" +
               "  html+='<div class=\"card-header bg-warning text-dark fw-bold fs-5\">⚠️ Skill Gap Analysis — You Need These Skills</div>';" +
               "  html+='<div class=\"card-body p-0\">';" +
               "  html+='<table class=\"table table-hover table-sm mb-0\">';" +
               "  html+='<thead class=\"table-dark\"><tr><th>Skill</th><th>Category</th><th>Importance</th><th>Why Missing</th><th>How to Learn</th></tr></thead><tbody>';" +
               "  for(const s of gap.missingSkills){" +
               "    const badge=s.importance==='high'?'danger':s.importance==='medium'?'warning text-dark':'secondary';" +
               "    html+='<tr><td class=\"fw-semibold\">'+s.skill+'</td>';" +
               "    html+='<td><span class=\"badge bg-info text-dark\">'+s.category+'</span></td>';" +
               "    html+='<td><span class=\"badge bg-'+badge+'\">'+s.importance+'</span></td>';" +
               "    html+='<td class=\"text-muted small\">'+s.reason+'</td>';" +
               "    html+='<td class=\"small\">'+s.suggestion+'</td></tr>';" +
               "  }" +
               "  html+='</tbody></table></div>';" +
               "  if(gap.categorySummary){" +
               "    const cats=Object.entries(gap.categorySummary).filter(([,v])=>v&&v.length>0);" +
               "    if(cats.length>0){" +
               "      html+='<div class=\"card-footer bg-light\"><p class=\"fw-bold mb-2\">📊 By Category:</p><ul class=\"list-unstyled mb-0\">';" +
               "      for(const [cat,items] of cats) html+='<li class=\"mb-1\"><span class=\"badge bg-secondary me-1\">'+cat+'</span>'+items.join(', ')+'</li>';" +
               "      html+='</ul></div>';" +
               "    }" +
               "  }" +
               "  html+='</div>';" +
               "  gapSection.innerHTML=html; gapSection.classList.remove('d-none');" +
               "}else{gapSection.classList.add('d-none'); gapSection.innerHTML='';}" +
               "}catch(e){alert('Error: '+e.message);}" +
               "finally{document.getElementById('runBtn').disabled=false; document.getElementById('runBtn').innerText='Run Analysis';}" +
               "}</script></body></html>";
    }

    // ── Evaluate endpoint ─────────────────────────────────────────────────────

    @PostMapping("/evaluate")
    public ResponseEntity<Map<String, Object>> evaluate(
            @RequestParam String role,
            @RequestBody Resume resume) {

        // Existing scoring logic (unchanged)
        Resume saved      = resumeService.evaluateAndSave(resume, role);
        int    matchScore = saved.getMatchScore();

        // Build response (preserves all original fields)
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id",            saved.getId());
        response.put("candidateName", saved.getCandidateName());
        response.put("role",          role);
        response.put("score",         matchScore);
        response.put("matchScore",    matchScore);
        response.put("feedback",      saved.getFeedback());

        // Attach gap analysis only when score is below threshold
        SkillGapAnalysis gap = skillGapService.analyze(
                saved.getContent(),   // resume plain text
                role,                 // job description / role label
                matchScore
        );
        if (gap != null) {
            response.put("skillGapAnalysis", gap);
        }

        return ResponseEntity.ok(response);
    }
}