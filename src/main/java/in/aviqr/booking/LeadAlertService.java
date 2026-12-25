package in.aviqr.booking;

import in.aviqr.booking.data.OtaPropertyLead;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Emails the sales inbox when an owner sends the /start form, through MSG91's Send Email API and a saved template
 * (variables in {@link #variables}). Off when LEAD_ALERT_EMAIL or MSG91_AUTH_KEY is blank. Sending happens off the request
 * thread and a failure is only logged: the lead is already saved, so the owner's form never fails because of the alert.
 */
@Service
public class LeadAlertService {
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(LeadAlertService.class);
    private static final DateTimeFormatter IST=DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm 'IST'").withZone(ZoneId.of("Asia/Kolkata"));
    private final RestClient msg91;
    private final String to, authKey, templateId, fromEmail, fromName, domain;
    private final ExecutorService sender=Executors.newSingleThreadExecutor(r -> { Thread t=new Thread(r,"lead-alert"); t.setDaemon(true); return t; });

    LeadAlertService(RestClient.Builder builder,
            @Value("${aviqr.lead-alert.email:}") String to,
            @Value("${aviqr.lead-alert.msg91-auth-key:}") String authKey,
            @Value("${aviqr.lead-alert.template-id:aviqr_property_lead_alert}") String templateId,
            @Value("${aviqr.lead-alert.from-email:noreply@aviqr.com}") String fromEmail,
            @Value("${aviqr.lead-alert.from-name:AviQR}") String fromName,
            @Value("${aviqr.lead-alert.domain:aviqr.com}") String domain) {
        this.msg91=builder.baseUrl("https://control.msg91.com").build();
        this.to=to.trim(); this.authKey=authKey.trim(); this.templateId=templateId; this.fromEmail=fromEmail; this.fromName=fromName; this.domain=domain;
        if (enabled()) log.info("Lead alerts go to the configured inbox via MSG91 template {}",templateId);
        else log.info("Lead alerts are off (set LEAD_ALERT_EMAIL and MSG91_AUTH_KEY)");
    }

    boolean enabled() { return !to.isEmpty()&&!authKey.isEmpty(); }

    public void leadReceived(OtaPropertyLead lead) {
        if (!enabled()) return;
        sender.submit(() -> send(lead));
    }

    void send(OtaPropertyLead lead) {
        try {
            Map<String,Object> payload=Map.of(
                "recipients",List.of(Map.of("to",List.of(Map.of("name","AviQR Sales","email",to)),"variables",variables(lead))),
                "from",Map.of("name",fromName,"email",fromEmail),
                "domain",domain,
                "template_id",templateId);
            String body=msg91.post().uri("/api/v5/email/send").contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON)
                .header("authkey",authKey).body(payload)
                .exchange((req,res) -> new String(res.getBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
            if (body!=null&&body.contains("\"hasError\":false")) log.info("Lead alert email sent");
            else log.warn("Lead alert email not sent: {}",body==null?"":body.substring(0,Math.min(400,body.length())));
        } catch (Exception e) {
            log.warn("Lead alert email failed: {}",e.toString());
        }
    }

    static Map<String,String> variables(OtaPropertyLead lead) {
        Map<String,String> v=new LinkedHashMap<>();
        v.put("property_name",lead.getPropertyName());
        v.put("owner_name",orDash(lead.getOwnerName()));
        v.put("phone",lead.getPhone());
        v.put("email",orDash(lead.getEmail()));
        v.put("city",lead.getCity());
        v.put("rooms",lead.getRooms()==null?"-":lead.getRooms().toString());
        v.put("listing_url",orDash(lead.getListingUrl()));
        v.put("source",orDash(lead.getSource()));
        StringBuilder tracking=new StringBuilder();
        if (lead.getReferralCode()!=null) tracking.append("ref=").append(lead.getReferralCode());
        if (lead.getUtmSource()!=null) tracking.append(tracking.isEmpty()?"":", ").append("utm_source=").append(lead.getUtmSource());
        if (lead.getUtmCampaign()!=null) tracking.append(tracking.isEmpty()?"":", ").append("utm_campaign=").append(lead.getUtmCampaign());
        v.put("tracking",tracking.isEmpty()?"-":tracking.toString());
        v.put("received_at",lead.getCreatedAt()==null?"-":IST.format(lead.getCreatedAt()));
        return v;
    }
    private static String orDash(String s) { return s==null||s.isBlank()?"-":s; }
}
