-- Hotel and homestay owners asking for a free booking page from /start. Read by the owner in the database.
CREATE TABLE ota_property_leads (
    id UUID PRIMARY KEY,
    property_name VARCHAR(120) NOT NULL,
    owner_name VARCHAR(120),
    phone VARCHAR(24) NOT NULL,
    email VARCHAR(254),
    city VARCHAR(80) NOT NULL,
    rooms INTEGER,
    listing_url VARCHAR(500),
    source VARCHAR(16),
    referral_code VARCHAR(40),
    utm_source VARCHAR(80),
    utm_campaign VARCHAR(80),
    user_agent VARCHAR(300),
    status VARCHAR(16) NOT NULL DEFAULT 'NEW',
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_ota_property_lead_created ON ota_property_leads(created_at DESC);
