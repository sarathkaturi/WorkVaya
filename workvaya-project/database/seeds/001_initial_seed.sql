-- WORKVAYA 2.0 – Development Seed Data (CLEARLY LABELED FOR LOCAL DEV ONLY)
-- File: database/seeds/001_initial_seed.sql

INSERT INTO roles (code, display_name, is_staff_role) VALUES
  ('CUSTOMER', 'Customer', FALSE),
  ('SERVICE_PROVIDER', 'Service Provider', FALSE),
  ('JOB_SEEKER', 'Job Seeker', FALSE),
  ('EMPLOYER', 'Employer / Recruiter', FALSE),
  ('FREELANCER', 'Freelancer', FALSE),
  ('BUSINESS', 'Business Account', FALSE),
  ('ADMIN', 'Administrator', TRUE),
  ('SUPPORT', 'Support Staff', TRUE),
  ('MODERATOR', 'Moderator', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO categories (slug, name, domain, requires_eligibility) VALUES
  ('electrical-home', 'Electrical & Wiring', 'HYBRID', TRUE),
  ('plumbing-water', 'Plumbing & Water', 'HYBRID', TRUE),
  ('ac-appliances', 'AC & Appliances', 'SERVICES', TRUE),
  ('cleaning-pest', 'Cleaning & Sanitization', 'SERVICES', FALSE),
  ('carpentry-interiors', 'Carpentry & Painting', 'HYBRID', FALSE),
  ('delivery-logistics', 'Delivery & Logistics', 'JOBS', FALSE),
  ('construction-daily', 'Construction & Skilled Trades', 'JOBS', FALSE),
  ('design-development', 'IT, Design & Freelance', 'FREELANCE', FALSE),
  ('solar-renewable', 'Solar & Energy', 'HYBRID', TRUE)
ON CONFLICT (slug) DO NOTHING;
