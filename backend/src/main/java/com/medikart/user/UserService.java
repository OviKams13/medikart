package com.medikart.user;

import com.medikart.common.error.ApiException;
import com.medikart.common.error.ErrorCode;
import com.medikart.common.error.FieldDetail;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * The account of the caller (plan 5.6): creation on the first login, reading, and the profile
 * fields that the person may change. Every date comes from the server {@link Clock} (plan 4.8).
 */
@Service
class UserService {

    /** An account and whether this call created it. */
    record Registration(User user, boolean created) {}

    private final UserRepository users;
    private final MongoOperations mongo;
    private final Clock clock;

    UserService(UserRepository users, MongoOperations mongo, Clock clock) {
        this.users = users;
        this.mongo = mongo;
        this.clock = clock;
    }

    /**
     * {@code POST /users/me}: creates the patient account of this Firebase identity, or returns the
     * one that exists. Idempotent: the Firebase uid is unique (index {@code firebaseUid_unique}), so
     * two calls, or two simultaneous calls, give one account.
     *
     * @throws ApiException 403 {@code ACCOUNT_DELETED} for a deleted account (it is never brought
     *     back, and no second account is created for the same uid); 403 {@code FORBIDDEN} for a
     *     sign-in method that cannot create a patient; 409 {@code EMAIL_EXISTS} or {@code
     *     PHONE_EXISTS} if another account already uses the email or the phone number
     */
    Registration register(FirebaseIdentity identity, CreateUserRequest request) {
        // No body at all: the same answer as a body without the consent
        if (request == null) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Validation failed",
                    List.of(new FieldDetail("consentVersion", "is required")));
        }
        Optional<User> existing = users.findByFirebaseUid(identity.uid());
        if (existing.isPresent()) {
            return new Registration(requireActive(existing.get()), false);
        }
        checkCanCreateAPatient(identity);

        User toCreate = User.newPatient(
                identity.uid(),
                identity.phone(),
                identity.email(),
                identity.signInProvider(),
                request.locale() == null ? null : UserLocale.fromValue(request.locale()),
                request.timezone(),
                request.consentVersion(),
                clock.instant());
        try {
            return new Registration(users.insert(toCreate), true);
        } catch (DuplicateKeyException duplicate) {
            // Another request created this uid between our read and our insert: that account is the answer
            Optional<User> concurrent = users.findByFirebaseUid(identity.uid());
            if (concurrent.isPresent()) {
                return new Registration(requireActive(concurrent.get()), false);
            }
            if (identity.email() != null && users.existsByEmail(identity.email())) {
                throw new ApiException(ErrorCode.EMAIL_EXISTS, "Another account already uses this email");
            }
            // The phone belongs to the account of another uid, e.g. the Firebase user was removed by hand
            // and the number signed in again. Re-linking an account on a phone number alone is unsafe
            // (numbers are reassigned), so it is a conflict (plan 5.14), not a silent merge.
            if (identity.phone() != null && users.existsByPhone(identity.phone())) {
                throw new ApiException(ErrorCode.PHONE_EXISTS, "Another account already uses this phone number");
            }
            throw duplicate;
        }
    }

    /** {@code GET /users/me}. */
    User get(String firebaseUid) {
        return requireActive(users.findByFirebaseUid(firebaseUid).orElseThrow(UserService::noAccount));
    }

    /**
     * {@code PATCH /users/me}: changes only the fields that are sent. Giving a name completes the
     * profile ({@code profileCompleted}). One atomic update, so it cannot overwrite what another
     * request wrote at the same time (device tokens, for example), and it never touches a deleted
     * account.
     */
    User updateProfile(String firebaseUid, UpdateUserRequest request) {
        if (request.isEmpty()) {
            throw new ApiException(
                    ErrorCode.VALIDATION_ERROR,
                    "Validation failed",
                    List.of(new FieldDetail("body", "must contain at least one of displayName, locale, timezone")));
        }
        Update update = new Update().set("updatedAt", clock.instant());
        if (request.displayName() != null) {
            update.set("displayName", request.displayName()).set("profileCompleted", true);
        }
        if (request.locale() != null) {
            update.set("locale", UserLocale.fromValue(request.locale()));
        }
        if (request.timezone() != null) {
            update.set("timezone", request.timezone());
        }
        Query active = Query.query(
                Criteria.where("firebaseUid").is(firebaseUid).and("deletedAt").is(null));
        User updated = mongo.findAndModify(
                active, update, FindAndModifyOptions.options().returnNew(true), User.class);
        if (updated == null) {
            throw noAccount();
        }
        return updated;
    }

    /** A patient signs in by phone (OTP) or Google (report §4); a doctor never creates an account here. */
    private static void checkCanCreateAPatient(FirebaseIdentity identity) {
        boolean phoneLogin = identity.signInProvider() == AuthProvider.PHONE && identity.phone() != null;
        boolean googleLogin = identity.signInProvider() == AuthProvider.GOOGLE && identity.email() != null;
        if (!phoneLogin && !googleLogin) {
            throw new ApiException(
                    ErrorCode.FORBIDDEN, "This sign-in method cannot create a patient account (phone or Google only)");
        }
    }

    private static User requireActive(User user) {
        if (user.deletedAt() != null) {
            throw new ApiException(ErrorCode.ACCOUNT_DELETED, "This account was deleted");
        }
        return user;
    }

    private static ApiException noAccount() {
        return new ApiException(ErrorCode.FORBIDDEN, "No account for this identity: call POST /users/me first");
    }
}
