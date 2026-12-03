// Small shared style tokens so the new screens match the existing look (white cards, soft borders).

export const STATUS_COLORS = {
  PENDING: '#ffc107',
  CONFIRMED: '#17a2b8',
  SHIPPED: '#007bff',
  DELIVERED: '#28a745',
  CANCELLED: '#dc3545',
};

export const card = {
  backgroundColor: 'white',
  border: '1px solid #e9ecef',
  borderRadius: '12px',
  boxShadow: '0 2px 8px rgba(0,0,0,0.06)',
  padding: '24px',
};

export const table = { width: '100%', borderCollapse: 'collapse', fontSize: '14px' };

export const th = {
  textAlign: 'left',
  padding: '12px',
  borderBottom: '2px solid #e9ecef',
  color: '#6c757d',
  fontSize: '12px',
  textTransform: 'uppercase',
  letterSpacing: '0.5px',
  whiteSpace: 'nowrap',
};

export const td = { padding: '12px', borderBottom: '1px solid #f1f3f5', color: '#343a40', verticalAlign: 'top' };

export const badge = (color) => ({
  display: 'inline-block',
  padding: '4px 10px',
  borderRadius: '999px',
  backgroundColor: color,
  color: 'white',
  fontSize: '12px',
  fontWeight: '600',
});

export const tabButton = (active, color) => ({
  padding: '12px 24px',
  backgroundColor: active ? color : 'transparent',
  color: active ? 'white' : '#495057',
  border: 'none',
  borderRadius: '8px 8px 0 0',
  cursor: 'pointer',
  fontSize: '15px',
  fontWeight: active ? '600' : '500',
  transition: 'all 0.2s ease',
});

export const button = (color, outline = false) => ({
  padding: '8px 14px',
  backgroundColor: outline ? 'white' : color,
  color: outline ? color : 'white',
  border: `2px solid ${color}`,
  borderRadius: '8px',
  fontSize: '13px',
  fontWeight: '600',
  cursor: 'pointer',
});
