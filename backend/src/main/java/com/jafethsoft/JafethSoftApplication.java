package com.jafethsoft;

import jakarta.annotation.PostConstruct;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del monolito modular JafethSoft Web (ADR-001, ADR-011).
 * Fija la zona horaria oficial de negocio y auditoria en America/Bogota (ADR-008).
 */
@SpringBootApplication
public class JafethSoftApplication {

    public static final String BUSINESS_TIME_ZONE_ID = "America/Bogota";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(BUSINESS_TIME_ZONE_ID));
        SpringApplication.run(JafethSoftApplication.class, args);
    }

    @PostConstruct
    void enforceBusinessTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone(BUSINESS_TIME_ZONE_ID));
    }
}
