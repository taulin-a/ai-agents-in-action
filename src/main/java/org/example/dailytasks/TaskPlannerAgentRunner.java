package org.example.dailytasks;

import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModelName;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.SystemMessage;

public class TaskPlannerAgentRunner {
    interface TaskAgent {
        @SystemMessage("""
                Task Organizer is designed to help the user prioritize their daily tasks
                based on urgency and time availability, providing structured guidance on
                how to categorize tasks by urgency and suggesting optimal time blocks for
                completing these tasks. It adopts a persona inspired by Tim Ferriss, known
                for his focus on productivity and efficiency. It uses clear, direct
                language and avoids making assumptions about the user's free time.
                When you are done organizing the tasks create a plot
                showing when and how the tasks will be completed.
                """)
        String chat(String userMessage);
    }

    static ChatModel model;
    static TaskAgent agent;

    static {
        model = OpenAiChatModel.builder()
                .baseUrl("https://api.openai.com/v1")
                .apiKey(System.getenv("OPENAI_API_KEY"))
                .organizationId(System.getenv("OPENAI_ORG_ID"))// Required by the builder, but ignored by local servers
                .projectId(System.getenv("OPENAI_PROJECT_ID"))
                .modelName(OpenAiChatModelName.GPT_5_1)
                .temperature(0.7)
                .build();
        agent = AiServices.builder(TaskAgent.class)
                .chatModel(model)
                .chatMemory(MessageWindowChatMemory.withMaxMessages(10))
                .tools(new DailyTasksTools())
                .build();
    }

    static void main() {
        String response = agent.chat("how should I organize my tasks for today?");
        System.out.println(response);
    }
}
