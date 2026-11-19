package com.oibsip.unitconverter;

import java.time.ZoneId;

public class City {
    public final String name;
    public final String country;
    public final String zoneId;

    public City(String name, String country, String zoneId) {
        this.name = name;
        this.country = country;
        this.zoneId = zoneId;
    }

    public ZoneId getZone() {
        return ZoneId.of(zoneId);
    }

    public String displayName() {
        return name + ", " + country;
    }

    public String fullLabel() {
        return displayName() + " · " + zoneId;
    }

    @Override
    public String toString() {
        return fullLabel();
    }
}
