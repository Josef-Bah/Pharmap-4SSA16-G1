package tn.esprit.pharmap.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.pharmap.notification.client.DrugClient;
import tn.esprit.pharmap.notification.client.PharmacyClient;
import tn.esprit.pharmap.notification.event.EventListener;
import tn.esprit.pharmap.notification.model.Alert;
import tn.esprit.pharmap.notification.model.EventLog;
import tn.esprit.pharmap.notification.model.Notification;
import tn.esprit.pharmap.notification.repository.AlertRepository;
import tn.esprit.pharmap.notification.repository.EventLogRepository;
import tn.esprit.pharmap.notification.repository.NotificationRepository;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationApiTest {

    @Autowired MockMvc mvc;
    @Autowired EventListener listener;
    @MockitoBean AlertRepository alerts;
    @MockitoBean NotificationRepository notifications;
    @MockitoBean EventLogRepository eventLog;
    @MockitoBean PharmacyClient pharmacies;
    @MockitoBean DrugClient drugs;
    @MockitoBean JwtDecoder jwtDecoder;

    @BeforeEach
    void catalogue() {
        when(drugs.get(any(), any())).thenReturn(new DrugClient.Drug("Doliprane"));
    }

    @Test
    void everythingNeedsAToken() throws Exception {
        mvc.perform(get("/api/notifications/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/alerts/me")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.path").value("/api/alerts/me"));
    }

    @Test
    void rolesAreEnforced() throws Exception {
        mvc.perform(get("/api/alerts/me").with(user("leila", "PHARMACIST"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/notifications/events").with(user("ana", "PATIENT"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/notifications/events").with(user("root", "ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void alertBelongsToTheTokenOwner() throws Exception {
        when(alerts.insert(any(Alert.class))).thenAnswer(call -> call.getArgument(0));

        mvc.perform(post("/api/alerts").with(user("ana", "PATIENT")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"drugId\":7,\"city\":\" Tunis \",\"patientId\":\"bob\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.city").value("Tunis"))
                .andExpect(jsonPath("$.drugName").value("Doliprane"));

        ArgumentCaptor<Alert> saved = ArgumentCaptor.forClass(Alert.class);
        verify(alerts).insert(saved.capture());
        assertThat(saved.getValue().patientId()).isEqualTo("ana");
    }

    @Test
    void invalidOrDuplicateAlertIsRefused() throws Exception {
        mvc.perform(post("/api/alerts").with(user("ana", "PATIENT")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("drugId must not be null"));

        when(alerts.insert(any(Alert.class))).thenThrow(new DuplicateKeyException("index"));
        mvc.perform(post("/api/alerts").with(user("ana", "PATIENT")).contentType(MediaType.APPLICATION_JSON).content("{\"drugId\":7}"))
                .andExpect(status().isConflict());
    }

    @Test
    void pharmacistReadsTheInboxOfTheirPharmacy() throws Exception {
        when(notifications.findTop100ByRecipientInAndReadFalseOrderByCreatedAtDesc(List.of("user:leila", "pharmacy:1")))
                .thenReturn(List.of(notification("n1", "pharmacy:1")));

        mvc.perform(get("/api/notifications/me?unread=true").with(user("leila", "PHARMACIST")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("n1"));
    }

    @Test
    void notificationIsReadOrDeletedByItsRecipientOnly() throws Exception {
        when(notifications.findByIdAndRecipientIn("n1", List.of("user:ana"))).thenReturn(Optional.of(notification("n1", "user:ana")));
        when(notifications.save(any())).thenAnswer(call -> call.getArgument(0));

        mvc.perform(patch("/api/notifications/n1/read").with(user("ana", "PATIENT")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.read").value(true));
        mvc.perform(patch("/api/notifications/n1/read").with(user("bob", "PATIENT"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/notifications/n1").with(user("bob", "PATIENT"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/notifications/n1").with(user("ana", "PATIENT"))).andExpect(status().isNoContent());
    }

    @Test
    void eventAuthorComesFromAValidTokenOnly() {
        when(jwtDecoder.decode("good")).thenReturn(token("leila", "PHARMACIST"));
        when(jwtDecoder.decode("forged")).thenThrow(new BadJwtException("bad signature"));

        assertThat(authorOf("Bearer good")).isEqualTo("leila");
        assertThat(authorOf("Bearer forged")).isEqualTo("unverified");
        assertThat(authorOf(null)).isEqualTo("system (no token)");
    }

    private String authorOf(String header) {
        org.mockito.Mockito.clearInvocations(eventLog);
        MessageProperties properties = new MessageProperties();
        properties.setReceivedRoutingKey("stock.out");
        if (header != null) {
            properties.setHeader("Authorization", header);
        }
        listener.onEvent(new Message("{\"pharmacyId\":1,\"drugId\":7}".getBytes(StandardCharsets.UTF_8), properties));
        ArgumentCaptor<EventLog> logged = ArgumentCaptor.forClass(EventLog.class);
        verify(eventLog).save(logged.capture());
        return logged.getValue().author();
    }

    private static Notification notification(String id, String recipient) {
        return new Notification(id, recipient, "stock.out", "t", "m", Map.of(), false, Instant.now());
    }

    private static JwtRequestPostProcessor user(String name, String role) {
        return jwt().jwt(token(name, role)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static Jwt token(String name, String role) {
        Jwt.Builder token = Jwt.withTokenValue("t").header("alg", "none").subject(name).claim("preferred_username", name);
        return ("PHARMACIST".equals(role) ? token.claim("pharmacyId", 1L) : token).build();
    }
}
