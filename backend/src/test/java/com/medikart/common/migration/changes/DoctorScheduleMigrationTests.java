package com.medikart.common.migration.changes;

import static org.assertj.core.api.Assertions.assertThat;

import com.medikart.TestcontainersConfiguration;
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

/** {@code _0008} on documents stored before the schedules existed (plan 7.1). */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class DoctorScheduleMigrationTests {

    private static final Document RANGE =
            new Document("dayOfWeek", "MON").append("from", "09:00").append("to", "12:00");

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
                        Query.query(Criteria.where("changeId").is("doctor-schedules")),
                        Document.class,
                        "flamingockAuditLog"))
                .extracting(entry -> entry.getString("state"))
                .containsOnlyOnce("APPLIED");
    }

    @Test
    void addsEmptyArraysAndKeepsWhatIsThere() {
        // userId differs: it has a unique index
        insert(new Document("userId", 1));
        insert(new Document("userId", 2).append("weeklySchedule", null).append("exceptions", null));
        insert(new Document("userId", 3).append("weeklySchedule", List.of(RANGE)));

        new _0008__DoctorSchedules().apply(mongoTemplate.getDb());
        new _0008__DoctorSchedules().apply(mongoTemplate.getDb()); // twice: same result

        for (int userId : new int[] {1, 2}) {
            assertThat(doctor(userId).getList("weeklySchedule", Document.class)).isEmpty();
            assertThat(doctor(userId).getList("exceptions", Document.class)).isEmpty();
        }
        assertThat(doctor(3).getList("weeklySchedule", Document.class)).containsExactly(RANGE);
        assertThat(doctor(3).getList("exceptions", Document.class)).isEmpty();
    }

    @Test
    void theRollbackRemovesOnlyTheEmptyArrays() {
        insert(new Document("userId", 1)
                .append("weeklySchedule", List.of(RANGE))
                .append("exceptions", List.of()));

        new _0008__DoctorSchedules().rollback(mongoTemplate.getDb());

        assertThat(doctor(1).getList("weeklySchedule", Document.class)).containsExactly(RANGE);
        assertThat(doctor(1)).doesNotContainKey("exceptions");
    }

    private void insert(Document doctor) {
        mongoTemplate.getCollection("doctors").insertOne(doctor);
    }

    private Document doctor(int userId) {
        return mongoTemplate
                .getCollection("doctors")
                .find(new Document("userId", userId))
                .first();
    }
}
