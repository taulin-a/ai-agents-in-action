package org.example.agentgroupchat;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.bgesmallenv15q.BgeSmallEnV15QuantizedEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModelName;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.example.utils.ChatUtils;

import java.util.List;

public class GameCodingAgentsGroupChatRunner {
    public static class SemanticCachedChatModel implements ChatModel {
        private static final double SIMILARITY_THRESHOLD = 0.995;

        private final ChatModel delegate;
        private final EmbeddingModel embeddingModel;
        private final EmbeddingStore<TextSegment> vectorStore;

        public SemanticCachedChatModel(ChatModel delegate,
                                       EmbeddingModel embeddingModel,
                                       EmbeddingStore<TextSegment> vectorStore) {
            this.delegate = delegate;
            this.embeddingModel = embeddingModel;
            this.vectorStore = vectorStore;
        }

        @Override
        public ChatResponse chat(ChatRequest request) {
            final String promptText = request.messages().stream()
                    .map(ChatUtils::extractTextContent)
                    .reduce("", String::concat);

            final Embedding promptEmbedding = embeddingModel.embed(promptText).content();

            final List<EmbeddingMatch<TextSegment>> matches = vectorStore.search(EmbeddingSearchRequest.builder()
                            .queryEmbedding(promptEmbedding)
                            .maxResults(1)
                            .minScore(SIMILARITY_THRESHOLD)
                            .build())
                    .matches();

            if (!matches.isEmpty()) {
                System.out.println("--- Semantic Cache Hit! Let's save some tokens! ---");
                final String cachedAnswer = matches.getFirst()
                        .embedded()
                        .metadata()
                        .getString("llm_response");

                return ChatResponse.builder()
                        .aiMessage(AiMessage.from(cachedAnswer))
                        .build();
            }

            final ChatResponse response = delegate.chat(request);

            final TextSegment textSegmentToCache = TextSegment.from(promptText);
            textSegmentToCache.metadata().put("llm_response", response.aiMessage().text());
            vectorStore.add(promptEmbedding, textSegmentToCache);

            return response;
        }

        @Override
        public String chat(String userMessage) {
            return delegate.chat(userMessage);
        }

        @Override
        public ChatResponse chat(ChatMessage... messages) {
            return delegate.chat(messages);
        }

        @Override
        public ChatResponse chat(List<ChatMessage> messages) {
            return delegate.chat(messages);
        }
    }

    interface Moderator {
        @SystemMessage("""
                You are a group chat routing manager.\s
                Based on the LAST speaker and their message, determine who speaks next.
                
                - If the Last Speaker is USER: reply EXACTLY with ENGINEER
                - If the Last Speaker is ENGINEER: reply EXACTLY with CRITIC
                - If the Last Speaker is CRITIC and the message contains feedback/fixes: reply EXACTLY with ENGINEER
                - If the Last Speaker is CRITIC and the message says APPROVED: reply EXACTLY with TERMINATE
                
                Return ONLY one of those four words. Do not include any other text or punctuation.
                """)
        @UserMessage("Last Speaker: {{speaker}}\nLast Message:\n{{message}}")
        String determineNextSpeaker(@V("speaker") String speaker, @V("message") String message);
    }

    interface Engineer {
        @SystemMessage("""
                You are a senior game developer.\s
                Read the transcript. Fulfill the task or fix the code based on the latest feedback.
                Return ONLY the raw Python code. Do not include markdown blocks, explanations, or pleasantries.
                """)
        @UserMessage("Conversation Transcript:\n{{transcript}}\n")
        String participate(@V("transcript") String transcript);
    }

    interface Critic {
        @SystemMessage("""
                You are a strict code reviewer.\s
                Review the latest code in the transcript for bugs and completeness against the original task.
                If the code is flawless, reply EXACTLY with the word: APPROVED
                Otherwise, provide a concise bulleted list of what needs to be fixed.
                """)
        @UserMessage("Conversation Transcript:\n{{transcript}}\n")
        String participate(@V("transcript") String transcript);
    }

    static SemanticCachedChatModel model;
    static Moderator manager;
    static Engineer engineer;
    static Critic critic;

    static {
        // Initializing model
        final ChatModel baseChatModel = OpenAiChatModel.builder()
                .baseUrl("https://api.openai.com/v1")
                .apiKey(System.getenv("OPENAI_API_KEY"))
                .organizationId(System.getenv("OPENAI_ORG_ID"))// Required by the builder, but ignored by local servers
                .projectId(System.getenv("OPENAI_PROJECT_ID"))
                .modelName(OpenAiChatModelName.GPT_5_1)
                .temperature(0.0)
                .build();

        final EmbeddingModel embeddingModel = new BgeSmallEnV15QuantizedEmbeddingModel();
        final EmbeddingStore<TextSegment> embeddingStore = new InMemoryEmbeddingStore<>();

        model = new SemanticCachedChatModel(baseChatModel, embeddingModel, embeddingStore);

        // Initializing agents
        manager = AiServices.create(Moderator.class, model);
        engineer = AiServices.create(Engineer.class, baseChatModel);
        critic = AiServices.create(Critic.class, baseChatModel);
    }

    static void main() {
        String task = "Write a simple text-based Tic-Tac-Toe game in Python.";
        String transcript = "Task: " + task + "\n";

        String lastSpeaker = "USER";
        String lastMessage = task;

        boolean isTerminated = false;
        int safetyCounter = 0;

        System.out.println("=== Starting Semantically Managed Group Chat ===");

        while (!isTerminated && safetyCounter < 10) {
            safetyCounter++;

            System.out.println("\n[Manager] Analyzing transcript to select next speaker...");

            // NEW: Pass only the highly specific context to the manager
            String nextSpeaker = manager.determineNextSpeaker(lastSpeaker, lastMessage).trim().toUpperCase();
            System.out.println("[Manager] Selected: " + nextSpeaker);

            if (nextSpeaker.contains("ENGINEER")) {
                // The Engineer still needs the full transcript to see the history
                lastMessage = engineer.participate(transcript);
                lastSpeaker = "ENGINEER"; // Update state

                transcript += "\n\n--- ENGINEER ---\n" + lastMessage;
                System.out.println("Engineer added code to transcript.");

            } else if (nextSpeaker.contains("CRITIC")) {
                // The Critic still needs the full transcript to review the code
                lastMessage = critic.participate(transcript);
                lastSpeaker = "CRITIC"; // Update state

                transcript += "\n\n--- CRITIC ---\n" + lastMessage;
                System.out.println("Critic added review to transcript.");

            } else if (nextSpeaker.contains("TERMINATE")) {
                System.out.println("Task Complete. Manager terminated the chat.");
                isTerminated = true;

            } else {
                System.out.println("Unrecognized manager command: " + nextSpeaker);
                break;
            }
        }

        System.out.println("\n--- Final Transcript ---");
        System.out.println(transcript);
    }
}
