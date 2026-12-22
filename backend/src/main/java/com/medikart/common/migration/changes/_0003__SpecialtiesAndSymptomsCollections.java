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
 * Batch 2, find a doctor (plan 6.1, ERD §3 E3 and E4, §6): the {@code specialties} and {@code
 * symptoms} collections, each with the unique index on its business key {@code code}. The other
 * symptoms index ({@code specialtyCodes}) comes with the catalog indexes (6.4).
 *
 * <p>Not transactional (DDL) and idempotent. Rollback removes the two indexes and drops a
 * collection only if it is empty. Never edit this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "specialties-and-symptoms-collections", author = "medikart", transactional = false)
public class _0003__SpecialtiesAndSymptomsCollections {

    static final String SPECIALTIES = "specialties";
    static final String SYMPTOMS = "symptoms";
    static final String CODE_INDEX = "code_unique";

    @Apply
    public void apply(MongoDatabase database) {
        for (String collection : List.of(SPECIALTIES, SYMPTOMS)) {
            ensureCollection(database, collection);
            database.getCollection(collection)
                    .createIndex(
                            Indexes.ascending("code"),
                            new IndexOptions().name(CODE_INDEX).unique(true));
        }
    }

    @Rollback
    public void rollback(MongoDatabase database) {
        for (String collection : List.of(SPECIALTIES, SYMPTOMS)) {
            dropIndexes(database, collection, List.of(CODE_INDEX));
            dropCollectionIfEmpty(database, collection);
        }
    }
}
