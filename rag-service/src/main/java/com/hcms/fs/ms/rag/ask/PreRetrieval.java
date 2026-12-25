package com.hcms.fs.ms.rag.ask;

import java.util.List;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.TranslationQueryTransformer;

/**
 * Turns a question into one that finds more. Only the search uses the result: the answer is still written
 * for the question as it was asked, in its own language.
 */
final class PreRetrieval {

    private static final PromptTemplate REWRITE = new PromptTemplate("""
            Rewrite this question so that a search in a {target} finds the right text. Keep its meaning. Fix
            spelling, write out short forms, and use the usual medical or hospital words for everyday ones.
            Reply with only the rewritten question.

            Question: {query}
            """);

    private PreRetrieval() {
    }

    static List<QueryTransformer> steps(ChatClient.Builder client) {
        QueryTransformer useConversation = CompressionQueryTransformer.builder().chatClientBuilder(client).build();
        QueryTransformer translate = TranslationQueryTransformer.builder()
                .chatClientBuilder(client).targetLanguage("English").build();
        QueryTransformer rewrite = RewriteQueryTransformer.builder()
                .chatClientBuilder(client).promptTemplate(REWRITE).targetSearchSystem("hospital's documents").build();
        // Each step asks the AI, which takes time, so the first two only run when they can help.
        return List.of(
                query -> isFollowUp(query) ? useConversation.transform(query) : query,
                query -> hasOtherLetters(query.text()) ? translate.transform(query) : query,
                rewrite);
    }

    /** The history always has the question itself, and our instructions, so it needs another message. */
    private static boolean isFollowUp(Query query) {
        return query.history().stream().filter(m -> m.getMessageType() == MessageType.USER).count() > 1;
    }

    private static boolean hasOtherLetters(String text) {
        return text.codePoints().anyMatch(c -> Character.isLetter(c) && c > 127);
    }
}
