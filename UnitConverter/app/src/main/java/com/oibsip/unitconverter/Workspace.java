package com.oibsip.unitconverter;

import java.util.List;

/** A saved QuickSpace configuration. Immutable; mutations return new instances. */
public final class Workspace {

    public final String id;
    public final String name;
    public final String configJson;
    public final long createdAt;
    public final long lastUsedAt;
    public final int usageCount;
    public final boolean favourite;

    public Workspace(String id, String name, String configJson, long createdAt,
            long lastUsedAt, int usageCount, boolean favourite) {
        this.id = id;
        this.name = name;
        this.configJson = configJson;
        this.createdAt = createdAt;
        this.lastUsedAt = lastUsedAt;
        this.usageCount = usageCount;
        this.favourite = favourite;
    }

    public ConversionConfig config() {
        try {
            return ConversionConfig.fromJson(configJson);
        } catch (ConversionConfig.ValidationException e) {
            return null;
        }
    }

    public Workspace renamed(String newName) {
        return new Workspace(id, newName, configJson, createdAt, lastUsedAt, usageCount, favourite);
    }

    public Workspace withConfig(String newConfigJson) {
        return new Workspace(id, name, newConfigJson, createdAt, lastUsedAt, usageCount, favourite);
    }

    public Workspace withFavourite(boolean value) {
        return new Workspace(id, name, configJson, createdAt, lastUsedAt, usageCount, value);
    }

    public Workspace touched(long now) {
        return new Workspace(id, name, configJson, createdAt, now, usageCount + 1, favourite);
    }

    /** Short human-readable description derived from the shared config. */
    public String describe() {
        ConversionConfig config = config();
        if (config == null) return "Unreadable configuration";
        String type;
        if (ConversionConfig.TYPE_UNIT.equals(config.getType())) type = "Units";
        else if (ConversionConfig.TYPE_CURRENCY.equals(config.getType())) type = "Currency";
        else if (ConversionConfig.TYPE_TIMEZONE.equals(config.getType())) type = "Time zone";
        else if (ConversionConfig.TYPE_TIME.equals(config.getType())) type = "Time";
        else type = "Calculation";

        String detail = config.getSource() != null ? config.getSource() : "";
        List<String> targets = config.getTargets();
        if (!targets.isEmpty()) {
            detail += detail.isEmpty() ? targets.get(0) : " → " + targets.get(0);
            if (targets.size() > 1) detail += " +" + (targets.size() - 1);
        }
        return type + (detail.isEmpty() ? "" : " · " + detail);
    }
}
