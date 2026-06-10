package org.example;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;

import java.util.ArrayList;
import java.util.List;

import static org.example.utils.ChatUtils.convertChatMessagesToSerializableObject;
import static org.example.utils.ChatUtils.getObjectAsJsonStr;

public class LocalServerDemoMain {
    static final ChatModel model;
    static final List<ChatMessage> messages;
    static Boolean isAssistantInitialized = Boolean.FALSE;

    static {
        // OpenAiChatModel natively supports pointing to local OpenAI-compatible servers
        model = OpenAiChatModel.builder()
                .baseUrl("http://localhost:1234/v1")
                .apiKey("not-needed") // Required by the builder, but ignored by local servers
                .modelName("local-model")
                .temperature(0.7)
                .build();

        messages = new ArrayList<>();
    }

    static void main() {
        System.out.println(askChatGPT("Introduce yourself."));

        System.out.println("-------Chat History-------");
        System.out.println(getObjectAsJsonStr(convertChatMessagesToSerializableObject(messages)).orElse("Couldn't print chat history."));
    }

    private static String askChatGPT(final String userMessage) {
        // 1. Inject System Context on first run
        if (!isAssistantInitialized) {
            messages.add(SystemMessage.from("Always answer in rhymes."));
            isAssistantInitialized = Boolean.TRUE;
        }

        // 2. Append User Message
        messages.add(UserMessage.from(userMessage));

        // 3. Execute Chat Request
        // We pass the entire list of messages to maintain conversational state
        ChatResponse response = model.chat(messages);

        System.out.println("-------Chat Response-------");

        // 4. Extract and append AI Response
        AiMessage aiMessage = response.aiMessage();
        String assistantReplyMessage = aiMessage.text();

        messages.add(aiMessage);

        return assistantReplyMessage;
    }
}