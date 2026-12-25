import React, { useEffect, useState } from 'react';
import { api } from './api.js';

const SOURCES = [['', 'Choose one'], ['YOUTUBE', 'YouTube'], ['INSTAGRAM', 'Instagram'], ['REFERRAL', 'A friend or referral'], ['PARTNER', 'A partner'], ['GOOGLE', 'Google'], ['OTHER', 'Other']];
const CODES = ['+91', '+1', '+44', '+971', '+65', '+61', '+49', '+33'];

/** ?ref=, utm_source and utm_campaign from the address, whether they sit before or after the #. */
function linkParams() {
  const q = new URLSearchParams(window.location.search);
  const inHash = window.location.hash.split('?')[1];
  if (inHash) new URLSearchParams(inHash).forEach((v, k) => { if (!q.has(k)) q.set(k, v); });
  const clean = (v, max) => (v || '').trim().slice(0, max);
  return { ref: clean(q.get('ref'), 40).replace(/[^A-Za-z0-9_.-]/g, ''), utmSource: clean(q.get('utm_source'), 80), utmCampaign: clean(q.get('utm_campaign'), 80) };
}

/** Self-serve page for hotel and homestay owners to ask for a free direct booking page. */
export default function Start() {
  const [link] = useState(linkParams);
  const [form, setForm] = useState({
    propertyName: '', ownerName: '', code: '+91', phone: '', email: '', city: '', rooms: '', listingUrl: '',
    source: link.utmSource.toLowerCase().includes('youtube') ? 'YOUTUBE' : link.utmSource.toLowerCase().includes('instagram') ? 'INSTAGRAM' : link.ref ? 'REFERRAL' : '',
    referralCode: link.ref, website: '',
  });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [sent, setSent] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  useEffect(() => {
    document.title = 'Free booking page for your hotel or homestay · AviQR';
    window.scrollTo(0, 0);
  }, []);

  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      await api.propertyLead({
        propertyName: form.propertyName.trim(), ownerName: form.ownerName.trim() || null, phone: `${form.code} ${form.phone.trim()}`,
        email: form.email.trim() || null, city: form.city.trim(), rooms: form.rooms ? Number(form.rooms) : null,
        listingUrl: form.listingUrl.trim() || null, source: form.source || null, referralCode: form.referralCode.trim() || null,
        utmSource: link.utmSource || null, utmCampaign: link.utmCampaign || null, website: form.website,
      });
      setSent(true);
      window.scrollTo(0, 0);
    } catch (err) {
      setError(err.message && err.message !== 'Request failed' ? err.message : "That didn't go through. Please try again in a minute.");
    } finally {
      setBusy(false);
    }
  }

  if (sent) {
    return (
      <div className="checkout-page">
        <div className="confirm-page">
          <div className="check">✓</div>
          <span className="eyebrow">REQUEST RECEIVED</span>
          <h1>Thanks — we'll WhatsApp or call you within a day with your sample page.</h1>
          <p className="muted">We'll build it from {form.propertyName.trim() || 'your property'}'s public photos and prices, so you can see it before deciding anything.</p>
          <div className="row-actions"><a className="secondary" href="/">See AviQR Stays</a></div>
        </div>
      </div>
    );
  }

  return (
    <div className="start-page">
      <section className="start-hero">
        <span className="eyebrow">FOR HOTELS AND HOMESTAYS</span>
        <h1>Your own booking page, <em>free</em>.</h1>
        <p>Guests see your rooms, prices and live availability, and book straight with you. No OTA commission on those bookings.</p>
        <a className="primary" href="#start-form" onClick={(e) => { e.preventDefault(); document.getElementById('start-form')?.scrollIntoView({ behavior: 'smooth' }); }}>Get my free booking page</a>
      </section>

      <section className="start-benefits" aria-label="What you get">
        <ul>
          <li><b>In your own colours</b><span>Room photos, prices and live availability on a page that looks like your property.</span></li>
          <li><b>Guests book direct</b><span>Bookings come straight to you, not through an OTA, so there's no OTA commission on them.</span></li>
          <li><b>One link to share</b><span>Put it in your Instagram bio or send it in WhatsApp replies when guests ask for rates.</span></li>
          <li><b>Payment at your property</b><span>Guests book with their name and phone and pay you when they arrive.</span></li>
        </ul>
      </section>

      <section className="start-steps">
        <h2>How it works</h2>
        <ol>
          <li><b>Tell us about your property</b><span>Fill in the short form below. It takes a minute.</span></li>
          <li><b>We build a sample page</b><span>From your public photos and prices, so you see it before you decide.</span></li>
          <li><b>Share your link</b><span>If you like it, it moves to your own login and you set your rates, photos and cancellation policy.</span></li>
        </ol>
      </section>

      <form id="start-form" className="co-card start-form" onSubmit={submit}>
        <div className="co-card-head">Get your free booking page</div>
        <div className="co-card-body form-grid">
          <label className="field full">Property name *<input required maxLength={120} value={form.propertyName} onChange={set('propertyName')} placeholder="e.g. Hill View Homestay" /></label>
          <label className="field">Your name <small>(optional)</small><input maxLength={120} autoComplete="name" value={form.ownerName} onChange={set('ownerName')} /></label>
          <label className="field">Phone / WhatsApp *
            <span className="phone">
              <select value={form.code} onChange={set('code')} aria-label="Country code">{CODES.map((c) => <option key={c}>{c}</option>)}</select>
              <input required type="tel" inputMode="tel" maxLength={18} pattern="[0-9() .\-]{6,18}" autoComplete="tel-national" value={form.phone} onChange={set('phone')} placeholder="98765 43210" />
            </span>
          </label>
          <label className="field">City or area *<input required maxLength={80} value={form.city} onChange={set('city')} placeholder="e.g. Coorg, Manali" /></label>
          <label className="field">Rooms <small>(optional)</small><input type="number" inputMode="numeric" min={1} max={1000} value={form.rooms} onChange={set('rooms')} /></label>
          <label className="field">Email <small>(optional)</small><input type="email" maxLength={254} autoComplete="email" value={form.email} onChange={set('email')} /></label>
          <label className="field">How did you hear about us?<select value={form.source} onChange={set('source')}>{SOURCES.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select></label>
          <label className="field full">Instagram, Airbnb, Booking.com or website link <small>(optional)</small>
            <input maxLength={500} inputMode="url" value={form.listingUrl} onChange={set('listingUrl')} placeholder="So we can use your photos and prices for the sample" />
          </label>
          <label className="field">Referral code <small>(optional)</small><input maxLength={40} pattern="[A-Za-z0-9_.\-]*" value={form.referralCode} onChange={set('referralCode')} /></label>
          <label className="start-hp" aria-hidden="true">Website<input tabIndex={-1} autoComplete="off" value={form.website} onChange={set('website')} /></label>
          <p className="muted small full">We'll call or WhatsApp you about your booking page. No spam.</p>
          {error && <p className="note warn full">{error}</p>}
          <div className="full"><button className="primary wide" type="submit" disabled={busy}>{busy ? 'Sending…' : 'Get my free booking page'}</button></div>
        </div>
      </form>
    </div>
  );
}
