import { describe, expect, it } from 'vitest';
import api, { isJwtExpired } from './axios';

const createJwt = (payload) => {
  const encode = (value) => btoa(JSON.stringify(value)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
  return `${encode({ alg: 'HS256', typ: 'JWT' })}.${encode(payload)}.signature`;
};

describe('api axios instance', () => {
  it('attaches a bearer token to outgoing requests', async () => {
    localStorage.setItem('erp_admin_token', createJwt({ exp: Math.floor(Date.now() / 1000) + 3600 }));

    const originalAdapter = api.defaults.adapter;
    api.defaults.adapter = async (config) => ({
      data: { ok: true },
      status: 200,
      statusText: 'OK',
      headers: {},
      config,
    });

    const response = await api.get('/products');
    expect(response.config.headers.Authorization).toMatch(/^Bearer /);

    api.defaults.adapter = originalAdapter;
  });

  it('detects expired JWTs', () => {
    const token = createJwt({ exp: Math.floor(Date.now() / 1000) - 60 });
    expect(isJwtExpired(token)).toBe(true);
  });
});
