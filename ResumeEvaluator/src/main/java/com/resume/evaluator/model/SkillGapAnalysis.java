package com.resume.evaluator.model;

import java.util.List;
import java.util.Map;

/**
 * Represents the structured skill-gap analysis returned by the AI service
 * when a resume's match score falls below 70%.
 */
public class SkillGapAnalysis {

    private int matchScore;
    private List<MissingSkill> missingSkills;
    private Map<String, List<String>> categorySummary;

    // ── Constructors ──────────────────────────────────────────────────────────

    public SkillGapAnalysis() {}

    public SkillGapAnalysis(int matchScore,
                            List<MissingSkill> missingSkills,
                            Map<String, List<String>> categorySummary) {
        this.matchScore      = matchScore;
        this.missingSkills   = missingSkills;
        this.categorySummary = categorySummary;
    }

    // ── Getters / Setters ─────────────────────────────────────────────────────

    public int getMatchScore()                              { return matchScore; }
    public void setMatchScore(int matchScore)               { this.matchScore = matchScore; }

    public List<MissingSkill> getMissingSkills()            { return missingSkills; }
    public void setMissingSkills(List<MissingSkill> v)      { this.missingSkills = v; }

    public Map<String, List<String>> getCategorySummary()  { return categorySummary; }
    public void setCategorySummary(Map<String, List<String>> v) { this.categorySummary = v; }

    // ── Inner model ───────────────────────────────────────────────────────────

    public static class MissingSkill {

        private String skill;
        private String category;
        private String importance;   // high | medium | low
        private String reason;
        private String suggestion;

        public MissingSkill() {}

        public String getSkill()                    { return skill; }
        public void setSkill(String skill)          { this.skill = skill; }

        public String getCategory()                 { return category; }
        public void setCategory(String category)    { this.category = category; }

        public String getImportance()               { return importance; }
        public void setImportance(String importance){ this.importance = importance; }

        public String getReason()                   { return reason; }
        public void setReason(String reason)        { this.reason = reason; }

        public String getSuggestion()               { return suggestion; }
        public void setSuggestion(String suggestion){ this.suggestion = suggestion; }
    }
}
