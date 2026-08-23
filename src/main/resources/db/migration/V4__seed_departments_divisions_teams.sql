-- V4: Seed departments, divisions, and teams for assignment workflow

-- Departments
INSERT INTO departments (id, name, description, active, created_at)
VALUES
    ('11111111-1111-1111-1111-111111111101', 'Road Maintenance', 'Roads, pavements, potholes, sidewalks repair and infrastructure maintenance', true, now()),
    ('11111111-1111-1111-1111-111111111102', 'Water Supply & Drainage', 'Drainage, sewer, waterlogging, and flood management', true, now()),
    ('11111111-1111-1111-1111-111111111103', 'Solid Waste Management', 'Garbage collection, waste dumping, and sanitation', true, now()),
    ('11111111-1111-1111-1111-111111111104', 'Electrical & Lighting', 'Streetlights, signals, electrical poles repair', true, now()),
    ('11111111-1111-1111-1111-111111111105', 'Parks & Horticulture', 'Tree falls, park maintenance, and green cover', true, now())
ON CONFLICT (name) DO NOTHING;

-- Divisions
INSERT INTO divisions (id, department_id, name, zone, active, created_at)
VALUES
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111101', 'South Zone', 'South', true, now()),
    ('22222222-2222-2222-2222-222222222202', '11111111-1111-1111-1111-111111111101', 'North Zone', 'North', true, now()),
    ('22222222-2222-2222-2222-222222222203', '11111111-1111-1111-1111-111111111101', 'Central Zone', 'Central', true, now()),
    ('22222222-2222-2222-2222-222222222204', '11111111-1111-1111-1111-111111111102', 'Drainage Division', 'Citywide', true, now()),
    ('22222222-2222-2222-2222-222222222205', '11111111-1111-1111-1111-111111111103', 'Sanitation Division', 'Citywide', true, now()),
    ('22222222-2222-2222-2222-222222222206', '11111111-1111-1111-1111-111111111104', 'Streetlight Division', 'Citywide', true, now()),
    ('22222222-2222-2222-2222-222222222207', '11111111-1111-1111-1111-111111111105', 'Horticulture Division', 'Citywide', true, now())
ON CONFLICT (department_id, name) DO NOTHING;

-- Teams
INSERT INTO teams (id, division_id, name, active, created_at)
VALUES
    ('33333333-3333-3333-3333-333333333301', '22222222-2222-2222-2222-222222222201', 'Road Maintenance Team A (South Zone)', true, now()),
    ('33333333-3333-3333-3333-333333333302', '22222222-2222-2222-2222-222222222201', 'Road Maintenance Team B (South Zone)', true, now()),
    ('33333333-3333-3333-3333-333333333303', '22222222-2222-2222-2222-222222222202', 'Road Maintenance Team A (North Zone)', true, now()),
    ('33333333-3333-3333-3333-333333333304', '22222222-2222-2222-2222-222222222203', 'Road Maintenance Quick Response Team', true, now()),
    ('33333333-3333-3333-3333-333333333305', '22222222-2222-2222-2222-222222222204', 'Waterlogging Response Team', true, now()),
    ('33333333-3333-3333-3333-333333333306', '22222222-2222-2222-2222-222222222204', 'Drainage Clearance Team', true, now()),
    ('33333333-3333-3333-3333-333333333307', '22222222-2222-2222-2222-222222222205', 'Garbage Clearance Team', true, now()),
    ('33333333-3333-3333-3333-333333333308', '22222222-2222-2222-2222-222222222206', 'Streetlight Repair Team', true, now()),
    ('33333333-3333-3333-3333-333333333309', '22222222-2222-2222-2222-222222222207', 'Tree Fall Clearance Team', true, now())
ON CONFLICT (division_id, name) DO NOTHING;
