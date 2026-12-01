-- =============================================================================
-- V7: seed reference data — districts, departments, categories (+translations),
-- SLA policies, a demo service, and the identity.roles / identity.permissions
-- catalog. Enough to make Phases 3-6 runnable end-to-end against a fresh database.
--
-- District boundaries below are deliberately simple placeholder rectangles centered
-- roughly on real Shymkent district centroids, NOT surveyed administrative boundaries
-- — sufficient to exercise gis.* queries and PostGIS containment logic in dev/demo;
-- replace with real boundary data (e.g. from OpenStreetMap/Overpass) before any
-- real-world use.
-- =============================================================================

-- ---------------------------------------------------------------------------
-- identity.roles / identity.permissions catalog
-- ---------------------------------------------------------------------------
INSERT INTO identity.roles (code, name, description) VALUES
    ('CITIZEN', 'Citizen', 'Public resident using the portal to submit complaints, book appointments, and ask the AI assistant.'),
    ('DEPARTMENT_STAFF', 'Department Staff', 'Reviews and resolves complaints/tasks routed to their department.'),
    ('DEPARTMENT_HEAD', 'Department Head', 'Manages staff and workload within one department; delegated SLA adjustment rights.'),
    ('CITY_EXECUTIVE', 'City Executive', 'Cross-department, city-wide read access to dashboards and reports.'),
    ('SYSTEM_ADMINISTRATOR', 'System Administrator', 'Full administrative access: users, roles, reference data, security policy, audit log.'),
    ('GIS_ANALYST', 'GIS Analyst', 'Manages map layers, versions, and layer-level permissions.'),
    ('KNOWLEDGE_CURATOR', 'Knowledge Curator', 'Authors and reviews AI Knowledge Base articles.')
ON CONFLICT (code) DO NOTHING;

INSERT INTO identity.permissions (code, description) VALUES
    ('COMPLAINT_REASSIGN_CROSS_DEPARTMENT', 'Reassign a complaint/task to a different department outside the normal routing rules.'),
    ('REPORT_EXPORT_CITYWIDE', 'Export dashboard reports covering all departments, not just the caller''s own.'),
    ('KB_ARTICLE_PUBLISH_SENSITIVE', 'Publish a Knowledge Base article flagged sensitive without being the assigned second reviewer.'),
    ('SLA_POLICY_OVERRIDE_UNBOUNDED', 'Adjust SLA policy durations beyond the normally delegated bound.')
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------------
-- org.districts  (demo boundaries — see file header note)
-- ---------------------------------------------------------------------------
INSERT INTO org.districts (code, name, boundary) VALUES
    ('ABAY', 'Abay District',
        ST_SetSRID(ST_GeomFromText('MULTIPOLYGON(((69.55 42.32, 69.62 42.32, 69.62 42.37, 69.55 42.37, 69.55 42.32)))'), 4326)),
    ('AL_FARABI', 'Al-Farabi District',
        ST_SetSRID(ST_GeomFromText('MULTIPOLYGON(((69.45 42.28, 69.55 42.28, 69.55 42.34, 69.45 42.34, 69.45 42.28)))'), 4326)),
    ('KARATAU', 'Karatau District',
        ST_SetSRID(ST_GeomFromText('MULTIPOLYGON(((69.55 42.24, 69.65 42.24, 69.65 42.30, 69.55 42.30, 69.55 42.24)))'), 4326))
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------------
-- org.departments
-- ---------------------------------------------------------------------------
INSERT INTO org.departments (code, name, description) VALUES
    ('UTILITIES', 'Housing & Utilities Department', 'Water supply, sewage, heating, and building maintenance complaints.'),
    ('ROADS', 'Roads & Transport Department', 'Road surface, traffic signals, and public transport issues.'),
    ('LANDSCAPING', 'Urban Improvement Department', 'Street lighting, waste collection, parks, and green space upkeep.'),
    ('EDUCATION', 'Education Department', 'School and preschool administrative services and appointments.')
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------------
-- org.categories + translations
-- ---------------------------------------------------------------------------
INSERT INTO org.categories (code, default_department_id, requires_geolocation)
SELECT 'ROAD_SURFACE', d.id, TRUE FROM org.departments d WHERE d.code = 'ROADS'
ON CONFLICT (code) DO NOTHING;

INSERT INTO org.categories (code, default_department_id, requires_geolocation)
SELECT 'STREET_LIGHTING', d.id, TRUE FROM org.departments d WHERE d.code = 'LANDSCAPING'
ON CONFLICT (code) DO NOTHING;

INSERT INTO org.categories (code, default_department_id, requires_geolocation)
SELECT 'WASTE_COLLECTION', d.id, TRUE FROM org.departments d WHERE d.code = 'LANDSCAPING'
ON CONFLICT (code) DO NOTHING;

INSERT INTO org.categories (code, default_department_id, requires_geolocation)
SELECT 'WATER_SUPPLY', d.id, TRUE FROM org.departments d WHERE d.code = 'UTILITIES'
ON CONFLICT (code) DO NOTHING;

INSERT INTO org.category_translations (category_id, language, name, description)
SELECT c.id, t.language, t.name, t.description
FROM org.categories c
CROSS JOIN LATERAL (VALUES
    ('ROAD_SURFACE', 'kk', 'Жол жамылғысы', 'Жолдағы шұңқырлар мен зақымдар туралы шағымдар'),
    ('ROAD_SURFACE', 'ru', 'Дорожное покрытие', 'Жалобы на ямы и повреждения дорожного покрытия'),
    ('ROAD_SURFACE', 'en', 'Road surface', 'Potholes and road surface damage complaints'),
    ('STREET_LIGHTING', 'kk', 'Көше жарығы', 'Жанбайтын немесе зақымдалған көше шамдары'),
    ('STREET_LIGHTING', 'ru', 'Уличное освещение', 'Неработающие или повреждённые уличные фонари'),
    ('STREET_LIGHTING', 'en', 'Street lighting', 'Non-functioning or damaged street lights'),
    ('WASTE_COLLECTION', 'kk', 'Қоқыс жинау', 'Қоқыс шығармау немесе тастау орындарындағы мәселелер'),
    ('WASTE_COLLECTION', 'ru', 'Вывоз мусора', 'Пропущенный вывоз мусора или проблемы с местами сбора'),
    ('WASTE_COLLECTION', 'en', 'Waste collection', 'Missed pickups or issues with collection points'),
    ('WATER_SUPPLY', 'kk', 'Сумен жабдықтау', 'Су құбыры және сумен жабдықтау мәселелері'),
    ('WATER_SUPPLY', 'ru', 'Водоснабжение', 'Проблемы с водопроводом и водоснабжением'),
    ('WATER_SUPPLY', 'en', 'Water supply', 'Water main and supply issues')
) AS t(code, language, name, description)
WHERE c.code = t.code
ON CONFLICT (category_id, language) DO NOTHING;

-- ---------------------------------------------------------------------------
-- org.sla_policies (resolution target per category)
-- ---------------------------------------------------------------------------
INSERT INTO org.sla_policies (category_id, resolution_hours, warning_threshold_pct)
SELECT c.id, sla.hours, 80
FROM org.categories c
JOIN (VALUES
    ('ROAD_SURFACE', 120),
    ('STREET_LIGHTING', 72),
    ('WASTE_COLLECTION', 48),
    ('WATER_SUPPLY', 24)
) AS sla(code, hours) ON sla.code = c.code;

-- ---------------------------------------------------------------------------
-- org.services (demo appointment service)
-- ---------------------------------------------------------------------------
INSERT INTO org.services (department_id, code, name, duration_minutes)
SELECT d.id, 'DOC_INTAKE', 'Document intake appointment', 30
FROM org.departments d WHERE d.code = 'EDUCATION'
ON CONFLICT (code) DO NOTHING;
