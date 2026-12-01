package kz.shymkent.smartcity.shared.geo;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.MultiPolygon;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal, hand-written JTS -> GeoJSON converter covering exactly the two geometry
 * shapes this project stores (Point for complaint/vehicle locations, MultiPolygon for
 * district boundaries) -- deliberately not a generic Geometry visitor, and deliberately
 * not the {@code jackson-datatype-jts} library, to keep this dependency-free and easy to
 * reason about without a real compiler in the loop. Output is plain {@code Map}/{@code
 * List}, which Jackson serializes as standard GeoJSON with no custom (de)serializer
 * needed.
 */
public final class GeoJson {

    private GeoJson() {
    }

    public static Map<String, Object> fromPoint(Point point) {
        Map<String, Object> geometry = new LinkedHashMap<>();
        geometry.put("type", "Point");
        geometry.put("coordinates", List.of(point.getX(), point.getY()));
        return geometry;
    }

    public static Map<String, Object> fromMultiPolygon(MultiPolygon multiPolygon) {
        List<Object> polygons = new ArrayList<>();
        for (int i = 0; i < multiPolygon.getNumGeometries(); i++) {
            polygons.add(ringsOf((Polygon) multiPolygon.getGeometryN(i)));
        }
        Map<String, Object> geometry = new LinkedHashMap<>();
        geometry.put("type", "MultiPolygon");
        geometry.put("coordinates", polygons);
        return geometry;
    }

    public static Map<String, Object> feature(Map<String, Object> geometry, Map<String, Object> properties) {
        Map<String, Object> feature = new LinkedHashMap<>();
        feature.put("type", "Feature");
        feature.put("geometry", geometry);
        feature.put("properties", properties);
        return feature;
    }

    public static Map<String, Object> featureCollection(List<Map<String, Object>> features) {
        Map<String, Object> collection = new LinkedHashMap<>();
        collection.put("type", "FeatureCollection");
        collection.put("features", features);
        return collection;
    }

    private static List<Object> ringsOf(Polygon polygon) {
        List<Object> rings = new ArrayList<>();
        rings.add(coordinatesOf(polygon.getExteriorRing()));
        for (int i = 0; i < polygon.getNumInteriorRing(); i++) {
            rings.add(coordinatesOf(polygon.getInteriorRingN(i)));
        }
        return rings;
    }

    private static List<Object> coordinatesOf(LineString ring) {
        List<Object> coords = new ArrayList<>();
        for (Coordinate c : ring.getCoordinates()) {
            coords.add(List.of(c.getX(), c.getY()));
        }
        return coords;
    }
}
