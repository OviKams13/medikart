package com.medikart.common.migration.changes;

import static com.medikart.common.migration.changes.MigrationSupport.dropCollectionIfEmpty;
import static com.medikart.common.migration.changes.MigrationSupport.dropIndexes;
import static com.medikart.common.migration.changes.MigrationSupport.ensureCollection;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.flamingock.api.annotations.Apply;
import io.flamingock.api.annotations.Change;
import io.flamingock.api.annotations.Rollback;
import io.flamingock.api.annotations.TargetSystem;
import java.util.List;

/**
 * Batch 2, find a doctor (plan 6.3, ERD §3 E7, §6): the {@code doctors} collection, without
 * schedules (batch 3), with the unique index {@code {userId: 1}} that enforces the 1:1 relation
 * with the account (R1). The search indexes come with the catalog indexes (6.4).
 *
 * <p>Not transactional (DDL) and idempotent. Rollback removes the index and drops the collection
 * only if it is empty. Never edit this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "doctors-collection", author = "medikart", transactional = false)
public class _0005__DoctorsCollection {

    static final String COLLECTION = "doctors";
    static final String USER_ID_INDEX = "userId_unique";

    @Apply
    public void apply(MongoDatabase database) {
        ensureCollection(database, COLLECTION);
        database.getCollection(COLLECTION)
                .createIndex(
                        Indexes.ascending("userId"),
                        new IndexOptions().name(USER_ID_INDEX).unique(true));
    }

    @Rollback
    public void rollback(MongoDatabase database) {
        dropIndexes(database, COLLECTION, List.of(USER_ID_INDEX));
        dropCollectionIfEmpty(database, COLLECTION);
    }
}
