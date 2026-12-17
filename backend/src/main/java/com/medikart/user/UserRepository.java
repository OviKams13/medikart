package com.medikart.user;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Accounts ({@code users} collection). */
public interface UserRepository extends MongoRepository<User, String> {

    /** The account of a Firebase identity, read on every authenticated request (unique index). */
    Optional<User> findByFirebaseUid(String firebaseUid);

    /** Whether an account already uses this email (lowercase), deleted or not. */
    boolean existsByEmail(String email);

    /** Whether an account already uses this phone number (E.164), deleted or not. */
    boolean existsByPhone(String phone);
}
