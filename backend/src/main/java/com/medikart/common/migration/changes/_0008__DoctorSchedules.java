package com.medikart.common.migration.changes;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import io.flamingock.api.annotations.Apply;
import io.flamingock.api.annotations.Change;
import io.flamingock.api.annotations.Rollback;
import io.flamingock.api.annotations.TargetSystem;
import java.util.List;
import org.bson.Document;

/**
 * Batch 3, slots (plan 7.1, ERD §3 E7 to E9): every doctor gets {@code weeklySchedule} and {@code
 * exceptions}. Existing documents get an empty array where the field is missing or null; a document
 * that already has one keeps it. No index: schedules are only read with their doctor.
 *
 * <p>Idempotent. Rollback removes only the empty arrays: a rollback never deletes data. Never edit
 * this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "doctor-schedules", author = "medikart", transactional = false)
public class _0008__DoctorSchedules {

    private static final List<String> FIELDS = List.of("weeklySchedule", "exceptions");

    @Apply
    public void apply(MongoDatabase database) {
        MongoCollection<Document> doctors = database.getCollection("doctors");
        // {field: null} matches both a missing field and a null one
        FIELDS.forEach(field -> doctors.updateMany(Filters.eq(field, null), Updates.set(field, List.of())));
    }

    @Rollback
    public void rollback(MongoDatabase database) {
        MongoCollection<Document> doctors = database.getCollection("doctors");
        FIELDS.forEach(field -> doctors.updateMany(Filters.size(field, 0), Updates.unset(field)));
    }
}
