package com.medikart.reference;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Specialties ({@code specialties} collection). */
public interface SpecialtyRepository extends MongoRepository<Specialty, String> {

    Optional<Specialty> findByCode(String code);

    boolean existsByCode(String code);
}
