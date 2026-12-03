package com.hydrorainguard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * HYDRO RAIN GUARD AI — authoritative backend.
 *
 * <p>This service owns authentication, assessment persistence and every
 * deterministic water calculation. The Python AI service explains and
 * orchestrates; it never recomputes authoritative numbers.</p>
 */
@SpringBootApplication
public class HydroRainGuardApplication {

    public static void main(String[] args) {
        SpringApplication.run(HydroRainGuardApplication.class, args);
    }
}
