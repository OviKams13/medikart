package com.medikart.common.migration.changes;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import io.flamingock.api.annotations.Apply;
import io.flamingock.api.annotations.Change;
import io.flamingock.api.annotations.Rollback;
import io.flamingock.api.annotations.TargetSystem;
import java.util.List;
import org.bson.Document;

/**
 * Batch 3 (plan 7.4, ERD D1.6-06): {@code isListed = isVerified AND isActive AND at least one weekly
 * time range}. Recomputes the field of every stored doctor; later writes are computed by the
 * backend. A missing or malformed {@code weeklySchedule} counts as empty.
 *
 * <p>Idempotent. Rollback restores the rule of batch 2 ({@code isVerified AND isActive}). Never edit
 * this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "doctor-listing-needs-schedule", author = "medikart", transactional = false)
public class _0009__DoctorListingNeedsSchedule {

    private static final Document VERIFIED = new Document("$eq", List.of("$isVerified", true));
    private static final Document ACTIVE = new Document("$eq", List.of("$isActive", true));
    private static final Document HAS_RANGE = new Document(
            "$gt",
            List.of(
                    new Document(
                            "$size",
                            new Document(
                                    "$cond",
                                    List.of(
                                            new Document("$isArray", "$weeklySchedule"),
                                            "$weeklySchedule",
                                            List.of()))),
                    0));

    @Apply
    public void apply(MongoDatabase database) {
        recompute(database, new Document("$and", List.of(VERIFIED, ACTIVE, HAS_RANGE)));
    }

    @Rollback
    public void rollback(MongoDatabase database) {
        recompute(database, new Document("$and", List.of(VERIFIED, ACTIVE)));
    }

    private static void recompute(MongoDatabase database, Document isListed) {
        database.getCollection("doctors")
                .updateMany(Filters.empty(), List.of(new Document("$set", new Document("isListed", isListed))));
    }
}
