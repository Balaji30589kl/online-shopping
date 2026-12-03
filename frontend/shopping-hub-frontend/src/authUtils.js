// Authentication state lives in localStorage so a page refresh keeps the user logged in.
// NOTE: the role stored here only decides which screen to show. Real access control is enforced
// by the backend on every request using the signed JWT - editing localStorage gains nothing.

const KEYS = ['jwtToken', 'username', 'userRole', 'userId'];

export const saveAuthData = ({ token, username, role, userId }) => {
  localStorage.setItem('jwtToken', token);
  localStorage.setItem('username', username);
  localStorage.setItem('userRole', role);
  localStorage.setItem('userId', String(userId));
};

export const getAuthToken = () => localStorage.getItem('jwtToken');
export const getUsername = () => localStorage.getItem('username');
export const getUserRole = () => localStorage.getItem('userRole');

/** Reads the "exp" claim from the JWT payload (base64url JSON) without verifying it. */
const isTokenExpired = (token) => {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return typeof payload.exp === 'number' && payload.exp * 1000 < Date.now();
  } catch {
    return true;
  }
};

export const isLoggedIn = () => {
  const token = getAuthToken();
  if (!token) return false;
  if (isTokenExpired(token)) {
    logout();
    return false;
  }
  return true;
};

export const logout = () => {
  KEYS.forEach((key) => localStorage.removeItem(key));
};
