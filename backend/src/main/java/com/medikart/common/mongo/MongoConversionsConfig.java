package com.medikart.common.mongo;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;

/**
 * The single {@link MongoCustomConversions} of the backend (replaces Spring Boot's default). Each
 * domain declares its converters as a {@link MongoConverterSet} bean, so this class never needs to
 * know them (plan 4.8 for the time types, 5.3 for the user enums).
 */
@Configuration(proxyBeanMethods = false)
class MongoConversionsConfig {

    @Bean
    MongoCustomConversions mongoCustomConversions(List<MongoConverterSet> converterSets) {
        return MongoCustomConversions.create(adapter ->
                converterSets.forEach(converterSet -> adapter.registerConverters(converterSet.converters())));
    }
}
