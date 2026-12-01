INSERT INTO org.categories(code, default_department_id, requires_geolocation)
SELECT 'EDUCATION_SERVICES', id, false FROM org.departments WHERE code = 'EDUCATION'
ON CONFLICT (code) DO NOTHING;

INSERT INTO org.category_translations(category_id, language, name)
SELECT c.id, label.language, label.name FROM org.categories c
CROSS JOIN (VALUES ('kk','Білім беру қызметтері'),('ru','Услуги образования'),('en','Education services')) AS label(language,name)
WHERE c.code='EDUCATION_SERVICES'
ON CONFLICT (category_id,language) DO NOTHING;
