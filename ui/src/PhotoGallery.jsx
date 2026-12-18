import React, { useEffect, useState } from 'react';

/** Hotel-provided room photos as a full-screen gallery: arrows/thumbnails to move, Esc or
 *  a click outside to close. Photos that fail to load are skipped rather than shown broken. */
export default function PhotoGallery({ title, photos, start = 0, onClose }) {
  const [broken, setBroken] = useState([]);
  const list = photos.filter((p) => !broken.includes(p));
  const [index, setIndex] = useState(Math.min(start, Math.max(0, list.length - 1)));
  const at = list.length ? ((index % list.length) + list.length) % list.length : 0;
  const go = (step) => setIndex((i) => i + step);

  useEffect(() => {
    const onKey = (e) => {
      if (e.key === 'Escape') onClose();
      else if (e.key === 'ArrowRight') go(1);
      else if (e.key === 'ArrowLeft') go(-1);
    };
    window.addEventListener('keydown', onKey);
    const overflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => { window.removeEventListener('keydown', onKey); document.body.style.overflow = overflow; };
  }, [onClose]);

  useEffect(() => { if (!list.length) onClose(); }, [list.length, onClose]);
  if (!list.length) return null;

  return (
    <div className="tour-overlay" onClick={onClose}>
      <section className="tour-dialog gallery-dialog" role="dialog" aria-modal="true" aria-label={`Photos of ${title}`} onClick={(e) => e.stopPropagation()}>
        <header className="tour-head">
          <div><span className="eyebrow">Photo {at + 1} of {list.length}</span><h3>{title}</h3></div>
          <button className="icon-btn" onClick={onClose} aria-label="Close photos">×</button>
        </header>
        <div className="gallery-stage">
          <img src={list[at]} alt={`${title}, photo ${at + 1}`} referrerPolicy="no-referrer"
            onError={() => setBroken((b) => [...b, list[at]])} />
          {list.length > 1 && <>
            <button className="gallery-nav prev" onClick={() => go(-1)} aria-label="Previous photo">‹</button>
            <button className="gallery-nav next" onClick={() => go(1)} aria-label="Next photo">›</button>
          </>}
        </div>
        {list.length > 1 && (
          <div className="gallery-thumbs">
            {list.map((p, i) => (
              <button key={p} className={i === at ? 'on' : ''} onClick={() => setIndex(i)} aria-label={`Show photo ${i + 1}`}>
                <img src={p} alt="" loading="lazy" referrerPolicy="no-referrer" onError={() => setBroken((b) => [...b, p])} />
              </button>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}

/** First photo across the property's room types, for the page's hero image. */
export const coverPhoto = (roomTypes) =>
  (Array.isArray(roomTypes) ? roomTypes : []).flatMap((rt) => rt.photos || []).find(Boolean) || null;
