package tn.esprit.pharmap.candidat.messaging;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CandidatRabbitConfig {

    public static final String JOB_QUEUE = "jobQueue";

    @Bean
    Queue jobQueue() {
        return new Queue(JOB_QUEUE, true);
    }
}
