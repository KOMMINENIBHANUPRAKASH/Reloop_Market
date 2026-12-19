package com.reloop.market.adapter;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class GeoDistanceAdapter {

    private static final double EARTH_RADIUS_KM = 6371.0;

    public Double calculateDistanceKm(
        BigDecimal originLat,
        BigDecimal originLon,
        BigDecimal targetLat,
        BigDecimal targetLon,
        String originAreaCode,
        String targetAreaCode
    ) {
        if (originLat != null && originLon != null && targetLat != null && targetLon != null) {
            double lat1 = Math.toRadians(originLat.doubleValue());
            double lon1 = Math.toRadians(originLon.doubleValue());
            double lat2 = Math.toRadians(targetLat.doubleValue());
            double lon2 = Math.toRadians(targetLon.doubleValue());

            double dLat = lat2 - lat1;
            double dLon = lon2 - lon1;

            double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.pow(Math.sin(dLon / 2), 2);
            double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
            return BigDecimal.valueOf(EARTH_RADIUS_KM * c)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
        }

        if (originAreaCode != null && targetAreaCode != null) {
            String a = originAreaCode.trim();
            String b = targetAreaCode.trim();
            if (!a.isEmpty() && a.equalsIgnoreCase(b)) {
                return 0.0;
            }
            if (a.length() >= 3 && b.length() >= 3 && a.substring(0, 3).equalsIgnoreCase(b.substring(0, 3))) {
                return 8.0;
            }
        }
        return null;
    }
}
