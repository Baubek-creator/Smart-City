package kz.shymkent.smartcity.shared.geo;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

/** One place that knows how to build a WGS84 {@link Point} -- used by complaint
 *  geolocation (mini-project #1/#5) and fleet vehicle positions (mini-project #8). */
public final class GeoPoints {

    public static final int SRID_WGS84 = 4326;
    private static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), SRID_WGS84);

    private GeoPoints() {
    }

    /** JTS (and GeoJSON) coordinate order is (x, y) = (longitude, latitude) -- the
     *  opposite of how every DTO/frontend field in this codebase is named
     *  (latitude, longitude). This method does that swap in exactly one place so no
     *  call site has to get it right independently. */
    public static Point of(double latitude, double longitude) {
        return FACTORY.createPoint(new Coordinate(longitude, latitude));
    }

    public static double latitudeOf(Point point) {
        return point.getY();
    }

    public static double longitudeOf(Point point) {
        return point.getX();
    }
}
