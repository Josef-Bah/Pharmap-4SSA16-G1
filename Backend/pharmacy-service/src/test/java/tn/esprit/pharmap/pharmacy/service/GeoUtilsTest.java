package tn.esprit.pharmap.pharmacy.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeoUtilsTest {

    @Test
    void distanceBetweenTwoCitiesIsRealistic() {
        // Tunis (36.8065, 10.1815) to Sfax (34.7406, 10.7603): about 236 km as the crow flies
        double km = GeoUtils.distanceKm(36.8065, 10.1815, 34.7406, 10.7603);
        assertThat(km).isBetween(230.0, 242.0);
    }

    @Test
    void distanceToSelfIsZeroAndSymmetric() {
        assertThat(GeoUtils.distanceKm(36.8, 10.2, 36.8, 10.2)).isZero();
        assertThat(GeoUtils.distanceKm(36.8, 10.2, 35.8, 10.6))
                .isCloseTo(GeoUtils.distanceKm(35.8, 10.6, 36.8, 10.2), within(1e-9));
    }

    @Test
    void boundingBoxContainsEveryPointOfTheCircle() {
        double lat = 36.8, lng = 10.2, radius = 10;
        GeoUtils.BoundingBox box = GeoUtils.boundingBox(lat, lng, radius);
        // points exactly 'radius' km north / east of the centre must be inside the box
        double northLat = lat + Math.toDegrees(radius / 6371.0088);
        assertThat(northLat).isLessThanOrEqualTo(box.maxLat() + 1e-9);
        assertThat(box.minLat()).isLessThan(lat);
        assertThat(box.maxLng()).isGreaterThan(lng);
        assertThat(GeoUtils.distanceKm(lat, lng, lat, box.maxLng())).isGreaterThanOrEqualTo(radius - 1e-6);
    }

    @Test
    void boundingBoxNearThePoleStaysFinite() {
        GeoUtils.BoundingBox box = GeoUtils.boundingBox(90, 0, 50);
        assertThat(box.minLng()).isGreaterThanOrEqualTo(-180.0);
        assertThat(box.maxLng()).isLessThanOrEqualTo(180.0);
    }
}
