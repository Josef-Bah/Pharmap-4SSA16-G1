package tn.esprit.pharmap.drugcatalog.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.pharmap.drugcatalog.controller.DrugController;
import tn.esprit.pharmap.drugcatalog.service.DrugDiscoveryService;
import tn.esprit.pharmap.drugcatalog.service.DrugService;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DrugController.class)
@Import(SecurityConfig.class)
class DrugControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DrugService drugService;

    @MockBean
    private DrugDiscoveryService drugDiscoveryService;

    @MockBean
    private JwtDecoder jwtDecoder;

    @AfterEach
    void clearSecurityContext() {
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/drugs"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userCanReadButCannotDeleteDrugs() throws Exception {
        when(drugService.search(null, null)).thenReturn(List.of());

        mockMvc.perform(get("/api/drugs")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/drugs/7")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/drugs")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanDeleteDrugs() throws Exception {
        mockMvc.perform(delete("/api/drugs/7")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNoContent());

        verify(drugService).delete(7L);
    }

    @Test
    void realmRolesAreConvertedToSpringRoles() {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject("pharmap-admin")
                .claim("realm_access", Map.of("roles", List.of("USER", "PHARMACIST", "ADMIN")))
                .build();

        assertThat(new SecurityConfig().jwtAuthenticationConverter().convert(jwt).getAuthorities())
                .extracting("authority")
                .contains("ROLE_USER", "ROLE_PHARMACIST", "ROLE_ADMIN");
    }

    @Test
    void feignCallsReceiveTheAuthenticatedBearerToken() {
        Jwt jwt = Jwt.withTokenValue("caller-token")
                .header("alg", "none")
                .subject("pharmap-user")
                .build();
        org.springframework.security.core.context.SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
        feign.RequestTemplate request = new feign.RequestTemplate();

        new SecurityConfig().bearerTokenPropagation().apply(request);

        assertThat(request.headers().get("Authorization")).containsExactly("Bearer caller-token");
    }
}
