package tn.esprit.atelier3.candidat.consumer;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.atelier3.candidat.config.RabbitMQConfig;

@Component
public class JobConsumer {

    @RabbitListener(queues = RabbitMQConfig.JOB_QUEUE)
    public void recevoirNotification(String message) {
        System.out.println("NOUVELLE NOTIFICATION");
        System.out.println(message);
    }

    @RabbitListener(queues = RabbitMQConfig.APPLICATION_QUEUE)
    public void recevoirCandidature(String message) {
        System.out.println("NOUVELLE CANDIDATURE");
        System.out.println(message);
    }

    @RabbitListener(queues = RabbitMQConfig.APPLICATION_DECISION_QUEUE)
    public void recevoirDecision(String message) {
        System.out.println("DECISION DE CANDIDATURE");
        System.out.println(message);
    }
}
