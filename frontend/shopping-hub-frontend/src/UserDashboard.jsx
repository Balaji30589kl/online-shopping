import { useState } from 'react';
import { getUsername, logout } from './authUtils';
import AccountPanel from './AccountPanel';
import ProductList from './ProductList';
import Cart from './Cart';
import Checkout from './Checkout';
import OrderHistory from './OrderHistory';

function UserDashboard({ onLogout }) {
  const [activeTab, setActiveTab] = useState('browse');
  const username = getUsername();

  const handleLogout = () => {
    logout();
    if (onLogout) {
      onLogout();
    }
  };

  const handleCheckout = () => {
    setActiveTab('checkout');
  };

  const handleOrderPlaced = () => {
    setActiveTab('orders');
  };

  return (
    <div style={{ padding: '20px', fontFamily: 'Arial, sans-serif' }}>
      <header style={{ borderBottom: '2px solid #007bff', paddingBottom: '10px', marginBottom: '20px' }}>
        <h2>User Dashboard</h2>
        <p>Welcome, <strong>{username}</strong>! Browse and shop for products.</p>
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
          onClick={() => setActiveTab('browse')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'browse' ? '#007bff' : 'transparent',
            color: activeTab === 'browse' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'browse' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'browse' ? '0 -2px 8px rgba(0, 123, 255, 0.2)' : 'none',
            transform: activeTab === 'browse' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'browse') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#007bff';
            }
          }}
          onMouseLeave={(e) => {
            if (activeTab !== 'browse') {
              e.currentTarget.style.backgroundColor = 'transparent';
              e.currentTarget.style.color = '#495057';
            }
          }}
        >
          Browse Products
        </button>
        <button 
          onClick={() => setActiveTab('cart')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'cart' ? '#007bff' : 'transparent',
            color: activeTab === 'cart' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'cart' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'cart' ? '0 -2px 8px rgba(0, 123, 255, 0.2)' : 'none',
            transform: activeTab === 'cart' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'cart') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#007bff';
            }
          }}
          onMouseLeave={(e) => {
            if (activeTab !== 'cart') {
              e.currentTarget.style.backgroundColor = 'transparent';
              e.currentTarget.style.color = '#495057';
            }
          }}
        >
          My Cart
        </button>
        <button 
          onClick={() => setActiveTab('checkout')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'checkout' ? '#007bff' : 'transparent',
            color: activeTab === 'checkout' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'checkout' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'checkout' ? '0 -2px 8px rgba(0, 123, 255, 0.2)' : 'none',
            transform: activeTab === 'checkout' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'checkout') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#007bff';
            }
          }}
          onMouseLeave={(e) => {
            if (activeTab !== 'checkout') {
              e.currentTarget.style.backgroundColor = 'transparent';
              e.currentTarget.style.color = '#495057';
            }
          }}
        >
          Checkout
        </button>
        <button 
          onClick={() => setActiveTab('orders')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'orders' ? '#007bff' : 'transparent',
            color: activeTab === 'orders' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'orders' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'orders' ? '0 -2px 8px rgba(0, 123, 255, 0.2)' : 'none',
            transform: activeTab === 'orders' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'orders') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#007bff';
            }
          }}
          onMouseLeave={(e) => {
            if (activeTab !== 'orders') {
              e.currentTarget.style.backgroundColor = 'transparent';
              e.currentTarget.style.color = '#495057';
            }
          }}
        >
          My Orders
        </button>
        <button 
          onClick={() => setActiveTab('account')}
          style={{ 
            padding: '12px 24px', 
            backgroundColor: activeTab === 'account' ? '#007bff' : 'transparent',
            color: activeTab === 'account' ? 'white' : '#495057',
            border: 'none',
            borderRadius: '8px 8px 0 0',
            cursor: 'pointer',
            fontWeight: activeTab === 'account' ? '600' : '500',
            fontSize: '15px',
            transition: 'all 0.2s ease',
            boxShadow: activeTab === 'account' ? '0 -2px 8px rgba(0, 123, 255, 0.2)' : 'none',
            transform: activeTab === 'account' ? 'translateY(-2px)' : 'none'
          }}
          onMouseEnter={(e) => {
            if (activeTab !== 'account') {
              e.currentTarget.style.backgroundColor = '#f8f9fa';
              e.currentTarget.style.color = '#007bff';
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
      {activeTab === 'browse' && <ProductList />}
      
      {activeTab === 'cart' && <Cart onCheckout={handleCheckout} />}
      
      {activeTab === 'checkout' && <Checkout onOrderPlaced={handleOrderPlaced} />}
      
      {activeTab === 'orders' && <OrderHistory />}

      {activeTab === 'account' && <AccountPanel onLogout={handleLogout} />}
    </div>
  );
}

export default UserDashboard;
