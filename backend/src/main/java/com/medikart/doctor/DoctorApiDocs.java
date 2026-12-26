package com.medikart.doctor;

import io.swagger.v3.oas.models.media.ComposedSchema;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Map;
import java.util.Set;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * What the annotations cannot say in the OpenAPI document. A profile without an active clinic is sent with
 * {@code "clinic": null}, but springdoc drops {@code nullable = true} on a field that refers to another schema, so
 * the client types would promise a clinic or nothing. OpenAPI 3.1 writes it as "that schema or null".
 */
@Configuration(proxyBeanMethods = false)
class DoctorApiDocs {

    @Bean
    OpenApiCustomizer nullableClinic() {
        return openApi -> {
            Map<String, Schema> schemas = openApi.getComponents().getSchemas();
            Schema<?> profile = schemas == null ? null : schemas.get("DoctorProfileResponse");
            if (profile == null) {
                return;
            }
            Schema<?> clinic = new ComposedSchema()
                    .addOneOfItem(new Schema<>().$ref("#/components/schemas/ClinicResponse"))
                    .addOneOfItem(new Schema<>().types(Set.of("null")));
            profile.getProperties().put("clinic", clinic);
        };
    }
}
