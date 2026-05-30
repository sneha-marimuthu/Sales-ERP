import axios from 'axios';
import { isJwtExpired } from './axios';

const productApi = axios.create({
  baseURL: import.meta.env.VITE_PRODUCT_API_BASE_URL || 'http://localhost:8081',
  headers: {
    'Content-Type': 'application/json',
  },
});

productApi.interceptors.request.use((config) => {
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

productApi.interceptors.response.use(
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

export default productApi;
