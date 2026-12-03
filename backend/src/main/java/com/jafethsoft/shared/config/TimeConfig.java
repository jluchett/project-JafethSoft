package com.jafethsoft.shared.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuracion centralizada de zona horaria y reloj de negocio en America/Bogota (ADR-008).
 */
@Configuration
public class TimeConfig {

    public static final ZoneId BOGOTA_ZONE = ZoneId.of("America/Bogota");

    @Bean
    public ZoneId businessZoneId() {
        return BOGOTA_ZONE;
    }

    @Bean
    public Clock businessClock(ZoneId businessZoneId) {
        return Clock.system(businessZoneId);
    }
}
