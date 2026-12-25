package com.hcms.fs.ms.rag.ask;

import com.hcms.fs.ms.rag.Check;
import java.util.List;

/**
 * @param answered false if nothing reliable was found, and then the text says so
 * @param sources  the documents that the answer comes from
 * @param checks   the evals of the answer
 */
public record Answer(boolean answered, String text, List<Place> sources, List<Check> checks) {

    public record Place(String title, int page) {
    }
}
