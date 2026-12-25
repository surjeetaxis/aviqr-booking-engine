package in.aviqr.booking;

import in.aviqr.booking.data.OtaPropertyLead;
import in.aviqr.booking.data.OtaPropertyLeadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PropertyLeadControllerTest {
    private static final String VALID = """
        {"propertyName":"Hill View Homestay","ownerName":"Asha","phone":"+91 98765 43210","email":"asha@example.com",
         "city":"Coorg","rooms":6,"listingUrl":"https://instagram.com/hillview","source":"YOUTUBE",
         "referralCode":"SACPRI","utmSource":"youtube","utmCampaign":"shorts","website":""}""";

    private OtaPropertyLeadRepository repo;
    private LeadAlertService alerts;
    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-12-25T10:00:00Z"));
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        repo = mock(OtaPropertyLeadRepository.class);
        alerts = mock(LeadAlertService.class);
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        Clock clock = new Clock() {
            public ZoneOffset getZone() { return ZoneOffset.UTC; }
            public Clock withZone(java.time.ZoneId zone) { return this; }
            public Instant instant() { return now.get(); }
        };
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new PropertyLeadController(repo, alerts, clock)).setValidator(validator).build();
    }

    private org.springframework.test.web.servlet.ResultActions send(String body, String xff) throws Exception {
        var req = post("/api/v1/ota/property-leads").contentType(MediaType.APPLICATION_JSON).content(body).header("User-Agent", "x".repeat(400));
        if (xff != null) req.header("X-Forwarded-For", xff);
        return mvc.perform(req);
    }

    @Test
    void storesAValidLeadAndEchoesNothing() throws Exception {
        send(VALID, "203.0.113.9, 172.18.0.1, 172.18.0.5").andExpect(status().isCreated()).andExpect(content().string(""));
        ArgumentCaptor<OtaPropertyLead> saved = ArgumentCaptor.forClass(OtaPropertyLead.class);
        verify(repo).save(saved.capture());
        OtaPropertyLead lead = saved.getValue();
        assertThat(lead.getPropertyName()).isEqualTo("Hill View Homestay");
        assertThat(lead.getPhone()).isEqualTo("+91 98765 43210");
        assertThat(lead.getCity()).isEqualTo("Coorg");
        assertThat(lead.getRooms()).isEqualTo(6);
        assertThat(lead.getSource()).isEqualTo("YOUTUBE");
        assertThat(lead.getReferralCode()).isEqualTo("SACPRI");
        assertThat(lead.getUtmCampaign()).isEqualTo("shorts");
        assertThat(lead.getStatus()).isEqualTo("NEW");
        assertThat(lead.getUserAgent()).hasSize(300);
    }

    @Test
    void onlyRequiresPropertyPhoneAndCity() throws Exception {
        send("{\"propertyName\":\"Stay\",\"phone\":\"9876543210\",\"city\":\"Manali\"}", null).andExpect(status().isCreated());
        verify(repo).save(any());
    }

    @Test
    void rejectsMissingOrBadFields() throws Exception {
        send(VALID.replace("\"Hill View Homestay\"", "\"  \""), null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Enter your property's name"));
        send(VALID.replace("\"Coorg\"", "\"\""), null).andExpect(status().isBadRequest());
        send(VALID.replace("+91 98765 43210", "call me"), null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Enter a valid mobile or WhatsApp number"));
        send(VALID.replace("+91 98765 43210", "12345678"), null).andExpect(status().isBadRequest());
        send(VALID.replace("asha@example.com", "not-an-email"), null).andExpect(status().isBadRequest());
        send(VALID.replace("\"rooms\":6", "\"rooms\":0"), null).andExpect(status().isBadRequest());
        send(VALID.replace("YOUTUBE", "TIKTOK"), null).andExpect(status().isBadRequest());
        send(VALID.replace("Hill View Homestay", "x".repeat(121)), null).andExpect(status().isBadRequest());
        send("{not json", null).andExpect(status().isBadRequest());
        verify(repo, never()).save(any());
    }

    @Test
    void rejectsTheHoneypot() throws Exception {
        send(VALID.replace("\"website\":\"\"", "\"website\":\"http://spam.example\""), null).andExpect(status().isBadRequest());
        verify(repo, never()).save(any());
    }

    @Test
    void limitsEachClientToFivePerHour() throws Exception {
        for (int i = 0; i < 5; i++) send(VALID, "203.0.113.9, 10.0.0.1").andExpect(status().isCreated());
        send(VALID, "203.0.113.9, 10.0.0.2").andExpect(status().isTooManyRequests());
        // Another visitor behind the same proxies is not affected.
        send(VALID, "198.51.100.7, 10.0.0.1").andExpect(status().isCreated());
        now.set(now.get().plus(Duration.ofMinutes(61)));
        send(VALID, "203.0.113.9").andExpect(status().isCreated());
        verify(repo, times(7)).save(any());
    }

    @Test
    void alertsTheSalesInboxOnlyForSavedLeads() throws Exception {
        send(VALID, "203.0.113.9").andExpect(status().isCreated());
        verify(alerts, times(1)).leadReceived(any(OtaPropertyLead.class));
        send("{\"propertyName\":\"\",\"phone\":\"1\",\"city\":\"\"}", "203.0.113.10").andExpect(status().isBadRequest());
        verify(alerts, times(1)).leadReceived(any(OtaPropertyLead.class));
    }

    @Test
    void alertEmailVariablesFillBlanksAndJoinTracking() {
        var lead = new OtaPropertyLead("Misty Stay", null, "+91 98765 43210", null, "Madikeri", 6, null, "YOUTUBE", "SACPRI", "youtube", "shorts", "ua");
        var v = LeadAlertService.variables(lead);
        assertThat(v.get("property_name")).isEqualTo("Misty Stay");
        assertThat(v.get("owner_name")).isEqualTo("-");
        assertThat(v.get("rooms")).isEqualTo("6");
        assertThat(v.get("tracking")).isEqualTo("ref=SACPRI, utm_source=youtube, utm_campaign=shorts");
        assertThat(v.get("received_at")).endsWith("IST");
        assertThat(v).containsOnlyKeys("property_name","owner_name","phone","email","city","rooms","listing_url","source","tracking","received_at");
    }
}
