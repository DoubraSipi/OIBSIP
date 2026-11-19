package com.oibsip.unitconverter;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure serialization/validation for the versioned QuickSpace store.
 * No Android APIs here so the format can be unit-tested on the JVM.
 */
public final class WorkspaceJson {

    public static final int VERSION = 1;
    public static final int MAX_RECENTS = 30;
    public static final int MAX_WORKSPACES = 100;

    private static final int MAX_NAME_LENGTH = 60;
    private static final int MAX_ID_LENGTH = 64;

    private WorkspaceJson() {
    }

    public static final class StoreData {
        public final List<Workspace> workspaces;
        public final List<String> recentIds;

        StoreData(List<Workspace> workspaces, List<String> recentIds) {
            this.workspaces = workspaces;
            this.recentIds = recentIds;
        }
    }

    public static final class ValidationException extends Exception {
        public ValidationException(String message) {
            super(message);
        }
    }

    /** Serializes a complete snapshot; callers write this string atomically. */
    public static String serialize(List<Workspace> workspaces, List<String> recentIds) {
        JSONObject root = new JSONObject();
        try {
            root.put("version", VERSION);
            JSONArray array = new JSONArray();
            if (workspaces != null) {
                for (Workspace workspace : workspaces) {
                    if (workspace == null) continue;
                    JSONObject object = new JSONObject();
                    object.put("id", workspace.id);
                    object.put("name", workspace.name);
                    object.put("config", workspace.configJson);
                    object.put("createdAt", workspace.createdAt);
                    object.put("lastUsedAt", workspace.lastUsedAt);
                    object.put("usageCount", workspace.usageCount);
                    object.put("favourite", workspace.favourite);
                    array.put(object);
                }
            }
            root.put("workspaces", array);

            Set<String> ids = new HashSet<>();
            if (workspaces != null) {
                for (Workspace workspace : workspaces) {
                    if (workspace != null) ids.add(workspace.id);
                }
            }
            JSONArray recents = new JSONArray();
            if (recentIds != null) {
                LinkedHashSet<String> clean = new LinkedHashSet<>();
                for (String id : recentIds) {
                    if (id != null && ids.contains(id) && clean.size() < MAX_RECENTS) {
                        clean.add(id);
                    }
                }
                for (String id : clean) recents.put(id);
            }
            root.put("recentIds", recents);
        } catch (JSONException e) {
            throw new IllegalStateException("Could not serialize workspace store", e);
        }
        return root.toString();
    }

    /**
     * Parses a store. A structurally invalid store is rejected so the caller can
     * back it up and recover. Individual bad workspace entries are skipped.
     */
    public static StoreData parse(String json) throws ValidationException {
        if (json == null || json.trim().isEmpty()) {
            throw new ValidationException("Empty workspace store");
        }
        JSONObject root;
        try {
            root = new JSONObject(json);
        } catch (JSONException e) {
            throw new ValidationException("Malformed workspace store");
        }
        int version = root.optInt("version", -1);
        if (version != VERSION) {
            throw new ValidationException("Unsupported workspace store version");
        }
        Object rawWorkspaces = root.opt("workspaces");
        if (!(rawWorkspaces instanceof JSONArray)) {
            throw new ValidationException("Workspace list missing");
        }
        JSONArray array = (JSONArray) rawWorkspaces;
        List<Workspace> workspaces = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < array.length() && workspaces.size() < MAX_WORKSPACES; i++) {
            Object raw = array.opt(i);
            if (!(raw instanceof JSONObject)) continue;
            try {
                Workspace workspace = parseWorkspace((JSONObject) raw);
                if (seen.add(workspace.id)) workspaces.add(workspace);
            } catch (ValidationException ignored) {
                // Skip a single corrupt entry instead of discarding the whole store.
            }
        }

        List<String> recentIds = new ArrayList<>();
        Object rawRecents = root.opt("recentIds");
        if (rawRecents instanceof JSONArray) {
            JSONArray recents = (JSONArray) rawRecents;
            for (int i = 0; i < recents.length() && recentIds.size() < MAX_RECENTS; i++) {
                Object id = recents.opt(i);
                if (id instanceof String && !recentIds.contains(id)) {
                    recentIds.add((String) id);
                }
            }
        }
        return new StoreData(workspaces, recentIds);
    }

    public static Workspace parseWorkspace(JSONObject object) throws ValidationException {
        String id = object.optString("id", null);
        String name = object.optString("name", null);
        String config = object.optString("config", null);
        validateId(id);
        validateName(name);
        if (config == null || config.trim().isEmpty()) {
            throw new ValidationException("Missing workspace configuration");
        }
        try {
            ConversionConfig.fromJson(config);
        } catch (ConversionConfig.ValidationException e) {
            throw new ValidationException("Invalid workspace configuration");
        }
        long createdAt = object.optLong("createdAt", -1L);
        long lastUsedAt = object.optLong("lastUsedAt", -1L);
        int usageCount = object.optInt("usageCount", -1);
        if (createdAt < 0 || lastUsedAt < 0 || usageCount < 0) {
            throw new ValidationException("Invalid workspace metadata");
        }
        boolean favourite = object.optBoolean("favourite", false);
        return new Workspace(id, name, config, createdAt, lastUsedAt, usageCount, favourite);
    }

    public static void validateName(String name) throws ValidationException {
        if (name == null) throw new ValidationException("Missing workspace name");
        String trimmed = name.trim();
        if (trimmed.isEmpty()) throw new ValidationException("Empty workspace name");
        if (trimmed.length() > MAX_NAME_LENGTH) throw new ValidationException("Workspace name too long");
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c < 32 || c == 127) throw new ValidationException("Invalid characters in workspace name");
        }
    }

    private static void validateId(String id) throws ValidationException {
        if (id == null || id.isEmpty() || id.length() > MAX_ID_LENGTH) {
            throw new ValidationException("Invalid workspace id");
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            boolean valid = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_';
            if (!valid) throw new ValidationException("Invalid workspace id");
        }
    }
}
