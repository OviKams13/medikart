package com.medikart.common.migration.changes;

import static com.medikart.common.migration.changes.MigrationSupport.dropCollectionIfEmpty;
import static com.medikart.common.migration.changes.MigrationSupport.ensureCollection;

import com.mongodb.client.MongoDatabase;
import io.flamingock.api.annotations.Apply;
import io.flamingock.api.annotations.Change;
import io.flamingock.api.annotations.Rollback;
import io.flamingock.api.annotations.TargetSystem;

/**
 * Batch 2, find a doctor (plan 6.2, ERD §3 E6): the {@code clinics} collection. The ERD gives it
 * one index, {@code {name: 1}}, created with the catalog indexes (6.4).
 *
 * <p>Not transactional (DDL) and idempotent. Rollback drops the collection only if it is empty.
 * Never edit this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "clinics-collection", author = "medikart", transactional = false)
public class _0004__ClinicsCollection {

    static final String COLLECTION = "clinics";

    @Apply
    public void apply(MongoDatabase database) {
        ensureCollection(database, COLLECTION);
    }

    @Rollback
    public void rollback(MongoDatabase database) {
        dropCollectionIfEmpty(database, COLLECTION);
    }
}
