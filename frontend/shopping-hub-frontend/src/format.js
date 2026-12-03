const inr = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });

/** 2499 -> "₹2,499.00" */
export const formatPrice = (value) => inr.format(Number(value || 0));

export const formatDate = (value) =>
  new Date(value).toLocaleString('en-IN', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });

/** Inline SVG used when a product has no image or its URL fails - works offline, no extra request. */
export const PLACEHOLDER_IMG =
  'data:image/svg+xml;utf8,' +
  encodeURIComponent(
    '<svg xmlns="http://www.w3.org/2000/svg" width="300" height="200" viewBox="0 0 300 200">' +
      '<rect width="300" height="200" fill="#f1f3f5"/>' +
      '<text x="150" y="108" font-family="Arial" font-size="18" fill="#adb5bd" text-anchor="middle">No Image</text>' +
      '</svg>'
  );

/** onError handler for <img>: swap to the placeholder once (guarding against an error loop). */
export const handleImageError = (e) => {
  e.currentTarget.onerror = null;
  e.currentTarget.src = PLACEHOLDER_IMG;
};
