package com.hcms.fs.ms.rag.config;

import com.hcms.fs.ms.rag.RateLimiter;
import com.hcms.fs.ms.rag.ask.AnswerService;
import com.hcms.fs.ms.rag.evals.EvalService;
import com.hcms.fs.ms.rag.evals.EvalStore;
import com.hcms.fs.ms.rag.ingest.IngestService;
import com.hcms.fs.ms.rag.ingest.KnowledgeBase;
import com.hcms.fs.ms.rag.ingest.SourceStore;
import com.hcms.fs.ms.rag.privacy.PeopleClient;
import com.hcms.fs.ms.rag.privacy.PrivacyReviewer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration
public class RagConfig {

    /** One job at a time, so that checks and evals do not slow down the answers too much. */
    @Bean(destroyMethod = "shutdownNow")
    public ExecutorService background() {
        return Executors.newSingleThreadExecutor();
    }

    @Bean
    public PeopleClient peopleClient(
            @Value("${hospital.doctor-url}") String doctorUrl, @Value("${hospital.patient-url}") String patientUrl) {
        return new PeopleClient(doctorUrl, patientUrl);
    }

    @Bean
    public SourceStore sourceStore(JdbcClient jdbc) {
        return new SourceStore(jdbc);
    }

    @Bean
    public KnowledgeBase knowledgeBase(VectorStore vectors, JdbcClient jdbc) {
        return new KnowledgeBase(vectors, jdbc);
    }

    @Bean
    public IngestService ingestService(
            SourceStore sources, KnowledgeBase knowledge, PeopleClient people, ChatClient.Builder client,
            ExecutorService background) {
        return new IngestService(sources, knowledge, people, new PrivacyReviewer(client), background);
    }

    @Bean
    public AnswerService answerService(
            ChatClient.Builder client, VectorStore vectors, @Value("${rag.min-similarity}") double minSimilarity) {
        return new AnswerService(client, vectors, minSimilarity);
    }

    @Bean
    public EvalService evalService(
            SourceStore sources, JdbcClient jdbc, AnswerService answers, KnowledgeBase knowledge,
            PeopleClient people, ExecutorService background) {
        return new EvalService(new EvalStore(jdbc), sources, answers, knowledge, people, background);
    }

    @Bean
    public RateLimiter rateLimiter() {
        return new RateLimiter(10, 200);
    }
}
