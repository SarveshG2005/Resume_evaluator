package com.resume.evaluator.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "resumes")
public class Resume {
    @Id
    private String id;
    private String candidateName;
    private String content;
    private int score;
    private String feedback;

    // Standard Getters and Setters
    public String getId()                       { return id; }
    public void setId(String id)                { this.id = id; }

    public String getCandidateName()            { return candidateName; }
    public void setCandidateName(String name)   { this.candidateName = name; }

    public String getContent()                  { return content; }
    public void setContent(String content)      { this.content = content; }

    public int getScore()                       { return score; }
    public void setScore(int score)             { this.score = score; }

    /** Alias used by ResumeController — delegates to getScore(). */
    public int getMatchScore()                  { return score; }

    public String getFeedback()                 { return feedback; }
    public void setFeedback(String feedback)    { this.feedback = feedback; }
}