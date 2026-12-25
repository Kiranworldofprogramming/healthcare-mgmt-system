package com.hcms.fs.ms.rag.privacy;

/** The kinds of personal detail that are removed. */
public enum PersonalData {
    EMAIL("email"),
    ONLINE_ID("online ID"),
    GOVERNMENT_ID("ID number"),
    BANK("bank detail"),
    RECORD_NUMBER("record number"),
    PHONE("phone number"),
    BIRTH_DATE("birth date"),
    ADDRESS("address"),
    NAME("name"),
    OTHER("personal detail");

    /** The end of every placeholder. */
    private static final String MARK = " removed]";

    private final String label;

    PersonalData(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Whether something was taken out of this text. */
    public static boolean isMissingFrom(String text) {
        return text.contains(MARK);
    }

    /** What is written in its place. */
    String placeholder() {
        return "[" + label + MARK;
    }
}
