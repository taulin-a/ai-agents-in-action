package org.example;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModelName;

import java.util.ArrayList;
import java.util.List;

import static org.example.utils.ChatUtils.convertChatMessagesToSerializableObject;
import static org.example.utils.ChatUtils.getObjectAsJsonStr;

public class OpenAIApiDemoMain {
    static ChatModel model;
    static List<ChatMessage> messages;
    static Boolean isAssistantInitialized = Boolean.FALSE;

    static {
        model = OpenAiChatModel.builder()
                .baseUrl("https://api.openai.com/v1")
                .apiKey(System.getenv("OPENAI_API_KEY"))
                .organizationId(System.getenv("OPENAI_ORG_ID"))// Required by the builder, but ignored by local servers
                .projectId(System.getenv("OPENAI_PROJECT_ID"))
                .modelName(OpenAiChatModelName.GPT_4_1)
                .temperature(0.7)
                .build();
        messages = new ArrayList<>();
    }

    static void main() {
        System.out.println(askChatGPT("What is the capital of Morocco?"));
        System.out.println(askChatGPT("What is the capital of Turkey?"));

        System.out.println("-------Chat History-------");
        System.out.println(getObjectAsJsonStr(convertChatMessagesToSerializableObject(messages)).orElse("Couldn't print chat history."));
    }

    private static String askChatGPT(final String userMessage) {
        if (!isAssistantInitialized) {
            messages.add(SystemMessage.from("You are a helpful assistant."));
            isAssistantInitialized = Boolean.TRUE;
        }

        messages.add(UserMessage.from(userMessage));

        final ChatResponse response = model.chat(messages);

        System.out.println("-------Chat Response-------");

        final AiMessage aiMessage = response.aiMessage();
        final String assistantReplyMessage = aiMessage.text();

        messages.add(aiMessage);

        return assistantReplyMessage;
    }
}
