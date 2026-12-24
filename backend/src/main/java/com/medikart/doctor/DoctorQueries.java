package com.medikart.doctor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.stereotype.Component;

/**
 * The patient-side doctor queries. <b>Every one of them requires {@code isListed = true}</b> (ERD
 * D1.6-06) and uses the same order, "Top Doctors" (D1.2-05): rated doctors first by rating
 * descending, then by years of experience descending; name and id break ties, so that pages are
 * stable.
 */
@Component
class DoctorQueries {

    /** A missing value (an unrated doctor) sorts last when descending. */
    private static final Sort TOP = Sort.by(
            Sort.Order.desc("ratingAvg"),
            Sort.Order.desc("yearsExperience"),
            Sort.Order.asc("searchName"),
            Sort.Order.asc("_id"));

    private static final Pattern REGEX_SPECIAL = Pattern.compile("[\\\\^$.|?*+()\\[\\]{}]");
    // In a $text search, quotes make a phrase and a leading hyphen excludes a word.
    private static final Pattern TEXT_QUOTES = Pattern.compile("\"");
    private static final Pattern TEXT_NEGATION = Pattern.compile("(^|\\s)-+");

    private final MongoTemplate mongo;

    DoctorQueries(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** Listed doctors, optionally restricted to these specialties. */
    List<Doctor> listed(Collection<String> specialtyCodes, long skip, int limit) {
        Criteria criteria = Criteria.where("isListed").is(true);
        if (specialtyCodes != null) {
            criteria = criteria.and("specialtyCode").in(specialtyCodes);
        }
        return mongo.find(page(Query.query(criteria), skip, limit), Doctor.class);
    }

    /**
     * Search (EF-10): first the doctors whose name starts with {@code query}, then those found by
     * the text index (a whole word of the name, or of a specialty or symptom label, French or
     * English). Both groups are in "Top" order and no doctor appears twice.
     *
     * @param query already in search form ({@link SearchText#normalize})
     */
    List<Doctor> search(String query, long skip, int limit) {
        Pattern prefix = Pattern.compile("^" + escapeRegex(query));
        Criteria byName = Criteria.where("isListed").is(true).and("searchName").regex(prefix);

        long nameMatches = mongo.count(Query.query(byName), Doctor.class);
        List<Doctor> found = new ArrayList<>();
        if (skip < nameMatches) {
            found.addAll(mongo.find(page(Query.query(byName), skip, limit), Doctor.class));
        }
        String words = textWords(query);
        if (found.size() < limit && !words.isBlank()) {
            Query byText = Query.query(Criteria.where("isListed")
                            .is(true)
                            .and("searchName")
                            .not()
                            .regex(prefix))
                    .addCriteria(TextCriteria.forDefaultLanguage().matching(words));
            found.addAll(mongo.find(page(byText, Math.max(0, skip - nameMatches), limit - found.size()), Doctor.class));
        }
        return found;
    }

    private static Query page(Query query, long skip, int limit) {
        return query.with(TOP).skip(skip).limit(limit);
    }

    static String escapeRegex(String text) {
        return REGEX_SPECIAL.matcher(text).replaceAll("\\\\$0");
    }

    static String textWords(String query) {
        String unquoted = TEXT_QUOTES.matcher(query).replaceAll(" ");
        return TEXT_NEGATION.matcher(unquoted).replaceAll("$1").trim();
    }
}
