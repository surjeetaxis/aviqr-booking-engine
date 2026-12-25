package in.aviqr.booking.data;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** A hotel or homestay owner asking for a free booking page. */
@Entity
@Table(name="ota_property_leads")
public class OtaPropertyLead {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="property_name", nullable=false) private String propertyName;
    @Column(name="owner_name") private String ownerName;
    @Column(name="phone", nullable=false) private String phone;
    @Column(name="email") private String email;
    @Column(name="city", nullable=false) private String city;
    @Column(name="rooms") private Integer rooms;
    @Column(name="listing_url") private String listingUrl;
    @Column(name="source") private String source;
    @Column(name="referral_code") private String referralCode;
    @Column(name="utm_source") private String utmSource;
    @Column(name="utm_campaign") private String utmCampaign;
    @Column(name="user_agent") private String userAgent;
    @Column(name="status", nullable=false) private String status;
    @Column(name="created_at", nullable=false) private Instant createdAt;
    protected OtaPropertyLead() { }
    public OtaPropertyLead(String propertyName, String ownerName, String phone, String email, String city, Integer rooms, String listingUrl,
            String source, String referralCode, String utmSource, String utmCampaign, String userAgent) {
        this.propertyName=propertyName; this.ownerName=ownerName; this.phone=phone; this.email=email; this.city=city; this.rooms=rooms;
        this.listingUrl=listingUrl; this.source=source; this.referralCode=referralCode; this.utmSource=utmSource; this.utmCampaign=utmCampaign;
        this.userAgent=userAgent; this.status="NEW"; this.createdAt=Instant.now();
    }
    public String getPropertyName(){return propertyName;} public String getOwnerName(){return ownerName;} public String getPhone(){return phone;}
    public String getEmail(){return email;} public String getCity(){return city;} public Integer getRooms(){return rooms;}
    public String getListingUrl(){return listingUrl;} public String getSource(){return source;} public String getReferralCode(){return referralCode;}
    public String getUtmSource(){return utmSource;} public String getUtmCampaign(){return utmCampaign;} public String getUserAgent(){return userAgent;}
    public String getStatus(){return status;} public java.time.Instant getCreatedAt(){return createdAt;}
}
