package com.medikart.common.migration.changes;

import static org.assertj.core.api.Assertions.assertThat;

import com.medikart.TestcontainersConfiguration;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** The {@code users} collection and its indexes, exactly as in ERD §6 (plan 5.3), on a real MongoDB. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UsersCollectionMigrationTests {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void migrationIsAppliedOnceAndAudited() {
        List<Document> entries = mongoTemplate.find(
                Query.query(Criteria.where("changeId").is("users-collection")), Document.class, "flamingockAuditLog");

        assertThat(entries).extracting(entry -> entry.getString("state")).containsOnlyOnce("APPLIED");
    }

    @Test
    void createsTheUsersCollection() {
        assertThat(mongoTemplate.collectionExists("users")).isTrue();
    }

    @Test
    void createsExactlyTheIndexesOfTheErd() {
        Map<String, Document> indexes = indexesByName();

        assertThat(indexes.keySet())
                .containsExactlyInAnyOrder(
                        "_id_", "firebaseUid_unique", "phone_unique_if_present", "email_unique_if_present", "role");

        assertThat(indexes.get("firebaseUid_unique").get("key")).isEqualTo(new Document("firebaseUid", 1));
        assertThat(indexes.get("firebaseUid_unique").getBoolean("unique")).isTrue();
        assertThat(indexes.get("firebaseUid_unique")).doesNotContainKey("partialFilterExpression");

        assertUniqueIfString(indexes.get("phone_unique_if_present"), "phone");
        assertUniqueIfString(indexes.get("email_unique_if_present"), "email");

        assertThat(indexes.get("role").get("key")).isEqualTo(new Document("role", 1));
        assertThat(indexes.get("role")).doesNotContainKey("unique");
    }

    @Test
    void runningTheChangeAgainChangesNothing() {
        Map<String, Document> before = indexesByName();

        new _0002__UsersCollection().apply(database());

        assertThat(indexesByName()).isEqualTo(before);
    }

    @Test
    void rollbackRemovesOnlyTheIndexesOfTheChange() {
        _0002__UsersCollection change = new _0002__UsersCollection();
        try {
            change.rollback(database());

            assertThat(mongoTemplate.collectionExists("users")).isTrue();
            assertThat(indexesByName().keySet()).containsExactly("_id_");
        } finally {
            change.apply(database()); // other tests share this database
        }
        assertThat(indexesByName()).hasSize(5);
    }

    private static void assertUniqueIfString(Document index, String field) {
        assertThat(index.get("key")).isEqualTo(new Document(field, 1));
        assertThat(index.getBoolean("unique")).isTrue();
        assertThat(index.get("partialFilterExpression"))
                .isEqualTo(new Document(field, new Document("$type", 2))); // 2 = BSON string
    }

    private MongoDatabase database() {
        return mongoTemplate.getDb();
    }

    private Map<String, Document> indexesByName() {
        MongoCollection<Document> users = database().getCollection("users");
        return users.listIndexes().into(new ArrayList<>()).stream()
                .collect(Collectors.toMap(index -> index.getString("name"), Function.identity()));
    }
}
