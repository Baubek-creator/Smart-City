package kz.shymkent.smartcity.referencedata.application;

import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

/** Turns coordinates into a district and refuses points outside the city. */
@Service
public class CityLocator {

    private static final double EDGE_TOLERANCE_METERS = 150;
    private final JdbcTemplate jdbc;

    public CityLocator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public UUID districtAt(double latitude, double longitude) {
        if (!(latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180)) {
            throw new ValidationException("Coordinates are invalid.");
        }
        var found = jdbc.query("""
                SELECT id FROM org.districts, (SELECT ST_SetSRID(ST_MakePoint(?, ?), 4326) AS g) p
                WHERE boundary && ST_Expand(p.g, 0.01) AND ST_DWithin(boundary::geography, p.g::geography, ?)
                ORDER BY ST_Distance(boundary::geography, p.g::geography) LIMIT 1
                """, (rs, i) -> rs.getObject(1, UUID.class), longitude, latitude, EDGE_TOLERANCE_METERS);
        if (found.isEmpty()) throw new ValidationException("The location is outside Shymkent.");
        return found.getFirst();
    }

    public void requireDistrict(UUID id) {
        if (jdbc.queryForList("SELECT 1 FROM org.districts WHERE id = ?", Integer.class, id).isEmpty()) {
            throw new ValidationException("Select an existing district.");
        }
    }
}
