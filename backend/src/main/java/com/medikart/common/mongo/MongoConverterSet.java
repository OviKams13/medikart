package com.medikart.common.mongo;

import java.util.List;
import org.springframework.core.convert.converter.Converter;

/**
 * A group of MongoDB converters contributed by one part of the backend (time types, user enums,
 * ...). Declare it as a bean: {@link MongoConversionsConfig} registers every group.
 *
 * @param converters reading and writing converters, annotated {@code @ReadingConverter} or
 *     {@code @WritingConverter}
 */
public record MongoConverterSet(List<Converter<?, ?>> converters) {

    public MongoConverterSet {
        converters = List.copyOf(converters);
    }
}
