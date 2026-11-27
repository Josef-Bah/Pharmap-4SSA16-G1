package tn.esprit.pharmap.pharmacy.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class AppConfig {

    /** "Today" for duty queries is the date in Tunisia, whatever the server's time zone is. */
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("Africa/Tunis"));
    }
}
