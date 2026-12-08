package com.medikart.common.migration.changes;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.flamingock.api.annotations.Apply;
import io.flamingock.api.annotations.Change;
import io.flamingock.api.annotations.Rollback;
import io.flamingock.api.annotations.TargetSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bson.BsonType;
import org.bson.Document;

/**
 * Batch 1, login (plan 5.3, ERD §3 E1 and §6): the {@code users} collection and its four indexes.
 *
 * <ul>
 *   <li>{@code firebaseUid_unique}: {@code {firebaseUid: 1}}, unique: resolves the token on every request;
 *   <li>{@code phone_unique_if_present}: {@code {phone: 1}}, unique, partial: one number = one account;
 *   <li>{@code email_unique_if_present}: {@code {email: 1}}, unique, partial: one email = one account;
 *   <li>{@code role}: {@code {role: 1}}: admin lists.
 * </ul>
 *
 * <p>"Partial" = only documents where the field holds a string. Accounts without phone (Google)
 * or without email (phone) never collide, even if a field is later set to {@code null} (account
 * deletion erases them).
 *
 * <p>Not transactional: creating a collection and its indexes is a DDL operation, which MongoDB
 * does not run reliably inside a multi-document transaction. The change is idempotent (an index
 * that already exists with the same definition is left as is), and {@link #rollback} removes the
 * four indexes if it fails half-way. Never edit this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "users-collection", author = "medikart", transactional = false)
public class _0002__UsersCollection {

    static final String COLLECTION = "users";
    static final String FIREBASE_UID_INDEX = "firebaseUid_unique";
    static final String PHONE_INDEX = "phone_unique_if_present";
    static final String EMAIL_INDEX = "email_unique_if_present";
    static final String ROLE_INDEX = "role";

    @Apply
    public void apply(MongoDatabase database) {
        if (!collectionExists(database)) {
            database.createCollection(COLLECTION);
        }
        database.getCollection(COLLECTION)
                .createIndexes(List.of(
                        new IndexModel(
                                Indexes.ascending("firebaseUid"),
                                new IndexOptions().name(FIREBASE_UID_INDEX).unique(true)),
                        new IndexModel(Indexes.ascending("phone"), uniqueIfString(PHONE_INDEX, "phone")),
                        new IndexModel(Indexes.ascending("email"), uniqueIfString(EMAIL_INDEX, "email")),
                        new IndexModel(Indexes.ascending("role"), new IndexOptions().name(ROLE_INDEX))));
    }

    /** Removes only what this change creates; the collection and its documents are kept. */
    @Rollback
    public void rollback(MongoDatabase database) {
        if (!collectionExists(database)) {
            return;
        }
        MongoCollection<Document> users = database.getCollection(COLLECTION);
        List<String> existing =
                users.listIndexes().map(index -> index.getString("name")).into(new ArrayList<>());
        for (String name : Set.of(FIREBASE_UID_INDEX, PHONE_INDEX, EMAIL_INDEX, ROLE_INDEX)) {
            if (existing.contains(name)) {
                users.dropIndex(name);
            }
        }
    }

    private static IndexOptions uniqueIfString(String name, String field) {
        return new IndexOptions().name(name).unique(true).partialFilterExpression(Filters.type(field, BsonType.STRING));
    }

    private static boolean collectionExists(MongoDatabase database) {
        return database.listCollectionNames().into(new ArrayList<>()).contains(COLLECTION);
    }
}
