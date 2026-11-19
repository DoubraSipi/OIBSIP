package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class WorkspaceJsonTest {

    private static String config(String source, String... targets) throws Exception {
        return ConversionConfig.builder(ConversionConfig.TYPE_UNIT)
                .value("1")
                .source(source)
                .targets(Arrays.asList(targets))
                .note(Converter.LENGTH)
                .build()
                .toJson();
    }

    private static Workspace workspace(String id, String name, String configJson, boolean favourite) {
        return new Workspace(id, name, configJson, 1000L, 2000L, 3, favourite);
    }

    @Test
    public void roundTripPreservesAllFields() throws Exception {
        String config = config("Metre", "Kilometre", "Foot");
        List<Workspace> workspaces = Arrays.asList(
                workspace("id1", "Daily lengths", config, true),
                workspace("id2", "Travel", config, false));
        List<String> recents = Arrays.asList("id2", "id1");

        String json = WorkspaceJson.serialize(workspaces, recents);
        WorkspaceJson.StoreData data = WorkspaceJson.parse(json);

        assertEquals(2, data.workspaces.size());
        Workspace first = data.workspaces.get(0);
        assertEquals("id1", first.id);
        assertEquals("Daily lengths", first.name);
        assertEquals(config, first.configJson);
        assertEquals(1000L, first.createdAt);
        assertEquals(2000L, first.lastUsedAt);
        assertEquals(3, first.usageCount);
        assertTrue(first.favourite);
        assertFalse(data.workspaces.get(1).favourite);
        assertEquals(Arrays.asList("id2", "id1"), data.recentIds);
    }

    @Test
    public void versionIsWrittenAndEnforced() throws Exception {
        String json = WorkspaceJson.serialize(new ArrayList<Workspace>(), new ArrayList<String>());
        JSONObject object = new JSONObject(json);
        assertEquals(1, object.getInt("version"));

        object.put("version", 2);
        try {
            WorkspaceJson.parse(object.toString());
            fail("Expected ValidationException");
        } catch (WorkspaceJson.ValidationException expected) {
            assertTrue(expected.getMessage().contains("version"));
        }
    }

    @Test
    public void structurallyInvalidStoresAreRejected() {
        assertRejected(null);
        assertRejected("");
        assertRejected("  ");
        assertRejected("{not json");
        assertRejected("[]");
        assertRejected("{}");
        assertRejected("{\"version\":1}");
        assertRejected("{\"version\":1,\"workspaces\":\"nope\"}");
    }

    @Test
    public void individualCorruptEntriesAreSkipped() throws Exception {
        String config = config("Metre", "Kilometre");
        JSONObject root = new JSONObject();
        root.put("version", 1);
        JSONArray array = new JSONArray();

        JSONObject good = new JSONObject();
        good.put("id", "good1");
        good.put("name", "Good");
        good.put("config", config);
        good.put("createdAt", 1L);
        good.put("lastUsedAt", 1L);
        good.put("usageCount", 0);
        array.put(good);

        JSONObject badConfig = new JSONObject();
        badConfig.put("id", "bad1");
        badConfig.put("name", "Bad config");
        badConfig.put("config", "{invalid");
        badConfig.put("createdAt", 1L);
        badConfig.put("lastUsedAt", 1L);
        badConfig.put("usageCount", 0);
        array.put(badConfig);

        JSONObject badId = new JSONObject();
        badId.put("id", "bad id with spaces");
        badId.put("name", "Bad id");
        badId.put("config", config);
        badId.put("createdAt", 1L);
        badId.put("lastUsedAt", 1L);
        badId.put("usageCount", 0);
        array.put(badId);

        JSONObject badMetadata = new JSONObject();
        badMetadata.put("id", "badMeta");
        badMetadata.put("name", "Bad metadata");
        badMetadata.put("config", config);
        badMetadata.put("createdAt", -1L);
        badMetadata.put("lastUsedAt", 1L);
        badMetadata.put("usageCount", 0);
        array.put(badMetadata);

        root.put("workspaces", array);
        root.put("recentIds", new JSONArray(Arrays.asList("good1", "bad1")));

        WorkspaceJson.StoreData data = WorkspaceJson.parse(root.toString());
        assertEquals(1, data.workspaces.size());
        assertEquals("good1", data.workspaces.get(0).id);
        // Unknown ids may remain in the file, but serialization prunes them.
        String clean = WorkspaceJson.serialize(data.workspaces, data.recentIds);
        WorkspaceJson.StoreData reparsed = WorkspaceJson.parse(clean);
        assertEquals(Arrays.asList("good1"), reparsed.recentIds);
    }

    @Test
    public void recentsAreCappedAndDeduplicated() throws Exception {
        String config = config("Metre", "Foot");
        List<Workspace> workspaces = new ArrayList<>();
        List<String> recents = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            workspaces.add(workspace("id" + i, "Workspace " + i, config, false));
            recents.add("id" + i);
            recents.add("id" + i); // duplicate
        }

        String json = WorkspaceJson.serialize(workspaces, recents);
        WorkspaceJson.StoreData data = WorkspaceJson.parse(json);
        assertEquals(WorkspaceJson.MAX_RECENTS, data.recentIds.size());
        assertEquals("id0", data.recentIds.get(0));
        assertEquals(WorkspaceJson.MAX_RECENTS - 1, data.recentIds.indexOf(
                "id" + (WorkspaceJson.MAX_RECENTS - 1)));
    }

    @Test
    public void nameValidation() {
        for (String bad : Arrays.asList(null, "", "   ", controlName(), longName())) {
            try {
                WorkspaceJson.validateName(bad);
                fail("Expected ValidationException for name: " + bad);
            } catch (WorkspaceJson.ValidationException expected) {
                assertNotNull(expected.getMessage());
            }
        }
        try {
            WorkspaceJson.validateName("  Valid name  ");
        } catch (WorkspaceJson.ValidationException e) {
            fail("Valid name rejected: " + e.getMessage());
        }
    }

    @Test
    public void workspaceHelpersBehave() throws Exception {
        String config = config("Metre", "Kilometre", "Foot");
        Workspace workspace = workspace("id1", "Name", config, false);

        Workspace touched = workspace.touched(5000L);
        assertEquals(4, touched.usageCount);
        assertEquals(5000L, touched.lastUsedAt);
        assertEquals("Name", touched.name);

        Workspace renamed = workspace.renamed("New name");
        assertEquals("New name", renamed.name);
        assertTrue(workspace.withFavourite(true).favourite);
        assertNotNull(workspace.config());
        assertTrue(workspace.describe().startsWith("Units"));
        assertTrue(workspace.describe().contains("Metre"));
    }

    @Test
    public void unreadableConfigYieldsNullAndFallbackDescription() {
        Workspace broken = new Workspace("id", "Broken", "{bad", 1, 1, 0, false);
        assertEquals(null, broken.config());
        assertEquals("Unreadable configuration", broken.describe());
    }

    private static void assertRejected(String json) {
        try {
            WorkspaceJson.parse(json);
            fail("Expected ValidationException for: " + json);
        } catch (WorkspaceJson.ValidationException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    private static String controlName() {
        return "Bad\nName";
    }

    private static String longName() {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < 61; i++) builder.append('x');
        return builder.toString();
    }
}
