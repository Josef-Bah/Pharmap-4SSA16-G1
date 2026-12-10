package tn.esprit.pharmap.prescription;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import tn.esprit.pharmap.prescription.messaging.EventPublisher;
import tn.esprit.pharmap.prescription.messaging.LoggingEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;

/** Le contexte démarre sans infrastructure (H2, ni Eureka ni RabbitMQ) avec la publication « à blanc ». */
@SpringBootTest
class PrescriptionServiceApplicationTests {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoads() {
        assertThat(context.getBean(EventPublisher.class)).isInstanceOf(LoggingEventPublisher.class);
    }
}
