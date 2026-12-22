package com.medikart.seed;

import static org.assertj.core.api.Assertions.assertThat;

import com.medikart.TestcontainersConfiguration;
import com.medikart.doctor.DoctorRepository;
import com.medikart.reference.SpecialtyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;

/** Without the property, the seed does not exist: nothing is loaded, and nothing can be called. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SeedOffByDefaultTests {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private SpecialtyRepository specialties;

    @Autowired
    private DoctorRepository doctors;

    @Test
    void thePropertyIsFalseInTheDefaultConfiguration() {
        assertThat(environment.getProperty("medikart.seed.enabled")).isEqualTo("false");
    }

    @Test
    void noSeederBeanExists() {
        assertThat(context.getBeansOfType(CatalogSeeder.class)).isEmpty();
    }

    @Test
    void nothingWasLoaded() {
        assertThat(specialties.count()).isZero();
        assertThat(doctors.count()).isZero();
    }
}
