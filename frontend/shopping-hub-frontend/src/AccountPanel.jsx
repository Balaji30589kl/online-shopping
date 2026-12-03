import { useEffect, useState } from 'react';
import api, { getErrorMessage } from './api';
import { formatDate } from './format';
import { card, button } from './styles';

/** Shows the logged-in user's profile (GET /api/users/me) and a logout button. */
function AccountPanel({ onLogout }) {
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api
      .get('/users/me')
      .then((res) => setProfile(res.data))
      .catch((err) => setError(getErrorMessage(err, 'Failed to load profile')));
  }, []);

  const row = (label, value) => (
    <div style={{ display: 'flex', padding: '12px 0', borderBottom: '1px solid #f1f3f5' }}>
      <span style={{ width: '140px', color: '#6c757d', fontWeight: '500' }}>{label}</span>
      <span style={{ color: '#212529', fontWeight: '600' }}>{value}</span>
    </div>
  );

  return (
    <div style={{ ...card, maxWidth: '520px' }}>
      <h3 style={{ marginTop: 0 }}>My Account</h3>
      {error && <p style={{ color: '#dc3545' }}>{error}</p>}
      {!profile && !error && <p style={{ color: '#6c757d' }}>Loading...</p>}
      {profile && (
        <div style={{ marginBottom: '24px' }}>
          {row('Username', profile.username)}
          {row('Email', profile.email)}
          {row('Role', profile.role)}
          {profile.createdAt && row('Member since', formatDate(profile.createdAt))}
        </div>
      )}
      <button onClick={onLogout} style={button('#dc3545')}>
        Logout
      </button>
    </div>
  );
}

export default AccountPanel;
