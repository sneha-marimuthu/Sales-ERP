-- Sample auth data for salesERP auth-service (tables: users, refresh_tokens).
-- Plain password for every row below: TestPass123456
-- (BCrypt hash generated to match Spring Security BCryptPasswordEncoder, strength 10.)
--
-- Run manually, e.g.:
--   psql -h localhost -U postgres -d sales_erp -f scripts/seed-sample-auth-data.sql
--
-- Scope: This project only persists users + refresh tokens. The frontend also calls
-- /products, /orders, etc.; those endpoints are not part of this service yet.

BEGIN;

-- Optional: remove old refresh tokens for re-seeded emails (tokens are recreated on login).
DELETE FROM refresh_tokens
WHERE user_id IN (
  SELECT id FROM users
  WHERE email IN (
    'test@example.com',
    'admin@example.com',
    'staff@example.com'
  )
);

INSERT INTO users (name, email, password, role, created_at)
VALUES
  (
    'Test User',
    'test@example.com',
    '$2b$10$pToQGtI3XzlWuc3PY8jOD.W2tVHvsv.DPQwMnZj6oVcazXm3y6.a6',
    'USER',
    NOW() AT TIME ZONE 'UTC'
  ),
  (
    'Demo Admin',
    'admin@example.com',
    '$2b$10$pToQGtI3XzlWuc3PY8jOD.W2tVHvsv.DPQwMnZj6oVcazXm3y6.a6',
    'ADMIN',
    NOW() AT TIME ZONE 'UTC'
  ),
  (
    'Demo Staff',
    'staff@example.com',
    '$2b$10$pToQGtI3XzlWuc3PY8jOD.W2tVHvsv.DPQwMnZj6oVcazXm3y6.a6',
    'USER',
    NOW() AT TIME ZONE 'UTC'
  )
ON CONFLICT (email) DO UPDATE SET
  name     = EXCLUDED.name,
  password = EXCLUDED.password,
  role     = EXCLUDED.role;

COMMIT;
