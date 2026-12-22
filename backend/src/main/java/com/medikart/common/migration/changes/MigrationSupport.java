package com.medikart.common.migration.changes;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.bson.Document;

/**
 * Small helpers shared by the migrations after {@code _0002} (an applied migration is never
 * edited, so {@code _0002} keeps its own copy). Not a migration: it carries no {@code @Change}.
 */
final class MigrationSupport {

    private MigrationSupport() {}

    static boolean collectionExists(MongoDatabase database, String name) {
        return database.listCollectionNames().into(new ArrayList<>()).contains(name);
    }

    /** Creates the collection unless it is already there (a migration can be run twice). */
    static void ensureCollection(MongoDatabase database, String name) {
        if (!collectionExists(database, name)) {
            database.createCollection(name);
        }
    }

    /** Drops the named indexes that exist; the collection and its documents are kept. */
    static void dropIndexes(MongoDatabase database, String collection, Collection<String> names) {
        if (!collectionExists(database, collection)) {
            return;
        }
        MongoCollection<Document> target = database.getCollection(collection);
        List<String> existing =
                target.listIndexes().map(index -> index.getString("name")).into(new ArrayList<>());
        for (String name : names) {
            if (existing.contains(name)) {
                target.dropIndex(name);
            }
        }
    }

    /** Drops the collection only while it is empty: a rollback never deletes data. */
    static void dropCollectionIfEmpty(MongoDatabase database, String name) {
        if (collectionExists(database, name) && database.getCollection(name).countDocuments() == 0) {
            database.getCollection(name).drop();
        }
    }
}
