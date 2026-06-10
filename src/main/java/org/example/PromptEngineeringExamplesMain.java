package org.example;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.stream.Stream;

import static java.util.Objects.isNull;
import static org.example.utils.ChatUtils.convertChatMessagesToSerializableObject;
import static org.example.utils.ChatUtils.getObjectAsJsonStr;

public class PromptEngineeringExamplesMain {
    static final ObjectMapper mapper;
    static ChatModel model;

    static {
        mapper = new ObjectMapper();
        model = OpenAiChatModel.builder()
                .baseUrl("http://localhost:1234/v1")
                .apiKey("not-needed")
                .modelName("local-model")
                .temperature(0.7)
                .build();
    }

    static void main() {
        final Path promptsDir = new File("src/main/resources/prompts/").toPath();
        if (!Files.exists(promptsDir)) {
            System.out.println("Could not find the 'prompts' directory. Please create it and add your prompt files.");
            return;
        }

        try (Stream<Path> paths = Files.list(promptsDir)) {
            List<Path> promptFiles = paths
                    .filter(Files::isRegularFile)
                    .toList();

            if (promptFiles.isEmpty()) {
                System.out.println("No prompt files found in the directory.");
                return;
            }

            while (true) {
                System.out.println("--- Prompt Engineering Interactive Menu ---");
                for (int i = 0; i < promptFiles.size(); i++) {
                    System.out.println((i + 1) + ". " + promptFiles.get(i).getFileName());
                }

                Scanner scanner = new Scanner(System.in);
                System.out.print("\nSelect a prompt file by number to execute: ");

                if (!scanner.hasNextInt()) {
                    System.out.println("Invalid input. Please enter a number.");
                    return;
                }

                int choice = scanner.nextInt();

                if (choice < 1 || choice > promptFiles.size()) {
                    System.out.println("Invalid selection. Exiting.");
                    break;
                }

                final Path selectedFile = promptFiles.get(choice - 1);
                final List<List<ChatMessage>> parsedChatScenarios = parseListOfMapListToChat(
                        parseJSONLinesFile(selectedFile)
                );
                for (int i = 0; i < parsedChatScenarios.size(); i++) {
                    final List<ChatMessage> messages = new ArrayList<>(parsedChatScenarios.get(i));
                    final ChatResponse response = model.chat(messages);
                    messages.add(response.aiMessage());

                    System.out.printf("--- Example file: %s - Scenario: #%d ---\n", selectedFile.toString(), i + 1);
                    System.out.println(getObjectAsJsonStr(convertChatMessagesToSerializableObject(messages))
                            .orElse("Failed to serialize chat!"));
                }
            }
        } catch (IOException e) {
            System.err.println("Filesystem error reading prompt files: " + e.getMessage());
        } finally {
            System.out.println("Exiting the program...");
        }
    }

    private static List<List<Map<String, String>>> parseJSONLinesFile(final Path jsonlFilePath) {
        try (BufferedReader reader = new BufferedReader(new FileReader(jsonlFilePath.toFile()))) {
            final List<List<Map<String, String>>> composedListOfInputs = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue; // skip empty lines

                List<Map<String, String>> chatInputsList = mapper.readValue(line, new TypeReference<>() {});
                composedListOfInputs.add(chatInputsList);
            }

            return composedListOfInputs;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to read file " + jsonlFilePath.toString());
        }
    }

    private static List<List<ChatMessage>> parseListOfMapListToChat(final List<List<Map<String, String>>> genericMapList) {
        return genericMapList.stream()
                .map(PromptEngineeringExamplesMain::parseMapListToChat)
                .toList();
    }

    private static List<ChatMessage> parseMapListToChat(final List<Map<String, String>> mapList) {
        return mapList.stream()
                .map(PromptEngineeringExamplesMain::parseMapToChat)
                .toList();
    }

    private static ChatMessage parseMapToChat(final Map<String, String> map) {
        final String chatRole = map.get("role");

        if (isNull(chatRole) || chatRole.isBlank()) {
            throw new IllegalArgumentException("Malformed chat object with no role property!");
        }

        return switch (chatRole) {
            case "system" -> parseSystemMessage(map);
            case "user" -> parseUserMessage(map);
            default -> throw new IllegalArgumentException("Illegal chat type: " + chatRole);
        };
    }

    private static SystemMessage parseSystemMessage(final Map<String, String> systemChatMap) {
        return SystemMessage.from(extractContentFromChatMap(systemChatMap));
    }

    private static UserMessage parseUserMessage(final Map<String, String> userChatMap) {
        return UserMessage.userMessage(extractContentFromChatMap(userChatMap));
    }

    private static String extractContentFromChatMap(final Map<String, String> chatMap) {
        final String content = chatMap.get("content");

        if (isNull(content) || content.isBlank()) {
            throw new IllegalArgumentException("Malformed chat object with no content property");
        }

        return content;
    }
}
