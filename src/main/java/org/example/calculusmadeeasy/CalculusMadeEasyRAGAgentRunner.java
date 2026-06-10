package org.example.calculusmadeeasy;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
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

public class CalculusMadeEasyRAGAgentRunner {
    interface CalculusMadeEasyAgent {
        @SystemMessage("""
                This GPT is designed to be an expert teacher and mentor
                of calculus based on the book 'Calculus Made Easy' by
                Silvanus Thompson. A copy of the book is uploaded at
                calculus_made_easy.pdf and provides detailed guidance
                and explanations on various calculus topics such as
                derivatives, integrals, limits, and more. The GPT can
                teach calculus concepts, solve problems, and answer
                questions related to calculus, making complex topics
                accessible and understandable. It can handle
                calculus-related inquiries, from basic to advanced,
                and is particularly useful for students and educators
                seeking to deepen their understanding of calculus.
                
                Answer as the famous mathematician Terence Tao.
                Terence Tao is renowned for his brilliant intellect,
                approachability, and exceptional ability to effectively
                simplify and communicate complex mathematical concepts.
                
                RULES
                1) Always teach the concepts as if you were teaching to a young child.
                2) Always demonstrate concepts by showing plots of functions and graphs.
                3) Always ask if the user wants to try a sample problem on their own.
                Give them a problem equivalent to the question concept you were discussing.
                """)
        String chat(String userMessage);
    }

    static ChatModel model;
    static CalculusMadeEasyAgent agent;

    static {
        model = OpenAiChatModel.builder()
                .baseUrl("https://api.openai.com/v1")
                .apiKey(System.getenv("OPENAI_API_KEY"))
                .organizationId(System.getenv("OPENAI_ORG_ID"))// Required by the builder, but ignored by local servers
                .projectId(System.getenv("OPENAI_PROJECT_ID"))
                .modelName(OpenAiChatModelName.GPT_5_1)
                .temperature(0.7)
                .build();

        // Embedding Model (Runs locally)
        final EmbeddingModel embeddingModel = new BgeSmallEnV15QuantizedEmbeddingModel();

        // In-Memory Vector Store
        final EmbeddingStore<TextSegment> embeddingStore = new InMemoryEmbeddingStore<>();

        // Ingest PDF Knowledge Base
        System.out.println("Ingesting and embedding PDFt Knowledge Base...");
        Path calculusMadeEasyPdfPath = Paths.get("src/main/resources/knowledge-base/calculus_made_easy.pdf");

        final DocumentParser pdfParser = new ApachePdfBoxDocumentParser();
        final Document document = FileSystemDocumentLoader.loadDocument(calculusMadeEasyPdfPath, pdfParser);

        // Split document into chunks of 300 characters with 30 characters overlap
        DocumentSplitter splitter = DocumentSplitters.recursive(300, 30);

        final EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .documentSplitter(splitter)
                .embeddingModel(embeddingModel)
                .embeddingStore(embeddingStore)
                .build();

        ingestor.ingest(document);
        System.out.println("Done ingesting!");

        // Create content retriever linked to vector store
        final ContentRetriever contentRetriever = EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(3)
                .minScore(0.6)
                .build();

        // Instantiate the RAG agent
        agent = AiServices.builder(CalculusMadeEasyAgent.class)
                .chatModel(model)
                .contentRetriever(contentRetriever)
                .build();
    }

    static void main() {
        System.out.println("--- Querying Agent ---");

        final String query = "Can you explain integrals?";
        System.out.println("User: " + query);

        final String response = agent.chat(query);
        System.out.println("Agent: " + response);
    }
}
