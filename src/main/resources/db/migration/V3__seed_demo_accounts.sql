-- V3: Seed persistent demo accounts for hackathon environment

INSERT INTO users (id, name, email, phone, password_hash, role, active, created_at, updated_at)
VALUES
    (gen_random_uuid(), 'CityPulse Operator', 'operator@citypulse.com', '+1000000001', '$2a$12$SMF45v0VMbzvttFxRQIql.ACEjqcwt9U8TagH7d8cXrrWHWZcGCg.', 'OPERATOR', true, now(), now()),
    (gen_random_uuid(), 'Field Officer', 'officer@citypulse.com', '+1000000002', '$2a$12$uqSCguWNKiR1JMVOlqeoXebNWBNQATz5a/fbzBSpV0zrEivYj/.Kq', 'FIELD_OFFICER', true, now(), now())
ON CONFLICT (email) DO NOTHING;
