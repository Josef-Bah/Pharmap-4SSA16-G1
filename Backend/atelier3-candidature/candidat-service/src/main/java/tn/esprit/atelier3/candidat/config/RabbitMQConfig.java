package tn.esprit.atelier3.candidat.config;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String JOB_QUEUE = "jobQueue";
    public static final String APPLICATION_QUEUE = "applicationQueue";
    public static final String APPLICATION_DECISION_QUEUE = "applicationDecisionQueue";

    @Bean
    public Queue jobQueue() {
        return new Queue(JOB_QUEUE, true);
    }

    @Bean
    public Queue applicationQueue() {
        return new Queue(APPLICATION_QUEUE, true);
    }

    @Bean
    public Queue applicationDecisionQueue() {
        return new Queue(APPLICATION_DECISION_QUEUE, true);
    }
}
