package com.hcms.fs.ms.pharmacy.store;

import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;

public interface Store<T extends Entity<T>> {

    void insert(T item);

    Optional<T> findById(String id);

    List<T> findAll();

    List<T> findBy(String field, String value);

    /**
     * Changes one item safely when several people act at once. If someone else saved it in between, the
     * change is worked out again from the newest copy, so it may run more than once. If it throws, nothing
     * is saved.
     */
    T update(String id, UnaryOperator<T> change);
}
