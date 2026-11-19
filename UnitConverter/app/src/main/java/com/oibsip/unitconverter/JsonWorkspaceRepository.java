package com.oibsip.unitconverter;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * SharedPreferences-backed implementation of {@link WorkspaceRepository}.
 *
 * <p>One complete JSON snapshot is written with {@code commit()}, so each
 * mutation is atomic. A corrupt snapshot is backed up, reset to empty and
 * reported to the UI through {@link #consumeRecoveryNotice()}.</p>
 */
public class JsonWorkspaceRepository implements WorkspaceRepository {

    private static final String PREFS_NAME = "unit_converter_workspaces";
    private static final String KEY_STORE = "store_v1";
    private static final String KEY_BACKUP = "corrupt_backup_v1";
    private static final String KEY_NOTICE = "recovery_notice";

    private final SharedPreferences prefs;
    private List<Workspace> workspaces = new ArrayList<>();
    private List<String> recentIds = new ArrayList<>();

    public JsonWorkspaceRepository(Context context) {
        prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        loadOrRecover();
    }

    private void loadOrRecover() {
        String raw = prefs.getString(KEY_STORE, null);
        if (raw == null) {
            workspaces = new ArrayList<>();
            recentIds = new ArrayList<>();
            return;
        }
        try {
            WorkspaceJson.StoreData data = WorkspaceJson.parse(raw);
            workspaces = new ArrayList<>(data.workspaces);
            recentIds = new ArrayList<>(data.recentIds);
        } catch (WorkspaceJson.ValidationException e) {
            // Preserve the unreadable data, start clean, and tell the user once.
            prefs.edit()
                    .putString(KEY_BACKUP, raw)
                    .putString(KEY_STORE, WorkspaceJson.serialize(
                            Collections.<Workspace>emptyList(), Collections.<String>emptyList()))
                    .putBoolean(KEY_NOTICE, true)
                    .commit();
            workspaces = new ArrayList<>();
            recentIds = new ArrayList<>();
        }
    }

    private boolean persist() {
        String json = WorkspaceJson.serialize(workspaces, recentIds);
        boolean ok = prefs.edit().putString(KEY_STORE, json).commit();
        if (!ok) reloadFromPrefs();
        return ok;
    }

    private void reloadFromPrefs() {
        String raw = prefs.getString(KEY_STORE, null);
        try {
            WorkspaceJson.StoreData data = WorkspaceJson.parse(raw);
            workspaces = new ArrayList<>(data.workspaces);
            recentIds = new ArrayList<>(data.recentIds);
        } catch (WorkspaceJson.ValidationException e) {
            workspaces = new ArrayList<>();
            recentIds = new ArrayList<>();
        }
    }

    private Workspace find(String id) {
        if (id == null) return null;
        for (Workspace workspace : workspaces) {
            if (id.equals(workspace.id)) return workspace;
        }
        return null;
    }

    private int indexOf(String id) {
        for (int i = 0; i < workspaces.size(); i++) {
            if (workspaces.get(i).id.equals(id)) return i;
        }
        return -1;
    }

    private boolean replace(Workspace updated) {
        int index = indexOf(updated.id);
        if (index < 0) return false;
        workspaces.set(index, updated);
        return persist();
    }

    @Override
    public List<Workspace> loadAll() {
        return Collections.unmodifiableList(new ArrayList<>(workspaces));
    }

    @Override
    public List<Workspace> getRecents(int limit) {
        int max = limit <= 0 ? WorkspaceJson.MAX_RECENTS : Math.min(limit, WorkspaceJson.MAX_RECENTS);
        List<Workspace> result = new ArrayList<>();
        for (String id : recentIds) {
            if (result.size() >= max) break;
            Workspace workspace = find(id);
            if (workspace != null) result.add(workspace);
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public List<Workspace> getFavourites() {
        List<Workspace> result = new ArrayList<>();
        for (Workspace workspace : workspaces) {
            if (workspace.favourite) result.add(workspace);
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public Workspace create(String name, String configJson) {
        // Validate before mutating so a bad name never produces a broken store.
        try {
            WorkspaceJson.validateName(name);
        } catch (WorkspaceJson.ValidationException e) {
            return null;
        }
        try {
            ConversionConfig.fromJson(configJson);
        } catch (ConversionConfig.ValidationException | RuntimeException e) {
            return null;
        }
        if (workspaces.size() >= WorkspaceJson.MAX_WORKSPACES) return null;

        String id = UUID.randomUUID().toString().replace("-", "");
        long now = System.currentTimeMillis();
        Workspace workspace = new Workspace(id, name.trim(), configJson, now, now, 0, false);
        workspaces.add(workspace);
        recentIds.add(0, id);
        trimRecents();
        if (!persist()) return null;
        return workspace;
    }

    @Override
    public boolean rename(String id, String newName) {
        Workspace workspace = find(id);
        if (workspace == null) return false;
        try {
            WorkspaceJson.validateName(newName);
        } catch (WorkspaceJson.ValidationException e) {
            return false;
        }
        return replace(workspace.renamed(newName.trim()));
    }

    @Override
    public boolean delete(String id) {
        if (indexOf(id) < 0) return false;
        workspaces.remove(indexOf(id));
        recentIds.remove(id);
        return persist();
    }

    @Override
    public boolean setFavourite(String id, boolean favourite) {
        Workspace workspace = find(id);
        return workspace != null && replace(workspace.withFavourite(favourite));
    }

    @Override
    public boolean saveConfig(String id, String configJson) {
        Workspace workspace = find(id);
        if (workspace == null) return false;
        try {
            ConversionConfig.fromJson(configJson);
        } catch (ConversionConfig.ValidationException | RuntimeException e) {
            return false;
        }
        return replace(workspace.withConfig(configJson));
    }

    @Override
    public Workspace touch(String id) {
        Workspace workspace = find(id);
        if (workspace == null) return null;
        Workspace updated = workspace.touched(System.currentTimeMillis());
        workspaces.set(indexOf(id), updated);
        recentIds.remove(id);
        recentIds.add(0, id);
        trimRecents();
        if (!persist()) return null;
        return updated;
    }

    @Override
    public boolean consumeRecoveryNotice() {
        boolean noticed = prefs.getBoolean(KEY_NOTICE, false);
        if (noticed) {
            prefs.edit().putBoolean(KEY_NOTICE, false).commit();
        }
        return noticed;
    }

    private void trimRecents() {
        while (recentIds.size() > WorkspaceJson.MAX_RECENTS) {
            recentIds.remove(recentIds.size() - 1);
        }
    }
}
