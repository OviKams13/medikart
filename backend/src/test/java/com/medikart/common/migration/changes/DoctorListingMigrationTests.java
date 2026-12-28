package com.medikart.common.migration.changes;

import static org.assertj.core.api.Assertions.assertThat;

import com.medikart.TestcontainersConfiguration;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** {@code _0009}: {@code isListed} recomputed on whatever is stored (plan 7.4, ERD D1.6-06). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DoctorListingMigrationTests {

    private static final List<Document> ONE_RANGE =
            List.of(new Document("dayOfWeek", "MON").append("from", "09:00").append("to", "12:00"));

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    @AfterEach
    void clear() {
        mongoTemplate.getCollection("doctors").deleteMany(new Document());
    }

    @Test
    void isAppliedOnce() {
        assertThat(mongoTemplate.find(
                        Query.query(Criteria.where("changeId").is("doctor-listing-needs-schedule")),
                        Document.class,
                        "flamingockAuditLog"))
                .extracting(entry -> entry.getString("state"))
                .containsOnlyOnce("APPLIED");
    }

    @Test
    void listsOnlyVerifiedActiveDoctorsWithARange() {
        insert(1, true, true, ONE_RANGE, false); // should become listed
        insert(2, true, true, List.of(), true); // listed by the batch 2 rule
        insert(3, false, true, ONE_RANGE, true);
        insert(4, true, false, ONE_RANGE, true);
        insert(5, true, true, "not an array", true);
        mongoTemplate
                .getCollection("doctors")
                .insertOne(new Document("userId", 6).append("isListed", true)); // nothing at all

        new _0009__DoctorListingNeedsSchedule().apply(mongoTemplate.getDb());
        new _0009__DoctorListingNeedsSchedule().apply(mongoTemplate.getDb()); // twice: same result

        assertThat(listed()).containsExactly(1);
    }

    @Test
    void theRollbackRestoresTheRuleOfBatchTwo() {
        insert(1, true, true, List.of(), false);
        insert(2, false, true, ONE_RANGE, false);

        new _0009__DoctorListingNeedsSchedule().rollback(mongoTemplate.getDb());

        assertThat(listed()).containsExactly(1);
    }

    private void insert(int userId, boolean verified, boolean active, Object schedule, boolean isListed) {
        mongoTemplate
                .getCollection("doctors")
                .insertOne(new Document("userId", userId)
                        .append("isVerified", verified)
                        .append("isActive", active)
                        .append("weeklySchedule", schedule)
                        .append("isListed", isListed));
    }

    private List<Integer> listed() {
        return mongoTemplate
                .getCollection("doctors")
                .find(new Document("isListed", true))
                .sort(new Document("userId", 1))
                .map(document -> document.getInteger("userId"))
                .into(new ArrayList<>());
    }
}
