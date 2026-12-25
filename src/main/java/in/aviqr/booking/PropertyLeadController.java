package in.aviqr.booking;

import in.aviqr.booking.data.OtaPropertyLead;
import in.aviqr.booking.data.OtaPropertyLeadRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

/** Hotel and homestay owners ask for a free booking page from /start. Leads are read in the database; there is no GET. */
@RestController
@RequestMapping("/api/v1/ota")
public class PropertyLeadController {
    static final int MAX_PER_HOUR=5;
    private static final Duration WINDOW=Duration.ofHours(1);
    private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(PropertyLeadController.class);
    private final OtaPropertyLeadRepository leads;
    private final LeadAlertService alerts;
    private final Clock clock;
    private final Map<String,Deque<Instant>> recent=new ConcurrentHashMap<>();

    @Autowired PropertyLeadController(OtaPropertyLeadRepository leads, LeadAlertService alerts) { this(leads,alerts,Clock.systemUTC()); }
    PropertyLeadController(OtaPropertyLeadRepository leads, LeadAlertService alerts, Clock clock) { this.leads=leads; this.alerts=alerts; this.clock=clock; }

    @PostMapping(value="/property-leads", consumes=MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> create(@Valid @RequestBody PropertyLeadRequest r, HttpServletRequest http) {
        // Bots fill every field, including the one people never see.
        if (r.website()!=null&&!r.website().isBlank()) return ResponseEntity.badRequest().body(Map.of("message","The request couldn't be sent"));
        String digits=r.phone().replaceAll("\\D","");
        if (digits.length()<10||digits.length()>15) return ResponseEntity.badRequest().body(Map.of("message","Enter a mobile or WhatsApp number with at least 10 digits"));
        if (!allow(clientIp(http))) return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("message","Too many requests. Please try again in an hour or WhatsApp us."));
        String ua=http.getHeader("User-Agent");
        OtaPropertyLead saved=leads.save(new OtaPropertyLead(r.propertyName().trim(),blankToNull(r.ownerName()),r.phone().trim(),blankToNull(r.email()),r.city().trim(),r.rooms(),
            blankToNull(r.listingUrl()),blankToNull(r.source()),blankToNull(r.referralCode()),blankToNull(r.utmSource()),blankToNull(r.utmCampaign()),
            ua==null||ua.isBlank()?null:ua.substring(0,Math.min(300,ua.length()))));
        log.info("New property lead from {}",r.city().trim());
        if (saved!=null) alerts.leadReceived(saved);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /** At most {@link #MAX_PER_HOUR} leads per client IP in a rolling hour. In memory: a restart or a second API container resets it. */
    boolean allow(String ip) {
        Instant now=clock.instant(), cutoff=now.minus(WINDOW);
        if (recent.size()>10_000) recent.entrySet().removeIf(e -> { synchronized (e.getValue()) { return e.getValue().isEmpty()||e.getValue().peekLast().isBefore(cutoff); } });
        Deque<Instant> hits=recent.computeIfAbsent(ip,k -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty()&&hits.peekFirst().isBefore(cutoff)) hits.pollFirst();
            if (hits.size()>=MAX_PER_HOUR) return false;
            hits.addLast(now);
            return true;
        }
    }
    /** The first X-Forwarded-For entry. Behind the host's nginx, Caddy passes on only the visitor's address and the UI's nginx appends its hop. */
    static String clientIp(HttpServletRequest http) {
        String forwarded=http.getHeader("X-Forwarded-For");
        String ip=forwarded==null||forwarded.isBlank() ? http.getRemoteAddr() : forwarded.split(",")[0].trim();
        return ip==null?"":ip;
    }
    private static String blankToNull(String s) { return s==null||s.isBlank()?null:s.trim(); }

    @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<Object> invalid(MethodArgumentNotValidException e) {
        var field=e.getBindingResult().getFieldError();
        String name=field==null?"":field.getField();
        String message=switch (name) {
            case "propertyName" -> "Enter your property's name";
            case "phone" -> "Enter a valid mobile or WhatsApp number";
            case "city" -> "Enter the city or area your property is in";
            case "email" -> "Enter a valid email, or leave it blank";
            case "rooms" -> "Rooms should be a number from 1 to 1000";
            default -> "Please check the form and try again";
        };
        return ResponseEntity.badRequest().body(Map.of("message",message));
    }
    @ExceptionHandler(HttpMessageNotReadableException.class) ResponseEntity<Object> unreadable() {
        return ResponseEntity.badRequest().body(Map.of("message","Please check the form and try again"));
    }

    public record PropertyLeadRequest(
        @NotBlank @Size(max=120) String propertyName,
        @Size(max=120) String ownerName,
        @NotBlank @Pattern(regexp="^[+0-9() .-]{7,24}$") String phone,
        @Email @Size(max=254) String email,
        @NotBlank @Size(max=80) String city,
        @Min(1) @Max(1000) Integer rooms,
        @Size(max=500) String listingUrl,
        @Pattern(regexp="^(YOUTUBE|INSTAGRAM|REFERRAL|PARTNER|GOOGLE|OTHER)$") String source,
        @Size(max=40) @Pattern(regexp="^[A-Za-z0-9_.-]*$") String referralCode,
        @Size(max=80) String utmSource,
        @Size(max=80) String utmCampaign,
        /** Honeypot: hidden from people, so only bots fill it. */
        @Size(max=200) String website) { }
}
