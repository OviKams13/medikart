package com.medikart.reference;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Symptoms ({@code symptoms} collection). */
public interface SymptomRepository extends MongoRepository<Symptom, String> {

    Optional<Symptom> findByCode(String code);

    boolean existsByCode(String code);

    /** The symptoms offered as filter chips, in chip order. */
    List<Symptom> findByIsActiveTrueOrderBySortOrderAscCodeAsc();

    /** The symptoms related to a specialty (multikey index on {@code specialtyCodes}). */
    List<Symptom> findBySpecialtyCodesContaining(String specialtyCode);
}
