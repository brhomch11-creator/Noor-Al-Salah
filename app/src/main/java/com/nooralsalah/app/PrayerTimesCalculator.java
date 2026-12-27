package com.nooralsalah.app;

import java.util.Calendar;
import java.util.TimeZone;
import java.util.GregorianCalendar;

public final class PrayerTimesCalculator {
    private static final double D2R = Math.PI / 180.0;
    private PrayerTimesCalculator() {}

    private static double norm(double x) { return x - 360.0 * Math.floor(x / 360.0); }
    private static double sin(double x) { return Math.sin(x * D2R); }
    private static double cos(double x) { return Math.cos(x * D2R); }
    private static double tan(double x) { return Math.tan(x * D2R); }
    private static double acosDeg(double x) { return Math.acos(Math.max(-1, Math.min(1, x))) / D2R; }

    private static double[] solar(int year, int month, int day) {
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        c.clear(); c.set(year, month - 1, day, 12, 0, 0);
        double jd = c.getTimeInMillis() / 86400000.0 + 2440587.5;
        double t = (jd - 2451545.0) / 36525.0;
        double l0 = norm(280.46646 + t * (36000.76983 + 0.0003032 * t));
        double m = 357.52911 + t * (35999.05029 - 0.0001537 * t);
        double e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t);
        double c1 = sin(m) * (1.914602 - t * (0.004817 + 0.000014 * t))
                + sin(2*m) * (0.019993 - 0.000101*t) + sin(3*m) * 0.000289;
        double trueLong = l0 + c1;
        double omega = 125.04 - 1934.136 * t;
        double lambda = trueLong - 0.00569 - 0.00478 * sin(omega);
        double epsilon0 = 23.0 + (26.0 + (21.448 - t*(46.815 + t*(0.00059 - t*0.001813)))/60.0)/60.0;
        double epsilon = epsilon0 + 0.00256*cos(omega);
        double decl = Math.asin(sin(epsilon)*sin(lambda))/D2R;
        double y = Math.pow(tan(epsilon/2.0), 2);
        double eq = 4.0 * (y*sin(2*l0) - 2*e*sin(m) + 4*e*y*sin(m)*cos(2*l0)
                - 0.5*y*y*sin(4*l0) - 1.25*e*e*sin(2*m)) / D2R;
        return new double[]{decl, eq};
    }

    private static double hourAngle(double latitude, double declination, double altitude) {
        double v = (sin(altitude) - sin(latitude)*sin(declination)) /
                (cos(latitude)*cos(declination));
        return acosDeg(v);
    }

    public static double[] calculate(int year, int month, int day, double lat, double lon, String zone) {
        double[] sun = solar(year, month, day);
        double decl = sun[0], eq = sun[1];
        TimeZone tz = TimeZone.getTimeZone(zone);
        Calendar noon = new GregorianCalendar(tz);
        noon.clear(); noon.set(year, month-1, day, 12, 0, 0);
        double offset = tz.getOffset(noon.getTimeInMillis()) / 3600000.0;
        double solarNoon = 12.0 + offset - lon/15.0 - eq/60.0;
        double fajr = solarNoon - hourAngle(lat, decl, -18.0)/15.0;
        double sunrise = solarNoon - hourAngle(lat, decl, -0.833)/15.0;
        double sunset = solarNoon + hourAngle(lat, decl, -0.833)/15.0;
        double asrAltitude = Math.atan(1.0 / (1.0 + Math.tan(Math.abs((lat-decl)*D2R)))) / D2R;
        double asr = solarNoon + hourAngle(lat, decl, asrAltitude)/15.0;
        double isha = solarNoon + hourAngle(lat, decl, -17.0)/15.0;
        return new double[]{fajr, solarNoon + 1.0/60.0, asr, sunset, isha};
    }

    public static long toEpoch(int year, int month, int day, double hours, String zone) {
        TimeZone tz = TimeZone.getTimeZone(zone);
        Calendar c = new GregorianCalendar(tz);
        c.clear(); c.set(year, month-1, day, 0, 0, 0);
        long millis = Math.round(hours * 3600000.0);
        return c.getTimeInMillis() + millis;
    }
}