import { useCallback, useEffect, useState } from 'react';
import api, { getErrorMessage } from './api';
import { getUsername, logout } from './authUtils';
import { formatDate, formatPrice } from './format';
import { STATUS_COLORS, badge, button, card, tabButton, table, td, th } from './styles';

const ADMIN_COLOR = '#6f42c1';

// Mirrors the backend state machine (OrderStatus.java) so the UI only offers legal moves.
const NEXT_STATUSES = {
  PENDING: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['SHIPPED', 'CANCELLED'],
  SHIPPED: ['DELIVERED'],
  DELIVERED: [],
  CANCELLED: [],
};

function StatCard({ icon, label, value }) {
  return (
    <div style={{ ...card, display: 'flex', alignItems: 'center', gap: '16px' }}>
      <div style={{ fontSize: '36px' }}>{icon}</div>
      <div>
        <div style={{ color: '#6c757d', fontSize: '13px', fontWeight: '500' }}>{label}</div>
        <div style={{ fontSize: '26px', fontWeight: '700', color: '#1a1a1a' }}>{value}</div>
      </div>
    </div>
  );
}

function Overview() {
  const [stats, setStats] = useState(null);

  useEffect(() => {
    api
      .get('/admin/stats')
      .then((res) => setStats(res.data))
      .catch((err) => alert(getErrorMessage(err, 'Failed to load statistics')));
  }, []);

  if (!stats) return <p style={{ color: '#6c757d' }}>Loading statistics...</p>;

  const maxCount = Math.max(1, ...Object.values(stats.ordersByStatus));

  return (
    <div>
      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
          gap: '16px',
          marginBottom: '24px',
        }}
      >
        <StatCard icon="💰" label="Revenue (excl. cancelled)" value={formatPrice(stats.totalRevenue)} />
        <StatCard icon="🧾" label="Total orders" value={stats.totalOrders} />
        <StatCard icon="📦" label="Products listed" value={stats.activeProducts} />
        <StatCard icon="🛍️" label="Customers" value={stats.customers} />
        <StatCard icon="🏪" label="Sellers" value={stats.sellers} />
        <StatCard icon="👥" label="All accounts" value={stats.totalUsers} />
      </div>

      <div style={card}>
        <h3 style={{ marginTop: 0 }}>Orders by status</h3>
        {Object.entries(stats.ordersByStatus).map(([status, count]) => (
          <div key={status} style={{ display: 'flex', alignItems: 'center', gap: '12px', margin: '10px 0' }}>
            <span style={{ width: '110px', fontWeight: '600', fontSize: '13px' }}>{status}</span>
            <div style={{ flex: 1, background: '#f1f3f5', borderRadius: '6px', height: '14px' }}>
              <div
                style={{
                  width: `${(count / maxCount) * 100}%`,
                  background: STATUS_COLORS[status],
                  height: '100%',
                  borderRadius: '6px',
                  transition: 'width 0.4s ease',
                }}
              />
            </div>
            <span style={{ width: '40px', textAlign: 'right', fontWeight: '600' }}>{count}</span>
          </div>
        ))}
      </div>
    </div>
  );
}

function OrdersAdmin() {
  const [orders, setOrders] = useState([]);
  const [filter, setFilter] = useState('');
  const [expanded, setExpanded] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    api
      .get('/orders')
      .then((res) => setOrders(res.data))
      .catch((err) => alert(getErrorMessage(err, 'Failed to load orders')))
      .finally(() => setLoading(false));
  }, []);

  const changeStatus = async (orderId, status) => {
    if (status === 'CANCELLED' && !window.confirm(`Cancel order #${orderId}? Stock will be restored.`)) return;
    try {
      const { data } = await api.put(`/orders/${orderId}/status`, { status });
      setOrders((prev) => prev.map((o) => (o.id === orderId ? data : o)));
    } catch (err) {
      alert(getErrorMessage(err, 'Failed to update status'));
    }
  };

  const visible = filter ? orders.filter((o) => o.status === filter) : orders;

  if (loading) return <p style={{ color: '#6c757d' }}>Loading orders...</p>;

  return (
    <div style={{ ...card, overflowX: 'auto' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: '12px' }}>
        <h3 style={{ margin: 0 }}>All orders ({visible.length})</h3>
        <select
          value={filter}
          onChange={(e) => setFilter(e.target.value)}
          style={{ padding: '8px 12px', borderRadius: '8px', border: '2px solid #e9ecef' }}
        >
          <option value="">All statuses</option>
          {Object.keys(NEXT_STATUSES).map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
      </div>
      {visible.length === 0 ? (
        <p style={{ color: '#6c757d' }}>No orders.</p>
      ) : (
        <table style={table}>
          <thead>
            <tr>
              <th style={th}>Order</th>
              <th style={th}>Customer</th>
              <th style={th}>Date</th>
              <th style={th}>Items</th>
              <th style={th}>Total</th>
              <th style={th}>Status</th>
              <th style={th}>Actions</th>
            </tr>
          </thead>
          <tbody>
            {visible.map((o) => (
              <tr key={o.id}>
                <td style={td}>#{o.id}</td>
                <td style={td}>{o.username}</td>
                <td style={td}>{formatDate(o.orderDate)}</td>
                <td style={td}>
                  <button
                    onClick={() => setExpanded(expanded === o.id ? null : o.id)}
                    style={{ background: 'none', border: 'none', color: '#007bff', cursor: 'pointer', padding: 0 }}
                  >
                    {o.items.length} item(s) {expanded === o.id ? '▲' : '▼'}
                  </button>
                  {expanded === o.id && (
                    <ul style={{ margin: '8px 0 0', paddingLeft: '18px', color: '#495057' }}>
                      {o.items.map((i) => (
                        <li key={i.id}>
                          {i.name} × {i.quantity} @ {formatPrice(i.price)}
                        </li>
                      ))}
                      <li style={{ listStyle: 'none', marginTop: '6px', color: '#6c757d' }}>
                        Ship to: {o.shippingAddress}
                      </li>
                    </ul>
                  )}
                </td>
                <td style={td}>{formatPrice(o.totalAmount)}</td>
                <td style={td}>
                  <span style={badge(STATUS_COLORS[o.status])}>{o.status}</span>
                </td>
                <td style={td}>
                  <div style={{ display: 'flex', gap: '6px', flexWrap: 'wrap' }}>
                    {NEXT_STATUSES[o.status].map((next) => (
                      <button
                        key={next}
                        onClick={() => changeStatus(o.id, next)}
                        style={button(STATUS_COLORS[next], next === 'CANCELLED')}
                      >
                        {next === 'CANCELLED' ? 'Cancel' : `Mark ${next.toLowerCase()}`}
                      </button>
                    ))}
                    {NEXT_STATUSES[o.status].length === 0 && <span style={{ color: '#adb5bd' }}>—</span>}
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}

function ProductsAdmin() {
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);

  const load = useCallback(() => {
    setLoading(true);
    api
      .get('/products')
      .then((res) => setProducts(res.data))
      .catch((err) => alert(getErrorMessage(err, 'Failed to load products')))
      .finally(() => setLoading(false));
  }, []);

  useEffect(load, [load]);

  const remove = async (p) => {
    if (!window.confirm(`Remove "${p.name}" from the catalogue?`)) return;
    try {
      await api.delete(`/products/${p.id}`);
      load();
    } catch (err) {
      alert(getErrorMessage(err, 'Failed to remove product'));
    }
  };

  if (loading) return <p style={{ color: '#6c757d' }}>Loading products...</p>;

  return (
    <div style={{ ...card, overflowX: 'auto' }}>
      <h3 style={{ marginTop: 0 }}>Product moderation ({products.length})</h3>
      <table style={table}>
        <thead>
          <tr>
            <th style={th}>ID</th>
            <th style={th}>Product</th>
            <th style={th}>Category</th>
            <th style={th}>Price</th>
            <th style={th}>Stock</th>
            <th style={th}>Seller ID</th>
            <th style={th}>Actions</th>
          </tr>
        </thead>
        <tbody>
          {products.map((p) => (
            <tr key={p.id}>
              <td style={td}>{p.id}</td>
              <td style={td}>{p.name}</td>
              <td style={td}>{p.category}</td>
              <td style={td}>{formatPrice(p.price)}</td>
              <td style={{ ...td, color: p.stock === 0 ? '#dc3545' : td.color, fontWeight: '600' }}>{p.stock}</td>
              <td style={td}>{p.sellerId}</td>
              <td style={td}>
                <button onClick={() => remove(p)} style={button('#dc3545', true)}>
                  Remove
                </button>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function UsersAdmin() {
  const [users, setUsers] = useState([]);

  useEffect(() => {
    api
      .get('/admin/users')
      .then((res) => setUsers(res.data))
      .catch((err) => alert(getErrorMessage(err, 'Failed to load users')));
  }, []);

  const roleColor = { ADMIN: ADMIN_COLOR, SELLER: '#28a745', USER: '#007bff' };

  return (
    <div style={{ ...card, overflowX: 'auto' }}>
      <h3 style={{ marginTop: 0 }}>Registered users ({users.length})</h3>
      <table style={table}>
        <thead>
          <tr>
            <th style={th}>ID</th>
            <th style={th}>Username</th>
            <th style={th}>Email</th>
            <th style={th}>Role</th>
            <th style={th}>Joined</th>
          </tr>
        </thead>
        <tbody>
          {users.map((u) => (
            <tr key={u.id}>
              <td style={td}>{u.id}</td>
              <td style={td}>{u.username}</td>
              <td style={td}>{u.email}</td>
              <td style={td}>
                <span style={badge(roleColor[u.role])}>{u.role}</span>
              </td>
              <td style={td}>{u.createdAt ? formatDate(u.createdAt) : '—'}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

const TABS = [
  { id: 'overview', label: '📊 Overview', component: Overview },
  { id: 'orders', label: '🧾 Orders', component: OrdersAdmin },
  { id: 'products', label: '📦 Products', component: ProductsAdmin },
  { id: 'users', label: '👥 Users', component: UsersAdmin },
];

function AdminDashboard({ onLogout }) {
  const [activeTab, setActiveTab] = useState('overview');
  const username = getUsername();
  const Active = TABS.find((t) => t.id === activeTab).component;

  const handleLogout = () => {
    logout();
    if (onLogout) onLogout();
  };

  return (
    <div style={{ maxWidth: '1200px', margin: '0 auto', padding: '20px' }}>
      <header
        style={{
          marginBottom: '24px',
          paddingBottom: '16px',
          borderBottom: `2px solid ${ADMIN_COLOR}`,
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: '12px',
        }}
      >
        <div>
          <h2 style={{ margin: '0 0 6px', fontSize: '32px', display: 'flex', alignItems: 'center', gap: '10px' }}>
            <span>⚙️</span> Admin Dashboard
          </h2>
          <p style={{ margin: 0, color: '#6c757d' }}>
            Welcome, <strong style={{ color: '#495057' }}>{username}</strong>. Monitor the platform, move orders through
            their lifecycle and moderate listings.
          </p>
        </div>
        <button onClick={handleLogout} style={button('#dc3545')}>
          Logout
        </button>
      </header>

      <nav style={{ display: 'flex', gap: '8px', borderBottom: '2px solid #e9ecef', marginBottom: '24px' }}>
        {TABS.map((t) => (
          <button key={t.id} onClick={() => setActiveTab(t.id)} style={tabButton(activeTab === t.id, ADMIN_COLOR)}>
            {t.label}
          </button>
        ))}
      </nav>

      <Active />
    </div>
  );
}

export default AdminDashboard;
