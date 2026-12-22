package com.medikart.clinic;

import org.springframework.data.mongodb.repository.MongoRepository;

/** Clinics ({@code clinics} collection). */
public interface ClinicRepository extends MongoRepository<Clinic, String> {}
