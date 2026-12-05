package com.example._003.utils;

import com.example._003.entity.Warehouse;

import java.math.BigDecimal;

public class NearestStationUtil {

    private static final double EARTH_RADIUS_KM = 6371.0;

    /**
     * 哈弗辛公式：计算两个经纬度之间的球面距离（公里）
     */
    public static double haversine(BigDecimal lon1, BigDecimal lat1,
                                   BigDecimal lon2, BigDecimal lat2) {
        double dLat = Math.toRadians(lat2.doubleValue() - lat1.doubleValue());
        double dLon = Math.toRadians(lon2.doubleValue() - lon1.doubleValue());
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1.doubleValue()))
                * Math.cos(Math.toRadians(lat2.doubleValue()))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /**
     * 在候选站点中找到离目标坐标最近的站点
     */
    public static Warehouse findNearest(Iterable<Warehouse> candidates,
                                        BigDecimal lon, BigDecimal lat) {
        Warehouse nearest = null;
        double minDist = Double.MAX_VALUE;
        for (Warehouse w : candidates) {
            if (w.getLongitude() == null || w.getLatitude() == null) continue;
            double d = haversine(lon, lat, w.getLongitude(), w.getLatitude());
            if (d < minDist) {
                minDist = d;
                nearest = w;
            }
        }
        return nearest;
    }
}