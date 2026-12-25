package com.hcms.fs.ms.rag.ask;

import com.hcms.fs.ms.rag.privacy.PersonalDataFilter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.postretrieval.document.DocumentPostProcessor;

/** Refines what the search found before the AI reads it. None of these steps ask the AI, so they are fast. */
final class PostRetrieval {

    private static final double SEARCH_WEIGHT = 0.7;
    private static final double SAME_TEXT = 0.8;
    private static final int MOST_PARTS = 5;
    private static final int MOST_CHARACTERS = 7000;
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}\\p{N}]{4,}");

    private PostRetrieval() {
    }

    static List<DocumentPostProcessor> steps() {
        return List.of(
                PostRetrieval::rank,
                (query, documents) -> removeRepeats(documents),
                (query, documents) -> keepWithinLimits(documents),
                (query, documents) -> putBestAtEnds(documents),
                (query, documents) -> hidePersonalData(documents));
    }

    /** Best first. Text that also uses the words of the question moves up. */
    static List<Document> rank(Query query, List<Document> documents) {
        Set<String> asked = words(query.text());
        return documents.stream()
                .sorted(Comparator.comparingDouble((Document d) -> score(d, asked)).reversed())
                .toList();
    }

    /** Drops text that says nearly the same as a better one. */
    static List<Document> removeRepeats(List<Document> documents) {
        List<Document> kept = new ArrayList<>();
        for (Document document : documents) {
            Set<String> words = words(document.getText());
            if (kept.stream().noneMatch(k -> overlap(words(k.getText()), words) > SAME_TEXT)) {
                kept.add(document);
            }
        }
        return kept;
    }

    /** Keeps the best ones that fit, so that the AI is not given more than it can use. */
    static List<Document> keepWithinLimits(List<Document> documents) {
        List<Document> kept = new ArrayList<>();
        int length = 0;
        for (Document document : documents) {
            length += document.getText().length();
            if (kept.size() == MOST_PARTS || (length > MOST_CHARACTERS && !kept.isEmpty())) {
                break;
            }
            kept.add(document);
        }
        return kept;
    }

    /** AI models overlook what is in the middle, so the least useful text goes there: 1, 3, 5, 4, 2. */
    static List<Document> putBestAtEnds(List<Document> documents) {
        List<Document> start = new ArrayList<>();
        LinkedList<Document> end = new LinkedList<>();
        for (int i = 0; i < documents.size(); i++) {
            if (i % 2 == 0) {
                start.add(documents.get(i));
            } else {
                end.addFirst(documents.get(i));
            }
        }
        start.addAll(end);
        return start;
    }

    /** Stored text has no personal details. This is a second lock, in case someone adds text another way. */
    static List<Document> hidePersonalData(List<Document> documents) {
        var filter = new PersonalDataFilter();
        return documents.stream()
                .map(d -> d.mutate().text(filter.clean(d.getText()).text()).build())
                .toList();
    }

    private static double score(Document document, Set<String> asked) {
        double search = document.getScore() == null ? 0 : document.getScore();
        if (asked.isEmpty()) {
            return search;
        }
        Set<String> words = words(document.getText());
        double shared = (double) asked.stream().filter(words::contains).count() / asked.size();
        return SEARCH_WEIGHT * search + (1 - SEARCH_WEIGHT) * shared;
    }

    /** The share of words that are in both, from 0 to 1. */
    private static double overlap(Set<String> a, Set<String> b) {
        Set<String> both = new HashSet<>(a);
        both.retainAll(b);
        int all = a.size() + b.size() - both.size();
        return all == 0 ? 1 : (double) both.size() / all;
    }

    private static Set<String> words(String text) {
        return WORD.matcher(text.toLowerCase()).results().map(m -> m.group()).collect(Collectors.toSet());
    }
}
