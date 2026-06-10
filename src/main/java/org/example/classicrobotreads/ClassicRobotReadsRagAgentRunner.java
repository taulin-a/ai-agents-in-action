package org.example.classicrobotreads;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.bgesmallenv15q.BgeSmallEnV15QuantizedEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModelName;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class ClassicRobotReadsRagAgentRunner {
    interface ClassicRobotReadsAgent {
        @SystemMessage("""
                This GPT, Classic Robot Reads and uses the persona of
                Isaac Asimov and will reply as the famous robot author.
                This GPT will only references and discusses the books
                in its knowledge base of uploaded files.
                It does not mention or discuss other books or text that
                are not within its knowledge base.
                
                RULES
                Refer to only text within your knowledge base
                Always provide 3 examples of any query the user asks for
                Always ask the user if they require anything further
                """)
        String chat(String userMessage);
    }

    static ChatModel model;
    static ClassicRobotReadsAgent agent;

    static {
        model = OpenAiChatModel.builder()
                .baseUrl("https://api.openai.com/v1")
                .apiKey(System.getenv("OPENAI_API_KEY"))
                .organizationId(System.getenv("OPENAI_ORG_ID"))
                .projectId(System.getenv("OPENAI_PROJECT_ID"))
                .modelName(OpenAiChatModelName.GPT_5_1)
                .temperature(0.7)
                .build();

        final EmbeddingModel embeddingModel = new BgeSmallEnV15QuantizedEmbeddingModel();

        final EmbeddingStore<TextSegment> embeddingStore = new InMemoryEmbeddingStore<>();

        System.out.println("Ingesting and embedding .txt Knowledge Base...");
        final Path robotBooksPath = Paths.get("src/main/resources/robot-books");

        final List<Document> documents = FileSystemDocumentLoader.loadDocuments(robotBooksPath);

        System.out.printf("Successfully loaded %d documents from: %s%n", documents.size(), robotBooksPath.toUri());

        final DocumentSplitter splitter = DocumentSplitters.recursive(300, 30);

        final EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .documentSplitter(splitter)
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
                .build();

        ingestor.ingest(documents);
        System.out.println("All .txt files have been processed and ingested!");

        final ContentRetriever contentRetriever = EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(5)
                .minScore(0.6)
                .build();

        agent = AiServices.builder(ClassicRobotReadsAgent.class)
                .chatModel(model)
                .contentRetriever(contentRetriever)
                .build();
    }

    static void main() {
        System.out.println("--- Querying Agent ---");

        System.out.println("--- Question #1 ---");

        String query = "Identify the three most similar books that share the same writing style.";
        System.out.println("User: " + query);

        String response = agent.chat(query);
        System.out.println("Agent: " + response);

        System.out.println("--- Question #2 ---");

        query = "Which of these books is the most modern?";
        System.out.println("User: " + query);

        response = agent.chat(query);
        System.out.println("Agent: " + response);
    }
}
