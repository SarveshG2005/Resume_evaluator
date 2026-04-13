package com.resume.evaluator;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;
import com.resume.evaluator.model.Resume;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class ResumeAutomationTest {

    @Test
    public void testResumeEvaluationLogic() {
        RestTemplate restTemplate = new RestTemplate();
        String url = "http://localhost:8080/api/resumes/evaluate";

        Resume testResume = new Resume();
        testResume.setCandidateName("Test Robot");
        testResume.setContent("Java, Docker, Jenkins");

        // The Robot sends the request
        Resume response = restTemplate.postForObject(url, testResume, Resume.class);

        // The Robot checks if the score is 60 (20 x 3 skills)
        System.out.println("Automation Test - Detected Score: " + response.getScore());
        assertEquals(60, response.getScore(), "The scoring logic is incorrect!");
    }
}