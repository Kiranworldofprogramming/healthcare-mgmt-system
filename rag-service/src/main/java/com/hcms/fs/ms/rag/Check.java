package com.hcms.fs.ms.rag;

/**
 * The result of one eval.
 *
 * @param detail never contains the text that was checked, only what was found or how much
 */
public record Check(String name, boolean passed, String detail) {
}
