package com.hcms.fs.ms.data.file;

import java.util.List;

/** A file that cannot be loaded, with everything that is wrong with it. */
public class BadFileException extends RuntimeException {

    private final List<String> problems;

    public BadFileException(List<String> problems) {
        super(String.join(". ", problems));
        this.problems = List.copyOf(problems);
    }

    public BadFileException(String problem) {
        this(List.of(problem));
    }

    public List<String> problems() {
        return problems;
    }
}
