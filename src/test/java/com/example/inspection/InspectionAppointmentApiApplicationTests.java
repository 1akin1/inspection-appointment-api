package com.example.inspection;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.example.inspection.support.TestcontainersConfig;

/** Starts the whole application against PostgreSQL; fails if a migration and an entity disagree. */
@SpringBootTest
@Import(TestcontainersConfig.class)
class InspectionAppointmentApiApplicationTests {

    @Test
    void contextLoads() {
    }
}
