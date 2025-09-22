package main.java.com.example.webhookapp;

import org.springframework.boot.CommandLineRunner;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;
import java.util.Map;

@Component
public class StartupRunner implements CommandLineRunner {

    @Autowired
    private RestTemplate restTemplate;

    @Override
    public void run(String... args) throws Exception {
        System.out.println("Application started!");


        // Step 1: Generate webhook

        String url = "https://bfhldevapigw.healthrx.co.in/hiring/generateWebhook/JAVA";

        Map<String, String> requestBody = new HashMap<>();
        requestBody.put("name", "John Doe");
        requestBody.put("regNo", "REG12347"); // Change this to your regNo
        requestBody.put("email", "john@example.com");

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, String>> request = new HttpEntity<>(requestBody, headers);

        ResponseEntity<Map> response = restTemplate.postForEntity(url, request, Map.class);

        if (response.getStatusCode() != HttpStatus.OK) {
            System.out.println("Failed to generate webhook. Status: " + response.getStatusCode());
            return;
        }

        Map<String, Object> responseBody = response.getBody();
        String webhook = (String) responseBody.get("webhook");
        String accessToken = (String) responseBody.get("accessToken");

        System.out.println("Webhook URL: " + webhook);
        System.out.println("Access Token: " + accessToken);

     
        // Step 2: Determine question based on regNo

        String regNo = requestBody.get("regNo");
        int lastTwoDigits = Integer.parseInt(regNo.substring(regNo.length() - 2));
        String finalQuery;

        if (lastTwoDigits % 2 == 0) {

            finalQuery = """
                    SELECT 
                        e.EMP_ID,
                        e.FIRST_NAME,
                        e.LAST_NAME,
                        d.DEPARTMENT_NAME,
                        (
                            SELECT COUNT(*)
                            FROM EMPLOYEE e2
                            WHERE e2.DEPARTMENT = e.DEPARTMENT
                              AND e2.DOB > e.DOB
                        ) AS YOUNGER_EMPLOYEES_COUNT
                    FROM EMPLOYEE e
                    JOIN DEPARTMENT d ON e.DEPARTMENT = d.DEPARTMENT_ID
                    ORDER BY e.EMP_ID DESC;
                    """;
        } else {

            finalQuery = """
                    SELECT 
                        p.AMOUNT AS SALARY,
                        CONCAT(e.FIRST_NAME, ' ', e.LAST_NAME) AS NAME,
                        FLOOR(DATEDIFF(CURDATE(), e.DOB)/365) AS AGE,
                        d.DEPARTMENT_NAME
                    FROM PAYMENTS p
                    JOIN EMPLOYEE e ON p.EMP_ID = e.EMP_ID
                    JOIN DEPARTMENT d ON e.DEPARTMENT = d.DEPARTMENT_ID
                    WHERE EXTRACT(DAY FROM p.PAYMENT_TIME) != 1
                      AND p.AMOUNT = (
                          SELECT MAX(AMOUNT) 
                          FROM PAYMENTS 
                          WHERE EXTRACT(DAY FROM PAYMENT_TIME) != 1
                      );
                    """;
        }

     
        // Step 3: Send finalQuery to webhook

        HttpHeaders finalHeaders = new HttpHeaders();
        finalHeaders.setContentType(MediaType.APPLICATION_JSON);
        finalHeaders.setBearerAuth(accessToken); // JWT token

        Map<String, String> finalBody = new HashMap<>();
        finalBody.put("finalQuery", finalQuery);

        HttpEntity<Map<String, String>> finalRequest = new HttpEntity<>(finalBody, finalHeaders);

        ResponseEntity<String> finalResponse = restTemplate.postForEntity(webhook, finalRequest, String.class);

        System.out.println("Final submission response: " + finalResponse.getBody());
    }
}
