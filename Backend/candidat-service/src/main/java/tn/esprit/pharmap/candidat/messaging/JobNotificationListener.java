package tn.esprit.pharmap.candidat.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class JobNotificationListener {

    private static final Logger log = LoggerFactory.getLogger(JobNotificationListener.class);

    @RabbitListener(queues = CandidatRabbitConfig.JOB_QUEUE)
    public void onJobNotification(String message) {
        log.info("Notification d'offre reçue : {}", message);
    }
}
