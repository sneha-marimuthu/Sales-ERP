import axios from 'axios';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  headers: {
    'Content-Type': 'application/json',
  },
});

const isJwtExpired = (token) => {
  try {
    const [, payload] = token.split('.');
    if (!payload) return false;
    const decoded = JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/')));
    return decoded.exp ? Date.now() >= decoded.exp * 1000 : false;
  } catch {
    return false;
  }
};

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('erp_admin_token');
  if (token) {
    if (isJwtExpired(token)) {
      localStorage.removeItem('erp_admin_token');
      localStorage.removeItem('erp_admin_user');
      window.dispatchEvent(new Event('auth:logout'));
      return Promise.reject(new axios.Cancel('JWT expired'));
    }
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('erp_admin_token');
      localStorage.removeItem('erp_admin_user');
      window.dispatchEvent(new Event('auth:logout'));
      if (window.location.pathname !== '/login') {
        window.location.assign('/login');
      }
    }
    return Promise.reject(error);
  },
);

export default api;
export { isJwtExpired };
