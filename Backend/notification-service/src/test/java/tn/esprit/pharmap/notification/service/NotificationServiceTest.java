package tn.esprit.pharmap.notification.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.pharmap.notification.entity.Notification;
import tn.esprit.pharmap.notification.repository.NotificationRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void userCannotMarkAnotherUsersNotificationAsRead() {
        Notification notification = Notification.builder()
                .id("notification-1")
                .userId("patient-1")
                .build();
        when(notificationRepository.findById("notification-1")).thenReturn(Optional.of(notification));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.markAsRead("notification-1", "patient-2"));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(notificationRepository, never()).save(any(Notification.class));
    }
}
