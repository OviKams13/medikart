package com.medikart.doctor;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Doctors ({@code doctors} collection). Every {@code save} or {@code insert} goes through {@link
 * DoctorComputedFields}, so the search fields are always computed by the backend.
 */
public interface DoctorRepository extends MongoRepository<Doctor, String> {

    Optional<Doctor> findByUserId(String userId);

    boolean existsByUserId(String userId);
}
