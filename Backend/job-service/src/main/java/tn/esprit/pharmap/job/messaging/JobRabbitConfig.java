package tn.esprit.pharmap.job.messaging;

import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JobRabbitConfig {

    public static final String JOB_QUEUE = "jobQueue";

    @Bean
    Queue jobQueue() {
        return new Queue(JOB_QUEUE, true);
    }
}
