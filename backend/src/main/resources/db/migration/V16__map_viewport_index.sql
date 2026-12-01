CREATE INDEX ix_complaint_map_viewport ON complaint.complaints USING gist ((geolocation::geometry)) WHERE geolocation IS NOT NULL;
