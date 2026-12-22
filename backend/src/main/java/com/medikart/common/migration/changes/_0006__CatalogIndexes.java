package com.medikart.common.migration.changes;

import static com.medikart.common.migration.changes.MigrationSupport.dropIndexes;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import io.flamingock.api.annotations.Apply;
import io.flamingock.api.annotations.Change;
import io.flamingock.api.annotations.Rollback;
import io.flamingock.api.annotations.TargetSystem;
import java.util.List;

/**
 * Batch 2, find a doctor (plan 6.4, ERD §6): the catalog indexes that the three collections did
 * not get when they were created.
 *
 * <ul>
 *   <li>{@code symptoms.specialtyCodes_1}: multikey, the symptoms of a specialty;
 *   <li>{@code clinics.name_1}: the administrator's list;
 *   <li>{@code doctors.listed_specialty_rating}: {@code {isListed: 1, specialtyCode: 1,
 *       ratingAvg: -1}}, visibility, symptom filter and Top Doctors;
 *   <li>{@code doctors.searchName_1}: name prefix search;
 *   <li>{@code doctors.search_text}: text index on {@code fullName}, {@code specialtyCode} and
 *       {@code searchKeywords}, language {@code none}.
 * </ul>
 *
 * <p>The text index uses {@code default_language: "none"}: no stemming and no stop words, because
 * the content is names plus French and English labels in the same field, and the backend has
 * already removed accents and case (6.6). MongoDB allows one text index per collection.
 *
 * <p>Not transactional (DDL) and idempotent. Rollback removes only these five indexes. Never
 * edit this class once applied: add a new migration.
 */
@TargetSystem(id = "medikart-mongodb")
@Change(id = "catalog-indexes", author = "medikart", transactional = false)
public class _0006__CatalogIndexes {

    static final String SYMPTOMS = "symptoms";
    static final String CLINICS = "clinics";
    static final String DOCTORS = "doctors";

    static final String SYMPTOM_SPECIALTY_CODES_INDEX = "specialtyCodes";
    static final String CLINIC_NAME_INDEX = "name";
    static final String DOCTOR_LISTING_INDEX = "isListed_specialtyCode_ratingAvg";
    static final String DOCTOR_SEARCH_NAME_INDEX = "searchName";
    static final String DOCTOR_TEXT_INDEX = "fullName_specialtyCode_searchKeywords_text";

    @Apply
    public void apply(MongoDatabase database) {
        database.getCollection(SYMPTOMS)
                .createIndex(
                        Indexes.ascending("specialtyCodes"), new IndexOptions().name(SYMPTOM_SPECIALTY_CODES_INDEX));
        database.getCollection(CLINICS)
                .createIndex(Indexes.ascending("name"), new IndexOptions().name(CLINIC_NAME_INDEX));
        database.getCollection(DOCTORS)
                .createIndexes(List.of(
                        new IndexModel(
                                Indexes.compoundIndex(
                                        Indexes.ascending("isListed"),
                                        Indexes.ascending("specialtyCode"),
                                        Indexes.descending("ratingAvg")),
                                new IndexOptions().name(DOCTOR_LISTING_INDEX)),
                        new IndexModel(
                                Indexes.ascending("searchName"), new IndexOptions().name(DOCTOR_SEARCH_NAME_INDEX)),
                        new IndexModel(
                                Indexes.compoundIndex(
                                        Indexes.text("fullName"),
                                        Indexes.text("specialtyCode"),
                                        Indexes.text("searchKeywords")),
                                new IndexOptions().name(DOCTOR_TEXT_INDEX).defaultLanguage("none"))));
    }

    @Rollback
    public void rollback(MongoDatabase database) {
        dropIndexes(database, SYMPTOMS, List.of(SYMPTOM_SPECIALTY_CODES_INDEX));
        dropIndexes(database, CLINICS, List.of(CLINIC_NAME_INDEX));
        dropIndexes(database, DOCTORS, List.of(DOCTOR_LISTING_INDEX, DOCTOR_SEARCH_NAME_INDEX, DOCTOR_TEXT_INDEX));
    }
}
