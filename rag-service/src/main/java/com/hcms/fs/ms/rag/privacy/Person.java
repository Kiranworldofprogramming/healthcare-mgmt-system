package com.hcms.fs.ms.rag.privacy;

/** Someone in the hospital's records, whose details must not be stored. Either value can be null. */
public record Person(String name, String address) {
}
