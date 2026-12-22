package com.medikart.doctor;

import com.medikart.common.mongo.MongoConverterSet;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;

/**
 * Stores {@link SlotDuration} as the integer of the ERD ({@code 30}) instead of the Java constant
 * name ({@code MIN_30}). {@link Currency} needs nothing: its names are the ERD values.
 */
@Configuration(proxyBeanMethods = false)
class DoctorMongoConverters {

    @Bean
    MongoConverterSet doctorEnumConverters() {
        return new MongoConverterSet(List.of(SlotDurationToInteger.INSTANCE, IntegerToSlotDuration.INSTANCE));
    }

    @WritingConverter
    enum SlotDurationToInteger implements Converter<SlotDuration, Integer> {
        INSTANCE;

        @Override
        public Integer convert(SlotDuration source) {
            return source.minutes();
        }
    }

    @ReadingConverter
    enum IntegerToSlotDuration implements Converter<Integer, SlotDuration> {
        INSTANCE;

        @Override
        public SlotDuration convert(Integer source) {
            return SlotDuration.fromMinutes(source);
        }
    }
}
