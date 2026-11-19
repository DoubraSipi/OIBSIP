package com.oibsip.unitconverter;

import java.util.List;

/**
 * Storage contract for QuickSpace workspaces.
 *
 * <p>Every mutating method reports success so callers can surface a failure to
 * the user. Implementations must write atomically and never lose the previous
 * store when a write fails.</p>
 */
public interface WorkspaceRepository {

    List<Workspace> loadAll();

    List<Workspace> getRecents(int limit);

    List<Workspace> getFavourites();

    Workspace create(String name, String configJson);

    boolean rename(String id, String newName);

    boolean delete(String id);

    boolean setFavourite(String id, boolean favourite);

    boolean saveConfig(String id, String configJson);

    /** Records a use: bumps the counter, refreshes last-used and recency. */
    Workspace touch(String id);

    /** True once when a corrupt store was detected and backed up. */
    boolean consumeRecoveryNotice();
}
