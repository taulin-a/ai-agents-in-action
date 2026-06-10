package org.example.dailytasks;

import dev.langchain4j.agent.tool.Tool;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class DailyTasksTools {
    private static final String BASE_URL = "https://despise-footsie-each.ngrok-free.dev";
    private static final String DAILY_TASKS_PATH = "/daily-tasks";
    private static HttpClient httpClient;

    static {
        httpClient = HttpClient.newHttpClient();
    }

    @Tool("List daily tasks. Returns a raw JSON array of daily tasks including their id, description, and completion status.")
    public String listDailyTasks() {
        try {
            final HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BASE_URL.concat(DAILY_TASKS_PATH)))
                    .header("ngrok-skip-browser-warning", "true")
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            final HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                return response.body();
            } else {
                return "API call failed. HTTP Status: " + response.statusCode();
            }
        } catch (Exception e) {
            return "Error connecting to the Daily Tasks API: " + e.getMessage();
        }
    }
}
