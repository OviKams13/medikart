package com.medikart.common.migration.changes;

import static org.assertj.core.api.Assertions.assertThat;

import com.medikart.TestcontainersConfiguration;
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

/**
 * The catalog collections and their indexes, exactly as in ERD §6 (plan 6.1 to 6.4), on a real
 * MongoDB: names, keys and options of every index, one audit entry per change, idempotence and
 * rollback.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CatalogMigrationsTests {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void everyChangeIsAppliedOnceAndAudited() {
        for (String changeId : List.of(
                "specialties-and-symptoms-collections",
                "clinics-collection",
                "doctors-collection",
                "catalog-indexes",
                "reference-data")) {
            List<Document> entries = mongoTemplate.find(
                    Query.query(Criteria.where("changeId").is(changeId)), Document.class, "flamingockAuditLog");

            assertThat(entries)
                    .as(changeId)
                    .extracting(entry -> entry.getString("state"))
                    .containsOnlyOnce("APPLIED");
        }
    }

    @Test
    void createsTheFourCollections() {
        assertThat(mongoTemplate.getCollectionNames()).contains("specialties", "symptoms", "clinics", "doctors");
    }

    @Test
    void specialtiesHaveOnlyTheUniqueCodeIndex() {
        Map<String, Document> indexes = indexesByName("specialties");

        assertThat(indexes.keySet()).containsExactlyInAnyOrder("_id_", "code_unique");
        assertThat(indexes.get("code_unique").get("key")).isEqualTo(new Document("code", 1));
        assertThat(indexes.get("code_unique").getBoolean("unique")).isTrue();
    }

    @Test
    void symptomsHaveTheUniqueCodeAndTheMultikeyIndex() {
        Map<String, Document> indexes = indexesByName("symptoms");

        assertThat(indexes.keySet()).containsExactlyInAnyOrder("_id_", "code_unique", "specialtyCodes");
        assertThat(indexes.get("code_unique").get("key")).isEqualTo(new Document("code", 1));
        assertThat(indexes.get("code_unique").getBoolean("unique")).isTrue();
        assertThat(indexes.get("specialtyCodes").get("key")).isEqualTo(new Document("specialtyCodes", 1));
        assertThat(indexes.get("specialtyCodes")).doesNotContainKey("unique");
    }

    @Test
    void clinicsHaveTheNameIndex() {
        Map<String, Document> indexes = indexesByName("clinics");

        assertThat(indexes.keySet()).containsExactlyInAnyOrder("_id_", "name");
        assertThat(indexes.get("name").get("key")).isEqualTo(new Document("name", 1));
        assertThat(indexes.get("name")).doesNotContainKey("unique");
    }

    @Test
    void doctorsHaveTheFiveIndexesOfTheErd() {
        Map<String, Document> indexes = indexesByName("doctors");

        assertThat(indexes.keySet())
                .containsExactlyInAnyOrder(
                        "_id_",
                        "userId_unique",
                        "isListed_specialtyCode_ratingAvg",
                        "searchName",
                        "fullName_specialtyCode_searchKeywords_text");

        assertThat(indexes.get("userId_unique").get("key")).isEqualTo(new Document("userId", 1));
        assertThat(indexes.get("userId_unique").getBoolean("unique")).isTrue();

        assertThat(indexes.get("isListed_specialtyCode_ratingAvg").get("key"))
                .isEqualTo(
                        new Document("isListed", 1).append("specialtyCode", 1).append("ratingAvg", -1));

        assertThat(indexes.get("searchName").get("key")).isEqualTo(new Document("searchName", 1));

        Document text = indexes.get("fullName_specialtyCode_searchKeywords_text");
        assertThat(text.get("weights"))
                .isEqualTo(
                        new Document("fullName", 1).append("searchKeywords", 1).append("specialtyCode", 1));
        assertThat(text.getString("default_language")).isEqualTo("none");
    }

    @Test
    void runningTheChangesAgainChangesNothing() {
        Map<String, Map<String, Document>> before = allIndexes();

        new _0003__SpecialtiesAndSymptomsCollections().apply(database());
        new _0004__ClinicsCollection().apply(database());
        new _0005__DoctorsCollection().apply(database());
        new _0006__CatalogIndexes().apply(database());
        new _0007__ReferenceData().apply(database());

        assertThat(allIndexes()).isEqualTo(before);
    }

    @Test
    void rollbacksRemoveTheirIndexesAndKeepTheCollections() {
        Map<String, Map<String, Document>> before = allIndexes();
        try {
            new _0006__CatalogIndexes().rollback(database());
            assertThat(indexesByName("doctors").keySet()).containsExactlyInAnyOrder("_id_", "userId_unique");
            assertThat(indexesByName("clinics").keySet()).containsExactly("_id_");
            assertThat(indexesByName("symptoms").keySet()).containsExactlyInAnyOrder("_id_", "code_unique");

            new _0005__DoctorsCollection().rollback(database());
            // the reference documents of _0007 would keep their collections: empty them first
            mongoTemplate.getCollection("specialties").deleteMany(new Document());
            mongoTemplate.getCollection("symptoms").deleteMany(new Document());
            new _0003__SpecialtiesAndSymptomsCollections().rollback(database());
            new _0004__ClinicsCollection().rollback(database());
            // empty collections are dropped by their own change: nothing is lost
            assertThat(mongoTemplate.getCollectionNames())
                    .doesNotContain("specialties", "symptoms", "clinics", "doctors");
        } finally {
            new _0003__SpecialtiesAndSymptomsCollections().apply(database());
            new _0004__ClinicsCollection().apply(database());
            new _0005__DoctorsCollection().apply(database());
            new _0006__CatalogIndexes().apply(database());
            new _0007__ReferenceData().apply(database());
        }
        assertThat(allIndexes()).isEqualTo(before);
    }

    @Test
    void aRollbackNeverDeletesDocuments() {
        mongoTemplate.getCollection("clinics").insertOne(new Document("name", "Rollback guard"));
        try {
            new _0004__ClinicsCollection().rollback(database());

            assertThat(mongoTemplate.getCollection("clinics").countDocuments()).isEqualTo(1);
        } finally {
            mongoTemplate.getCollection("clinics").deleteMany(new Document("name", "Rollback guard"));
        }
    }

    @Test
    void referenceDataIsTheInitialSeedOfTheErd() {
        assertThat(codesInOrder("specialties"))
                .containsExactly(
                        "GENERAL_MEDICINE",
                        "PULMONOLOGY",
                        "NEUROLOGY",
                        "GASTROENTEROLOGY",
                        "DERMATOLOGY",
                        "PEDIATRICS",
                        "GYNECOLOGY",
                        "CARDIOLOGY",
                        "DENTISTRY",
                        "OPHTHALMOLOGY");
        assertThat(codesInOrder("symptoms")).containsExactly("FEVER", "COUGH", "HEADACHE", "NAUSEA");
        assertThat(one("symptoms", "COUGH").getList("specialtyCodes", String.class))
                .containsExactly("GENERAL_MEDICINE", "PULMONOLOGY");
        assertThat(one("symptoms", "NAUSEA").getList("specialtyCodes", String.class))
                .containsExactly("GENERAL_MEDICINE", "GASTROENTEROLOGY");
        // the emojis of the reference images
        assertThat(List.of("FEVER", "COUGH", "HEADACHE", "NAUSEA"))
                .extracting(code -> one("symptoms", code).getString("emoji"))
                .containsExactly("😣", "😷", "🤕", "🤢");
        assertThat(one("specialties", "PULMONOLOGY").getString("icon")).isEqualTo("lungs");
        assertThat(one("specialties", "PEDIATRICS").get("label"))
                .isEqualTo(new Document("fr", "Pédiatrie").append("en", "Pediatrics"));
    }

    @Test
    void referenceDataNeverOverwritesAndNeverDuplicates() {
        mongoTemplate
                .getCollection("symptoms")
                .updateOne(new Document("code", "FEVER"), new Document("$set", new Document("emoji", "x")));
        try {
            new _0007__ReferenceData().apply(database());
            new _0007__ReferenceData().rollback(database());

            assertThat(one("symptoms", "FEVER").getString("emoji")).isEqualTo("x");
            assertThat(mongoTemplate.getCollection("symptoms").countDocuments()).isEqualTo(4);
            assertThat(mongoTemplate.getCollection("specialties").countDocuments())
                    .isEqualTo(10);
        } finally {
            mongoTemplate
                    .getCollection("symptoms")
                    .updateOne(new Document("code", "FEVER"), new Document("$set", new Document("emoji", "😣")));
        }
    }

    private List<String> codesInOrder(String collection) {
        return mongoTemplate
                .getCollection(collection)
                .find()
                .sort(new Document("sortOrder", 1))
                .map(document -> document.getString("code"))
                .into(new ArrayList<>());
    }

    private Document one(String collection, String code) {
        return mongoTemplate
                .getCollection(collection)
                .find(new Document("code", code))
                .first();
    }

    private Map<String, Map<String, Document>> allIndexes() {
        return Map.of(
                "specialties", indexesByName("specialties"),
                "symptoms", indexesByName("symptoms"),
                "clinics", indexesByName("clinics"),
                "doctors", indexesByName("doctors"));
    }

    private MongoDatabase database() {
        return mongoTemplate.getDb();
    }

    private Map<String, Document> indexesByName(String collection) {
        return database().getCollection(collection).listIndexes().into(new ArrayList<>()).stream()
                .collect(Collectors.toMap(index -> index.getString("name"), Function.identity()));
    }
}
