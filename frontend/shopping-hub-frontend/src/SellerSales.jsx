import { useEffect, useState } from 'react';
import api, { getErrorMessage } from './api';
import { formatDate, formatPrice } from './format';
import { STATUS_COLORS, badge, card, table, td, th } from './styles';

/** Seller's sales report: every order line containing one of their products. */
function SellerSales() {
  const [sales, setSales] = useState([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api
      .get('/orders/sales')
      .then((res) => setSales(res.data))
      .catch((err) => alert(getErrorMessage(err, 'Failed to load sales')))
      .finally(() => setLoading(false));
  }, []);

  const valid = sales.filter((s) => s.status !== 'CANCELLED');
  const units = valid.reduce((sum, s) => sum + s.quantity, 0);
  const revenue = valid.reduce((sum, s) => sum + Number(s.subtotal), 0);

  const stat = (label, value) => (
    <div style={{ ...card, flex: '1 1 200px' }}>
      <div style={{ color: '#6c757d', fontSize: '13px', fontWeight: '500' }}>{label}</div>
      <div style={{ fontSize: '28px', fontWeight: '700', marginTop: '6px' }}>{value}</div>
    </div>
  );

  if (loading) return <p style={{ color: '#6c757d' }}>Loading sales...</p>;

  return (
    <div>
      <div style={{ display: 'flex', gap: '16px', flexWrap: 'wrap', marginBottom: '24px' }}>
        {stat('Orders with my products', new Set(valid.map((s) => s.orderId)).size)}
        {stat('Units sold', units)}
        {stat('Revenue', formatPrice(revenue))}
      </div>

      <div style={{ ...card, overflowX: 'auto' }}>
        <h3 style={{ marginTop: 0 }}>Sales</h3>
        {sales.length === 0 ? (
          <p style={{ color: '#6c757d' }}>No sales yet. Orders for your products will appear here.</p>
        ) : (
          <table style={table}>
            <thead>
              <tr>
                <th style={th}>Order</th>
                <th style={th}>Date</th>
                <th style={th}>Product</th>
                <th style={th}>Qty</th>
                <th style={th}>Unit price</th>
                <th style={th}>Subtotal</th>
                <th style={th}>Status</th>
              </tr>
            </thead>
            <tbody>
              {sales.map((s) => (
                <tr key={`${s.orderId}-${s.productId}`}>
                  <td style={td}>#{s.orderId}</td>
                  <td style={td}>{formatDate(s.orderDate)}</td>
                  <td style={td}>{s.productName}</td>
                  <td style={td}>{s.quantity}</td>
                  <td style={td}>{formatPrice(s.price)}</td>
                  <td style={td}>{formatPrice(s.subtotal)}</td>
                  <td style={td}>
                    <span style={badge(STATUS_COLORS[s.status])}>{s.status}</span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}

export default SellerSales;
