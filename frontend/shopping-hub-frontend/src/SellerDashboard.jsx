import { useState } from 'react';
import { getUsername, logout } from './authUtils';
import AccountPanel from './AccountPanel';
import SellerSales from './SellerSales';
import SellerProductList from './SellerProductList';

function SellerDashboard({ onLogout }) {
  const [activeTab, setActiveTab] = useState('products'); // New state for tab management
  const username = getUsername();

  const handleLogout = () => {
    logout();
    if (onLogout) {
      onLogout();
    }
  };

  return (
    <div style={{ padding: '20px', fontFamily: 'Arial, sans-serif' }}>
      <header style={{ borderBottom: '2px solid #28a745', paddingBottom: '10px', marginBottom: '20px' }}>
        <h2>Seller Dashboard</h2>
        <p>Welcome, <strong>{username}</strong>! Manage your products and orders here.</p>
      </header>

      {/* Navigation Tabs */}
      <div style={{ 
        marginBottom: '24px', 
        borderBottom: '2px solid #e9ecef',
        display: 'flex',
        gap: '8px',
        paddingBottom: '4px'
      }}>
        <button 
          onClick={() => setActiveTab('products')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'products' ? '#28a745' : 'transparent',
            color: activeTab === 'products' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'products' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'products' ? '0 -2px 8px rgba(40, 167, 69, 0.2)' : 'none',
            transform: activeTab === 'products' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'products') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#28a745';
            }
          }}
          onMouseLeave={(e) => {
            if (activeTab !== 'products') {
              e.currentTarget.style.backgroundColor = 'transparent';
              e.currentTarget.style.color = '#495057';
            }
          }}
        >
          My Products
        </button>
        <button 
          onClick={() => setActiveTab('orders')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'orders' ? '#28a745' : 'transparent',
            color: activeTab === 'orders' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'orders' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'orders' ? '0 -2px 8px rgba(40, 167, 69, 0.2)' : 'none',
            transform: activeTab === 'orders' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'orders') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#28a745';
            }
          }}
          onMouseLeave={(e) => {
            if (activeTab !== 'orders') {
              e.currentTarget.style.backgroundColor = 'transparent';
              e.currentTarget.style.color = '#495057';
            }
          }}
        >
          Orders & Sales
        </button>
        <button 
          onClick={() => setActiveTab('account')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'account' ? '#28a745' : 'transparent',
            color: activeTab === 'account' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'account' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'account' ? '0 -2px 8px rgba(40, 167, 69, 0.2)' : 'none',
            transform: activeTab === 'account' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'account') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#28a745';
            }
          }}
          onMouseLeave={(e) => {
            if (activeTab !== 'account') {
              e.currentTarget.style.backgroundColor = 'transparent';
              e.currentTarget.style.color = '#495057';
            }
          }}
        >
          Account
        </button>
      </div>

      {/* Tab Content */}
      {activeTab === 'products' && (
        <SellerProductList />
      )}

      {activeTab === 'orders' && <SellerSales />}

      {activeTab === 'account' && <AccountPanel onLogout={handleLogout} />}
    </div>
  );
}

export default SellerDashboard;
