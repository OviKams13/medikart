package com.medikart.user;

import com.medikart.common.mongo.MongoConverterSet;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;

/**
 * Stores {@link AuthProvider} and {@link UserLocale} with their ERD values ({@code google.com},
 * {@code fr}) instead of the Java constant names Spring Data would write ({@code GOOGLE}, {@code
 * FR}). {@link UserRole} and {@link Platform} need nothing: their names are the ERD values.
 */
@Configuration(proxyBeanMethods = false)
class UserMongoConverters {

    // The method name is the bean name: it must differ from this class's own bean name
    // ("userMongoConverters"), otherwise Spring refuses the definition (bean overriding is off).
    @Bean
    MongoConverterSet userEnumConverters() {
        return new MongoConverterSet(List.of(
                AuthProviderToString.INSTANCE,
                StringToAuthProvider.INSTANCE,
                UserLocaleToString.INSTANCE,
                StringToUserLocale.INSTANCE));
    }

    @WritingConverter
    enum AuthProviderToString implements Converter<AuthProvider, String> {
        INSTANCE;

        @Override
        public String convert(AuthProvider source) {
            return source.value();
        }
    }

    @ReadingConverter
    enum StringToAuthProvider implements Converter<String, AuthProvider> {
        INSTANCE;

        @Override
        public AuthProvider convert(String source) {
            return AuthProvider.fromValue(source);
        }
    }

    @WritingConverter
    enum UserLocaleToString implements Converter<UserLocale, String> {
        INSTANCE;

        @Override
        public String convert(UserLocale source) {
            return source.value();
        }
    }

    @ReadingConverter
    enum StringToUserLocale implements Converter<String, UserLocale> {
        INSTANCE;

        @Override
        public UserLocale convert(String source) {
            return UserLocale.fromValue(source);
        }
    }
}
