package org.example.agentgroupchat;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModelName;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

public class GameCodingAgentsNestedChatRunner {
    interface Engineer {
        @SystemMessage("""
                You are a senior game developer.\s
                Your goal is to write the Python code requested by the user.\s
                If you receive critique from the reviewer, you MUST update the code to fix the issues.
                Return ONLY the raw Python code. Do not include markdown blocks, explanations, or pleasantries.
                """)
        @UserMessage("Task: {{task}}\n\nReviewer Feedback: {{feedback}}")
        String writeCode(@V("task") String task, @V("feedback") String feedback);
    }

    interface Critic {
        @SystemMessage("""
                You are a strict, uncompromising code reviewer.\s
                Review the provided code for bugs, logic errors, and completeness against the original task.
                If the code is flawless and ready for production, reply EXACTLY with the word: APPROVED
                Otherwise, provide a concise, detailed bulleted list of what needs to be fixed.
                """)
        @UserMessage("Original Task: {{task}}\n\nCode to review;\n{{code}}")
        String reviewCode(@V("task") String task, @V("code") String code);
    }

    static ChatModel model;

    static {
        model = OpenAiChatModel.builder()
                .baseUrl("https://api.openai.com/v1")
                .apiKey(System.getenv("OPENAI_API_KEY"))
                .organizationId(System.getenv("OPENAI_ORG_ID"))// Required by the builder, but ignored by local servers
                .projectId(System.getenv("OPENAI_PROJECT_ID"))
                .modelName(OpenAiChatModelName.GPT_5_1)
                .temperature(0.7)
                .build();
    }

    static void main() {
        Engineer engineer = AiServices.create(Engineer.class, model);
        Critic critic = AiServices.create(Critic.class, model);

        String task = "Write a simple text-based Tic-Tac-Toe game in Python.";
        String feedback = "None. This is your first attempt. Please generate the code.";
        String code;

        int maxIterations = 5;
        boolean isApproved = false;

        System.out.println("--- Starting Multi-Agent Group Chat ---");
        System.out.println("Task: " + task + "\n");

        for (int i = 1; i <= maxIterations; i++) {
            System.out.printf("--- Iteration %d ---\n", i);

            code = engineer.writeCode(task, feedback);
            System.out.printf("\nEngineer Output:\n%s\n", code);

            System.out.println("Critic is reviewing the code...");

            final String critique = critic.reviewCode(task, code);
            System.out.printf("\nCritic Output:\n%s\n", critique);

            if (critique.trim().equalsIgnoreCase("APPROVED")) {
                isApproved = true;
                System.out.println("SUCCESS: The code was approved by the Critic!");
                break;
            } else {
                feedback = critique;
                System.out.println("Feed back sent to the Engineer. Restarting the loop...");
            }
        }

        if (!isApproved) {
            System.out.println("FAILED: Maximum iterations reached without Critic approval.");
        }
    }
}
