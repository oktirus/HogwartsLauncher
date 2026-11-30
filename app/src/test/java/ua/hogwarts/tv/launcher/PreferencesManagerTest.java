package ua.hogwarts.tv.launcher;

import android.content.SharedPreferences;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import ua.hogwarts.tv.launcher.model.CatalogData;
import ua.hogwarts.tv.launcher.prefs.PreferencesManager;

import java.util.*;

public class PreferencesManagerTest {

    private static class MockSharedPreferences implements SharedPreferences {
        private final Map<String, Object> values = new HashMap<>();

        @Override public Map<String, ?> getAll() { return new HashMap<>(values); }
        @Override public String getString(String key, String defValue) {
            Object v = values.get(key);
            return v instanceof String ? (String) v : defValue;
        }
        @Override public Set<String> getStringSet(String key, Set<String> defValues) { return defValues; }
        @Override public int getInt(String key, int defValue) {
            Object v = values.get(key);
            return v instanceof Integer ? (Integer) v : defValue;
        }
        @Override public long getLong(String key, long defValue) { return defValue; }
        @Override public float getFloat(String key, float defValue) {
            Object v = values.get(key);
            return v instanceof Float ? (Float) v : defValue;
        }
        @Override public boolean getBoolean(String key, boolean defValue) {
            Object v = values.get(key);
            return v instanceof Boolean ? (Boolean) v : defValue;
        }
        @Override public boolean contains(String key) { return values.containsKey(key); }
        @Override public Editor edit() { return new MockEditor(this); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {}

        private static class MockEditor implements Editor {
            private final MockSharedPreferences parent;
            private final Map<String, Object> temp = new HashMap<>();
            private final Set<String> removed = new HashSet<>();

            MockEditor(MockSharedPreferences parent) { this.parent = parent; }
            @Override public Editor putString(String key, String value) { temp.put(key, value); return this; }
            @Override public Editor putStringSet(String key, Set<String> values) { return this; }
            @Override public Editor putInt(String key, int value) { temp.put(key, value); return this; }
            @Override public Editor putLong(String key, long value) { return this; }
            @Override public Editor putFloat(String key, float value) { temp.put(key, value); return this; }
            @Override public Editor putBoolean(String key, boolean value) { temp.put(key, value); return this; }
            @Override public Editor remove(String key) { removed.add(key); return this; }
            @Override public Editor clear() { temp.clear(); removed.addAll(parent.values.keySet()); return this; }
            @Override public boolean commit() { apply(); return true; }
            @Override public void apply() {
                for (String r : removed) parent.values.remove(r);
                parent.values.putAll(temp);
            }
        }
    }

    private PreferencesManager pm;

    @Before
    public void setUp() {
        pm = new PreferencesManager(new MockSharedPreferences());
    }

    @Test
    public void testFreshHogwartsDefaults() {
        Assert.assertEquals(CatalogData.DEFAULT_SCENE_ID, pm.getScene());
        Assert.assertTrue(pm.isAudioEnabled());
        Assert.assertTrue(pm.isAmbienceEnabled());
        Assert.assertEquals(0.45f, pm.getVolume(), 0.001f);
        Assert.assertEquals(0.22f, pm.getMusicVolume(), 0.001f);
        Assert.assertEquals(CatalogData.DEFAULT_MUSIC_ID, pm.getMusicTrack());
        Assert.assertEquals(CatalogData.DEFAULT_TECHNIQUE_ID, pm.getTechnique());
        Assert.assertEquals(CatalogData.DEFAULT_HIGHLIGHT_SOUND_ID, pm.getHighlightSound());
        Assert.assertTrue(pm.isMotionEnabled());
        Assert.assertEquals(60, pm.getRotationSeconds());
        Assert.assertEquals(900, pm.getIdleSeconds());
        Assert.assertEquals("harry", pm.getRunnerHero());
        Assert.assertNull(pm.getPins());
    }

    @Test
    public void testSavedSettingsSurviveReinstantiation() {
        MockSharedPreferences saved = new MockSharedPreferences();
        PreferencesManager previous = new PreferencesManager(saved);
        previous.setMotionEnabled(false);
        previous.setAudioEnabled(false);
        previous.setAmbienceEnabled(false);
        previous.setRotationSeconds(0);
        previous.setIdleSeconds(300);
        previous.setTechnique("patronus");
        previous.setScene("great_hall");
        Map<String, ?> before = saved.getAll();

        PreferencesManager updated = new PreferencesManager(saved);
        Assert.assertFalse(updated.isMotionEnabled());
        Assert.assertFalse(updated.isAudioEnabled());
        Assert.assertFalse(updated.isAmbienceEnabled());
        Assert.assertEquals(0, updated.getRotationSeconds());
        Assert.assertEquals(300, updated.getIdleSeconds());
        Assert.assertEquals("patronus", updated.getTechnique());
        Assert.assertEquals("great_hall", updated.getScene());
        Assert.assertEquals(before, saved.getAll());
        updated.setIdleSeconds(0);
        Assert.assertEquals("Explicitly disabled idle stays disabled", 0,
                new PreferencesManager(saved).getIdleSeconds());
    }

    @Test
    public void testUnknownIdsFallbackToCatalogDefaults() {
        pm.setScene("unknown_scene_xyz");
        pm.setMusicTrack("unknown_music_123");
        pm.setTechnique("unknown_spell_abc");
        pm.setHighlightSound("unknown_cue_999");

        Assert.assertEquals(CatalogData.DEFAULT_SCENE_ID, pm.getScene());
        Assert.assertEquals(CatalogData.DEFAULT_MUSIC_ID, pm.getMusicTrack());
        Assert.assertEquals(CatalogData.DEFAULT_TECHNIQUE_ID, pm.getTechnique());
        Assert.assertEquals(CatalogData.DEFAULT_HIGHLIGHT_SOUND_ID, pm.getHighlightSound());
    }

    @Test
    public void testVolumeClamping() {
        pm.setVolume(-0.5f);
        pm.setMusicVolume(1.75f);
        Assert.assertEquals(0.0f, pm.getVolume(), 0.001f);
        Assert.assertEquals(1.0f, pm.getMusicVolume(), 0.001f);
    }

    @Test
    public void testPinsPersistenceAndClear() {
        pm.setPins(Arrays.asList("preview.uakino", "preview.lampa", "preview.kodi"));
        List<String> pins = pm.getPins();
        Assert.assertNotNull(pins);
        Assert.assertEquals(Arrays.asList("preview.uakino", "preview.lampa", "preview.kodi"), pins);

        pm.setPins(Collections.emptyList());
        Assert.assertNotNull(pm.getPins());
        Assert.assertTrue(pm.getPins().isEmpty());

        pm.setPins(null);
        Assert.assertNull(pm.getPins());
    }

    @Test
    public void testRunnerThreeHeroesBestScoresAreIndependent() {
        pm.setRunnerHero("hedwig");
        Assert.assertEquals("hedwig", pm.getRunnerHero());
        pm.setRunnerHero("snitch");
        Assert.assertEquals("snitch", pm.getRunnerHero());
        pm.setRunnerHero("invalid");
        Assert.assertEquals("harry", pm.getRunnerHero());

        pm.setRunnerBest("harry", 420);
        pm.setRunnerBest("hedwig", 780);
        pm.setRunnerBest("snitch", 950);
        pm.setRunnerBest("harry", 120); // Lower score must not overwrite best

        Assert.assertEquals(420, pm.getRunnerBest("harry"));
        Assert.assertEquals(780, pm.getRunnerBest("hedwig"));
        Assert.assertEquals(950, pm.getRunnerBest("snitch"));
    }
}
