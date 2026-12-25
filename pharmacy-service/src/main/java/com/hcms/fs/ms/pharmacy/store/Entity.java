package com.hcms.fs.ms.pharmacy.store;

/** Something that is saved. The version goes up with every change. See Store. */
public interface Entity<T> {

    String id();

    long version();

    T withVersion(long version);
}
