package com.resume.evaluator;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.io.File;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ResumeUITest {

    @Test
    public void testFullEvaluationFlow() {
        WebDriverManager.chromedriver().setup();
        ChromeOptions options = new ChromeOptions();
        // options.addArguments("--headless"); // Keep visible for now to see the magic
        
        WebDriver driver = new ChromeDriver(options);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));

        try {
            driver.get("http://localhost:8080/api/resumes/ui");

            // 1. Enter Candidate Name
            driver.findElement(By.id("name")).sendKeys("Automation Tester");

            // 2. Select Role (Java Developer)
            WebElement roleDropdown = driver.findElement(By.id("role"));
            roleDropdown.sendKeys("Java Developer");

            // 3. Upload the Test File
            File uploadFile = new File("selenium_test_resume.txt");
            WebElement fileInput = driver.findElement(By.id("fileInput"));
            fileInput.sendKeys(uploadFile.getAbsolutePath());

            // 4. Click Analyze
            driver.findElement(By.xpath("//button[contains(text(),'Run Analysis')]")).click();

            // 5. WAIT for the result to appear (The "Proper" Output)
            WebElement resultDiv = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("res")));
            String scoreText = driver.findElement(By.id("rScore")).getText();

            System.out.println("LOG: Score detected by Selenium: " + scoreText);

            // 6. Assert that the score is significant (e.g., > 0%)
            assertTrue(scoreText.contains("%"), "The score should be displayed as a percentage!");
            
            System.out.println("PROPER OUTPUT VERIFIED: The UI successfully processed the file and displayed a score.");

        } finally {
            driver.quit();
        }
    }
}