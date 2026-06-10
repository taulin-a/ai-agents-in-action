package org.example.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class ChatUtils {
    static ObjectMapper mapper;

    static {
        mapper = new ObjectMapper()
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    private ChatUtils() {

    }

    public static List<Map<String, String>> convertChatMessagesToSerializableObject(final List<ChatMessage> messages) {
        return messages.stream()
                .map(msg -> Map.of(
                        "role", msg.type().name().toLowerCase(), // "system", "user", "ai"
                        "content", extractTextContent(msg)
                ))
                .collect(Collectors.toList());
    }

    public static String extractTextContent(ChatMessage msg) {
        if (msg instanceof SystemMessage sm) {
            return sm.text();
        } else if (msg instanceof AiMessage am) {
            return am.text();
        } else if (msg instanceof UserMessage um) {
            // Safely extracts text. In production with multimodal agents,
            // you would also check um.contents() for ImageContent, etc.
            return um.singleText();
        }
        return "[Non-text message content]";
    }

    public static Optional<String> getObjectAsJsonStr(final Object obj) {
        try {
            return Optional.of(mapper.writeValueAsString(obj));
        } catch (Exception e) {
            System.out.println(e.getMessage());
            return Optional.empty();
        }
    }
}
