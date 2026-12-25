package com.hcms.fs.ms.pharmacy.store;

import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

import com.hcms.fs.ms.pharmacy.AppException;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.springframework.data.mongodb.core.MongoTemplate;

public class MongoStore<T extends Entity<T>> implements Store<T> {

    private static final int MOST_ATTEMPTS = 20;

    private final MongoTemplate mongo;
    private final Class<T> type;

    public MongoStore(MongoTemplate mongo, Class<T> type) {
        this.mongo = mongo;
        this.type = type;
    }

    @Override
    public void insert(T item) {
        mongo.insert(item);
    }

    @Override
    public Optional<T> findById(String id) {
        return Optional.ofNullable(mongo.findById(id, type));
    }

    @Override
    public List<T> findAll() {
        return mongo.findAll(type);
    }

    @Override
    public List<T> findBy(String field, String value) {
        return mongo.find(query(where(field).is(value)), type);
    }

    @Override
    public T update(String id, UnaryOperator<T> change) {
        for (int i = 0; i < MOST_ATTEMPTS; i++) {
            T current = findById(id).orElseThrow(() -> AppException.notFound(type.getSimpleName()));
            T changed = change.apply(current).withVersion(current.version() + 1);
            // Finds nothing if the version has moved on, which means that someone else saved first.
            var unchanged = query(where("_id").is(id).and("version").is(current.version()));
            if (mongo.findAndReplace(unchanged, changed) != null) {
                return changed;
            }
        }
        throw AppException.conflict("Many people are changing this at once. Try again.");
    }
}
