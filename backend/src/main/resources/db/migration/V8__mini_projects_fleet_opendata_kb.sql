-- =============================================================================
-- V8: schema additions for the "10 mini-projects" pass (see CONTINUATION.md):
--   - fleet.*      new schema -- GPS Fleet Monitoring (mini-project #8)
--   - opendata.*   new schema -- Open Data Portal catalog (mini-project #9)
--   - org.categories: an 'OTHER' fallback so AI auto-classification (mini-project #7)
--     always has somewhere safe to route an unmatched complaint
--   - ai.kb_articles / kb_article_translations: seed FAQ content so the AI Assistant
--     (mini-project #2) has something real to retrieve from a fresh database
-- =============================================================================

-- ---------------------------------------------------------------------------
-- fleet.*  (mini-project #8)
-- ---------------------------------------------------------------------------
CREATE SCHEMA IF NOT EXISTS fleet;

CREATE TABLE fleet.vehicles (
    id                     UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plate_number           VARCHAR(20) NOT NULL UNIQUE,
    vehicle_type           VARCHAR(30) NOT NULL CHECK (vehicle_type IN (
                               'GARBAGE_TRUCK', 'ROAD_MAINTENANCE', 'WATER_SERVICE', 'INSPECTION', 'OTHER')),
    department_id          UUID NOT NULL REFERENCES org.departments(id),
    status                 VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'MAINTENANCE', 'INACTIVE')),
    -- Denormalized "latest known position", same pattern as appt.time_slots.booked_count
    -- (V3 migration) -- a live fleet map should never need a per-vehicle latest-row
    -- subquery just to render dots on a map.
    last_position          GEOGRAPHY(Point, 4326),
    last_speed_kmh         NUMERIC(5, 1),
    last_heading_degrees   SMALLINT CHECK (last_heading_degrees BETWEEN 0 AND 359),
    last_recorded_at       TIMESTAMPTZ,
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_vehicles_updated_at
    BEFORE UPDATE ON fleet.vehicles FOR EACH ROW EXECUTE FUNCTION config.set_updated_at();
CREATE INDEX ix_vehicles_department ON fleet.vehicles (department_id);
CREATE INDEX ix_vehicles_last_position ON fleet.vehicles USING gist (last_position) WHERE last_position IS NOT NULL;

CREATE TABLE fleet.vehicle_positions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id      UUID NOT NULL REFERENCES fleet.vehicles(id) ON DELETE CASCADE,
    position        GEOGRAPHY(Point, 4326) NOT NULL,
    speed_kmh       NUMERIC(5, 1),
    heading_degrees SMALLINT CHECK (heading_degrees BETWEEN 0 AND 359),
    recorded_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_vehicle_positions_vehicle_time ON fleet.vehicle_positions (vehicle_id, recorded_at DESC);

CREATE OR REPLACE FUNCTION fleet.update_vehicle_last_position()
RETURNS TRIGGER AS $$
BEGIN
    UPDATE fleet.vehicles
    SET last_position = NEW.position,
        last_speed_kmh = NEW.speed_kmh,
        last_heading_degrees = NEW.heading_degrees,
        last_recorded_at = NEW.recorded_at
    WHERE id = NEW.vehicle_id AND (last_recorded_at IS NULL OR NEW.recorded_at >= last_recorded_at);
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_vehicle_positions_update_last
    AFTER INSERT ON fleet.vehicle_positions
    FOR EACH ROW EXECUTE FUNCTION fleet.update_vehicle_last_position();

-- Seed a small, realistic fleet -- an operational roster, not simulated telemetry (the
-- actual moving positions are generated at runtime, dev-profile only -- see
-- fleet.infrastructure.DemoTelemetrySimulator -- so this table is genuinely reusable in
-- a real deployment, unlike a hypothetical seeded position history would be).
INSERT INTO fleet.vehicles (plate_number, vehicle_type, department_id, status)
SELECT v.plate, v.vtype, d.id, 'ACTIVE'
FROM (VALUES
    ('750 AZH 01', 'GARBAGE_TRUCK', 'LANDSCAPING'),
    ('750 AZI 01', 'GARBAGE_TRUCK', 'LANDSCAPING'),
    ('750 BZK 01', 'ROAD_MAINTENANCE', 'ROADS'),
    ('750 BZL 01', 'ROAD_MAINTENANCE', 'ROADS'),
    ('750 CZM 01', 'WATER_SERVICE', 'UTILITIES'),
    ('750 CZN 01', 'WATER_SERVICE', 'UTILITIES'),
    ('750 DZP 01', 'INSPECTION', 'EDUCATION')
) AS v(plate, vtype, dept_code)
JOIN org.departments d ON d.code = v.dept_code
ON CONFLICT (plate_number) DO NOTHING;

-- ---------------------------------------------------------------------------
-- opendata.*  (mini-project #9)
-- ---------------------------------------------------------------------------
CREATE SCHEMA IF NOT EXISTS opendata;

-- A catalog of what's published, mirroring how real open-data portals (data.gov,
-- data.gov.kz) list datasets with metadata -- the actual values are computed live from
-- complaint/org/fleet tables at request time (see opendata.presentation.OpenDataController),
-- this table only records *what exists*, never a data snapshot.
CREATE TABLE opendata.datasets (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    slug              VARCHAR(60) NOT NULL UNIQUE,
    title             TEXT NOT NULL,
    description       TEXT,
    category          VARCHAR(40),
    update_frequency  VARCHAR(20) NOT NULL DEFAULT 'REALTIME' CHECK (update_frequency IN ('REALTIME', 'DAILY', 'WEEKLY', 'MONTHLY')),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO opendata.datasets (slug, title, description, category, update_frequency) VALUES
    ('complaints-by-district', 'Complaints by district', 'Total citizen complaints grouped by city district.', 'complaints', 'REALTIME'),
    ('complaints-by-category', 'Complaints by category', 'Total citizen complaints grouped by category.', 'complaints', 'REALTIME'),
    ('department-performance', 'Department performance', 'Average resolution time and resolved-complaint counts per department.', 'performance', 'DAILY'),
    ('city-districts', 'City districts', 'Administrative district boundaries as GeoJSON.', 'geography', 'MONTHLY'),
    ('municipal-fleet', 'Municipal fleet', 'Registered municipal service vehicles by type and department.', 'transport', 'DAILY')
ON CONFLICT (slug) DO NOTHING;

-- ---------------------------------------------------------------------------
-- org.categories: 'OTHER' fallback (mini-project #7 needs a safe default)
-- ---------------------------------------------------------------------------
INSERT INTO org.categories (code, default_department_id, requires_geolocation)
SELECT 'OTHER', d.id, FALSE FROM org.departments d WHERE d.code = 'UTILITIES'
ON CONFLICT (code) DO NOTHING;

INSERT INTO org.category_translations (category_id, language, name, description)
SELECT c.id, t.language, t.name, t.description
FROM org.categories c
CROSS JOIN LATERAL (VALUES
    ('OTHER', 'kk', 'Басқа', 'Басқа санаттарға сәйкес келмейтін өтініштер'),
    ('OTHER', 'ru', 'Другое', 'Обращения, не подходящие под другие категории'),
    ('OTHER', 'en', 'Other', 'Requests that do not fit another category')
) AS t(code, language, name, description)
WHERE c.code = t.code
ON CONFLICT (category_id, language) DO NOTHING;

-- ---------------------------------------------------------------------------
-- ai.kb_articles / kb_article_translations seed (mini-project #2 needs real content)
-- ---------------------------------------------------------------------------
INSERT INTO ai.kb_articles (slug, status, sensitive, published_at) VALUES
    ('how-to-submit-complaint', 'PUBLISHED', FALSE, now()),
    ('how-to-track-complaint', 'PUBLISHED', FALSE, now()),
    ('how-to-book-appointment', 'PUBLISHED', FALSE, now()),
    ('about-smart-shymkent', 'PUBLISHED', FALSE, now()),
    ('working-hours-contacts', 'PUBLISHED', FALSE, now()),
    ('resolution-times-sla', 'PUBLISHED', FALSE, now())
ON CONFLICT (slug) DO NOTHING;

INSERT INTO ai.kb_article_translations (article_id, language, title, body)
SELECT a.id, t.language, t.title, t.body
FROM ai.kb_articles a
CROSS JOIN LATERAL (VALUES
    ('how-to-submit-complaint', 'kk', 'Шағымды қалай беруге болады?',
        'Шағым беру үшін «Шағым беру» бетіне өтіп, санатты таңдаңыз (немесе бос қалдырыңыз — жүйе оны автоматты түрде анықтайды), мәселені сипаттап, картадан орналасқан жерін көрсетіңіз. Тіркелмеген қолданушылар да анонимді түрде шағым бере алады.'),
    ('how-to-submit-complaint', 'ru', 'Как подать жалобу?',
        'Чтобы подать жалобу, перейдите на страницу «Подать жалобу», выберите категорию (или оставьте поле пустым — система определит её автоматически), опишите проблему и укажите местоположение на карте. Незарегистрированные пользователи тоже могут подать жалобу анонимно.'),
    ('how-to-submit-complaint', 'en', 'How do I submit a complaint?',
        'Go to the "Submit a complaint" page, choose a category (or leave it blank -- the system will suggest one automatically), describe the issue, and mark the location on the map. You do not need an account -- anonymous submissions are supported.'),

    ('how-to-track-complaint', 'kk', 'Шағымымды қалай бақылауға болады?',
        'Тіркелген қолданушылар «Менің шағымдарым» бетінен барлық шағымдарын көре алады. Анонимді өтініш берген болсаңыз, шағым нөмірін немесе алған сілтемеңізді пайдаланып бақылау бетінен іздеңіз.'),
    ('how-to-track-complaint', 'ru', 'Как отследить мою жалобу?',
        'Зарегистрированные пользователи видят все свои жалобы на странице «Мои жалобы». Если вы подавали жалобу анонимно, используйте номер обращения или полученную ссылку на странице отслеживания.'),
    ('how-to-track-complaint', 'en', 'How can I track my complaint?',
        'Registered users see all their complaints on the "My complaints" page. If you submitted anonymously, use your reference number or the tracking link you were given on the tracking page.'),

    ('how-to-book-appointment', 'kk', 'Қалай жазылуға болады?',
        '«Қабылдауға жазылу» бетінде қызмет түрін таңдап, қолайлы уақытты белгілеңіз. Растаудан кейін сізге QR-код беріледі — оны мекемеге келгенде көрсетіңіз.'),
    ('how-to-book-appointment', 'ru', 'Как записаться на приём?',
        'На странице «Запись на приём» выберите нужную услугу и удобное время. После подтверждения вы получите QR-код — предъявите его при посещении учреждения.'),
    ('how-to-book-appointment', 'en', 'How do I book an appointment?',
        'On the "Book an appointment" page, choose the service you need and an available time slot. After confirming, you will receive a QR code -- show it when you arrive.'),

    ('about-smart-shymkent', 'kk', 'Smart Shymkent дегеніміз не?',
        'Smart Shymkent — Шымкент қаласының тұрғындарына арналған бірыңғай сандық платформа: шағым беру, мекемелерге жазылу, қала картасын қарау және басқа да қызметтер бір жерде.'),
    ('about-smart-shymkent', 'ru', 'Что такое Smart Shymkent?',
        'Smart Shymkent — единая цифровая платформа для жителей города Шымкент: подача жалоб, запись в учреждения, просмотр городской карты и другие сервисы в одном месте.'),
    ('about-smart-shymkent', 'en', 'What is Smart Shymkent?',
        'Smart Shymkent is a single digital platform for residents of Shymkent: filing complaints, booking appointments, viewing the city map, and more municipal services in one place.'),

    ('working-hours-contacts', 'kk', 'Жұмыс уақыты және байланыс',
        'Қалалық қызметтер дүйсенбіден жұмаға дейін 09:00-ден 18:00-ге дейін жұмыс істейді. Шұғыл жағдайларда тиісті бөлімге хабарласыңыз.'),
    ('working-hours-contacts', 'ru', 'Часы работы и контакты',
        'Городские службы работают с понедельника по пятницу с 09:00 до 18:00. В экстренных случаях обращайтесь напрямую в соответствующий отдел.'),
    ('working-hours-contacts', 'en', 'Working hours and contacts',
        'City services operate Monday through Friday, 09:00 to 18:00. For urgent issues, contact the relevant department directly.'),

    ('resolution-times-sla', 'kk', 'Шағымдар қанша уақытта қаралады?',
        'Шағымды қарау мерзімі санатына байланысты: жол жамылғысы — 120 сағат, көше жарығы — 72 сағат, қоқыс жинау — 48 сағат, сумен жабдықтау — 24 сағат.'),
    ('resolution-times-sla', 'ru', 'В какие сроки рассматриваются жалобы?',
        'Срок рассмотрения зависит от категории: дорожное покрытие — 120 часов, уличное освещение — 72 часа, вывоз мусора — 48 часов, водоснабжение — 24 часа.'),
    ('resolution-times-sla', 'en', 'How long does it take to resolve a complaint?',
        'Resolution time depends on the category: road surface -- 120 hours, street lighting -- 72 hours, waste collection -- 48 hours, water supply -- 24 hours.')
) AS t(slug, language, title, body)
WHERE a.slug = t.slug
ON CONFLICT (article_id, language) DO NOTHING;
