package com.medikart.common.migration.changes;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.UpdateOptions;
import io.flamingock.api.annotations.Apply;
import io.flamingock.api.annotations.Change;
import io.flamingock.api.annotations.Rollback;
import io.flamingock.api.annotations.TargetSystem;
import java.util.List;
import org.bson.Document;

/**
 * The reference data of the catalog (ERD §3 E3 and E4, "Initial seed"): 10 specialties and 4
 * symptoms. A data migration, so that <b>every environment has it, production included</b>
 * (decision of Bebe, 2026-12-24). The fictional clinics and doctors stay in the development seed.
 *
 * <p>Insert only, by business key {@code code}: a document that already exists (for example one
 * loaded by the earlier version of the development seed, or edited since) is left exactly as it
 * is. So the migration can run twice. Symptom emojis are those of the reference images; specialty
 * icon names are plain identifiers that the apps map to drawings.
 *
 * <p>Rollback does nothing on purpose: reference data is referenced by doctors, and a rollback
 * never deletes data. Never edit this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "reference-data", author = "medikart", transactional = false)
public class _0007__ReferenceData {

    @Apply
    public void apply(MongoDatabase database) {
        insertIfAbsent(database.getCollection("specialties"), specialties());
        insertIfAbsent(database.getCollection("symptoms"), symptoms());
    }

    @Rollback
    public void rollback(MongoDatabase database) {
        // Nothing to undo: see the class comment.
    }

    private static void insertIfAbsent(MongoCollection<Document> collection, List<Document> documents) {
        for (Document document : documents) {
            collection.updateOne(
                    new Document("code", document.getString("code")),
                    new Document("$setOnInsert", document),
                    new UpdateOptions().upsert(true));
        }
    }

    private static List<Document> specialties() {
        return List.of(
                specialty(1, "GENERAL_MEDICINE", "Médecine générale", "General medicine", "stethoscope"),
                specialty(2, "PULMONOLOGY", "Pneumologie", "Pulmonology", "lungs"),
                specialty(3, "NEUROLOGY", "Neurologie", "Neurology", "brain"),
                specialty(4, "GASTROENTEROLOGY", "Gastro-entérologie", "Gastroenterology", "stomach"),
                specialty(5, "DERMATOLOGY", "Dermatologie", "Dermatology", "skin"),
                specialty(6, "PEDIATRICS", "Pédiatrie", "Pediatrics", "baby"),
                specialty(7, "GYNECOLOGY", "Gynécologie", "Gynecology", "female"),
                specialty(8, "CARDIOLOGY", "Cardiologie", "Cardiology", "heart"),
                specialty(9, "DENTISTRY", "Dentisterie", "Dentistry", "tooth"),
                specialty(10, "OPHTHALMOLOGY", "Ophtalmologie", "Ophthalmology", "eye"));
    }

    private static List<Document> symptoms() {
        return List.of(
                symptom(1, "FEVER", "Fièvre", "Fever", "😣", "GENERAL_MEDICINE"),
                symptom(2, "COUGH", "Toux", "Cough", "😷", "GENERAL_MEDICINE", "PULMONOLOGY"),
                symptom(3, "HEADACHE", "Mal de tête", "Headache", "🤕", "GENERAL_MEDICINE", "NEUROLOGY"),
                symptom(4, "NAUSEA", "Nausées", "Nausea", "🤢", "GENERAL_MEDICINE", "GASTROENTEROLOGY"));
    }

    private static Document specialty(int sortOrder, String code, String fr, String en, String icon) {
        return reference(sortOrder, code, fr, en).append("icon", icon);
    }

    private static Document symptom(
            int sortOrder, String code, String fr, String en, String emoji, String... specialtyCodes) {
        return reference(sortOrder, code, fr, en)
                .append("emoji", emoji)
                .append("specialtyCodes", List.of(specialtyCodes));
    }

    private static Document reference(int sortOrder, String code, String fr, String en) {
        return new Document("code", code)
                .append("label", new Document("fr", fr).append("en", en))
                .append("isActive", true)
                .append("sortOrder", sortOrder);
    }
}
