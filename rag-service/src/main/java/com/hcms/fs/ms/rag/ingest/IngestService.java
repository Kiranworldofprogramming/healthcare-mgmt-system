package com.hcms.fs.ms.rag.ingest;

import com.hcms.fs.ms.rag.AppException;
import com.hcms.fs.ms.rag.Caller;
import com.hcms.fs.ms.rag.Check;
import com.hcms.fs.ms.rag.ingest.Source.Status;
import com.hcms.fs.ms.rag.privacy.PeopleClient;
import com.hcms.fs.ms.rag.privacy.PersonalData;
import com.hcms.fs.ms.rag.privacy.PersonalDataFilter;
import com.hcms.fs.ms.rag.privacy.PrivacyReviewer;
import com.hcms.fs.ms.rag.privacy.PrivacyReviewer.Review;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TextSplitter;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;

/**
 * Checks documents and stores the safe ones. The steps are in order of risk: nothing reaches the AI before
 * the rules have removed what they can, and nothing is stored before every check has passed.
 */
public class IngestService {

    private static final Logger logger = LoggerFactory.getLogger(IngestService.class);
    private static final int LEAST_LETTERS = 200;
    private static final int REVIEW_SIZE = 3000;

    /** Stops the steps, with the reason in the last check. */
    private static class Refused extends RuntimeException {
    }

    private final SourceStore sources;
    private final KnowledgeBase knowledge;
    private final PeopleClient people;
    private final PrivacyReviewer reviewer;
    private final Executor background;
    private final TextSplitter splitter = TokenTextSplitter.builder()
            .withChunkSize(350).withChunkOverlap(50).withMinChunkSizeChars(300).withMinChunkLengthToEmbed(20).build();

    public IngestService(
            SourceStore sources, KnowledgeBase knowledge, PeopleClient people, PrivacyReviewer reviewer,
            Executor background) {
        this.sources = sources;
        this.knowledge = knowledge;
        this.people = people;
        this.reviewer = reviewer;
        this.background = background;
        sources.findAll().stream().filter(s -> s.status() == Status.CHECKING).forEach(this::giveUp);
    }

    public List<Source> list() {
        return sources.findAll();
    }

    /** Starts the checks and returns at once, because they can take minutes. */
    public Source upload(byte[] file, String title, Audience audience, Caller caller) {
        var filter = new PersonalDataFilter(people.findAll(caller.token()));
        if (!filter.clean(title).isClean()) {
            throw AppException.invalid("The title has a personal detail in it. Use a general title.");
        }
        List<Document> pages = FileReader.read(file);
        Source source = new Source(UUID.randomUUID().toString(), title.trim(), audience, Status.CHECKING, null, 0,
                List.of(), caller.username(), Instant.now());
        sources.save(source);
        background.execute(() -> process(source, pages, filter));
        return source;
    }

    public void delete(String id) {
        Source source = sources.findById(id).orElseThrow(() -> AppException.notFound("Document"));
        if (source.status() == Status.CHECKING) {
            throw AppException.conflict("This document is still being checked");
        }
        knowledge.remove(id);
        sources.delete(id);
    }

    private void process(Source source, List<Document> pages, PersonalDataFilter filter) {
        List<Check> checks = new ArrayList<>();
        try {
            checkReadable(pages, checks);
            List<Document> clean = removePersonalData(pages, filter, checks);
            clean = reviewWithAi(clean, filter, checks);

            String fingerprint = fingerprint(clean);
            check(checks, "Not a duplicate", !sources.isReady(fingerprint),
                    "The same text is already stored", "This text is new");

            List<Document> parts = splitter.apply(clean);
            // Looks at exactly what will be stored, in case an earlier step left something behind.
            long unsafe = parts.stream().filter(part -> !filter.clean(part.getText()).isClean()).count();
            check(checks, "Final privacy check", unsafe == 0 && !parts.isEmpty(),
                    "Personal details are still in " + unsafe + " parts",
                    "No personal details in any of the " + parts.size() + " parts");

            knowledge.add(source, parts);
            sources.save(source.finish(Status.READY, fingerprint, parts.size(), checks));
        } catch (Refused e) {
            sources.save(source.finish(Status.REFUSED, null, 0, checks));
        } catch (RuntimeException e) {
            // Only the kind of error: its message can repeat the document.
            logger.error("Checking document {} failed: {}", source.id(), e.getClass().getSimpleName());
            checks.add(new Check("Checks finished", false,
                    "The AI or the database did not answer. Delete this and upload it again."));
            sources.save(source.finish(Status.REFUSED, null, 0, checks));
        }
    }

    private static void checkReadable(List<Document> pages, List<Check> checks) {
        long letters = pages.stream().flatMapToInt(p -> p.getText().codePoints()).filter(Character::isLetter).count();
        check(checks, "Readable text", letters >= LEAST_LETTERS,
                "Too little text was found. Scanned pages are pictures, so run text recognition (OCR) on them first",
                pages.size() + (pages.size() == 1 ? " page" : " pages") + " of text");
    }

    private static List<Document> removePersonalData(
            List<Document> pages, PersonalDataFilter filter, List<Check> checks) {
        check(checks, "Not a patient's record", pages.stream()
                        .noneMatch(page -> PersonalDataFilter.looksLikePatientRecord(page.getText())),
                "This looks like one patient's record. Those must never be stored, even without the name",
                "General information");

        Map<PersonalData, Integer> total = new EnumMap<>(PersonalData.class);
        List<Document> clean = pages.stream().map(page -> {
            var result = filter.clean(page.getText());
            result.found().forEach((kind, count) -> total.merge(kind, count, Integer::sum));
            return withText(page, result.text());
        }).toList();
        String removed = total.entrySet().stream()
                .map(e -> e.getKey().label() + ": " + e.getValue()).collect(Collectors.joining(", "));
        checks.add(new Check("Personal details removed", true,
                removed.isEmpty() ? "The rules found none" : "Removed " + removed));
        return clean;
    }

    /** Removes what the AI finds, then asks again about the parts that changed. Anything still there refuses it. */
    private List<Document> reviewWithAi(List<Document> pages, PersonalDataFilter filter, List<Check> checks) {
        int removed = 0;
        List<Document> clean = new ArrayList<>();
        for (Document page : pages) {
            StringBuilder text = new StringBuilder();
            for (String piece : pieces(page.getText())) {
                Review review = reviewSafely(piece, checks);
                var first = PersonalDataFilter.removeSnippets(piece, review.personalDetails());
                if (!first.isClean()) {
                    removed += first.count();
                    Review again = reviewSafely(first.text(), checks);
                    check(checks, "AI privacy review",
                            PersonalDataFilter.removeSnippets(first.text(), again.personalDetails()).isClean(),
                            "The AI still found personal details after removing the first ones", null);
                }
                text.append(first.text());
            }
            clean.add(withText(page, filter.clean(text.toString()).text()));
        }
        checks.add(new Check("AI privacy review", true,
                removed == 0 ? "The AI found no more personal details" : "The AI removed " + removed + " more"));
        return clean;
    }

    private Review reviewSafely(String text, List<Check> checks) {
        Review review = reviewer.review(text);
        check(checks, "Not a patient's record", !review.aboutOnePatient(),
                "The AI says that this is about one particular patient", null);
        check(checks, "No hidden instructions", !review.givesOrdersToAi(),
                "The text tries to give orders to the AI", null);
        return review;
    }

    /** Cuts long text at line ends, so that the AI reads all of it carefully. */
    private static List<String> pieces(String text) {
        List<String> pieces = new ArrayList<>();
        StringBuilder piece = new StringBuilder();
        for (String line : text.splitWithDelimiters("\n", 0)) {
            if (piece.length() + line.length() > REVIEW_SIZE && !piece.isEmpty()) {
                pieces.add(piece.toString());
                piece.setLength(0);
            }
            piece.append(line);
        }
        pieces.add(piece.toString());
        // The AI has nothing to read in an empty piece, so it joins the one before.
        for (int i = pieces.size() - 1; i > 0; i--) {
            if (pieces.get(i).isBlank()) {
                pieces.set(i - 1, pieces.get(i - 1) + pieces.remove(i));
            }
        }
        return pieces.stream().filter(p -> !p.isBlank()).toList();
    }

    /** @param passedDetail null if a passed check is reported elsewhere */
    private static void check(
            List<Check> checks, String name, boolean passed, String failedDetail, String passedDetail) {
        if (!passed) {
            checks.removeIf(c -> c.name().equals(name));
            checks.add(new Check(name, false, failedDetail));
            throw new Refused();
        }
        if (passedDetail != null) {
            checks.add(new Check(name, true, passedDetail));
        }
    }

    /** The checks stopped when the service did, and the file was never kept. */
    private void giveUp(Source source) {
        knowledge.remove(source.id());
        sources.save(source.finish(Status.REFUSED, null, 0, List.of(new Check("Checks finished", false,
                "The service restarted during the checks. Delete this and upload it again."))));
    }

    private static Document withText(Document page, String text) {
        return new Document(text, page.getMetadata());
    }

    private static String fingerprint(List<Document> pages) {
        String text = pages.stream().map(Document::getText).collect(Collectors.joining())
                .toLowerCase().replaceAll("[^\\p{L}\\p{N}]+", "");
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
