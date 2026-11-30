package ua.hogwarts.tv.launcher;

import org.junit.Assert;
import org.junit.Test;
import ua.hogwarts.tv.launcher.model.CatalogData;
import ua.hogwarts.tv.launcher.model.Scene;
import ua.hogwarts.tv.launcher.model.Technique;

import java.util.HashSet;
import java.util.Set;

public class CatalogDataTest {

    @Test
    public void testEightHogwartsScenes() {
        Assert.assertEquals(8, CatalogData.SCENES.size());
        Set<String> sceneIds = new HashSet<>();
        for (Scene s : CatalogData.SCENES) {
            sceneIds.add(s.getId());
            Assert.assertNotNull(s.getName());
            Assert.assertNotNull(s.getImageAsset());
            Assert.assertNotNull(s.getThumbAsset());
            Assert.assertNotNull("Кожен розділ Гоґвортсу повинен мати цитату", CatalogData.QUOTES.get(s.getId()));
        }
        Assert.assertEquals(8, sceneIds.size());
        Assert.assertTrue(sceneIds.contains("hogwarts_lake"));
        Assert.assertTrue(sceneIds.contains("great_hall"));
        Assert.assertTrue(sceneIds.contains("diagon_alley"));
        Assert.assertTrue(sceneIds.contains("hogwarts_express"));
        Assert.assertTrue(sceneIds.contains("library_candles"));
        Assert.assertTrue(sceneIds.contains("burrow_garden"));
        Assert.assertTrue(sceneIds.contains("quidditch_twilight"));
        Assert.assertTrue(sceneIds.contains("hogsmeade_winter"));
    }

    @Test
    public void testSixHogwartsSpells() {
        Assert.assertEquals(6, CatalogData.TECHNIQUES.size());
        Assert.assertEquals("golden_snitch", CatalogData.TECHNIQUES.get(0).getId());
        Assert.assertEquals("patronus", CatalogData.TECHNIQUES.get(1).getId());
        Assert.assertEquals("lumos", CatalogData.TECHNIQUES.get(2).getId());
        Set<String> spellIds = new HashSet<>();
        for (Technique t : CatalogData.TECHNIQUES) {
            spellIds.add(t.getId());
            Assert.assertNotNull(t.getName());
            Assert.assertNotNull(t.getCue());
            Assert.assertNotNull(t.getDescription());
        }
        String[] required = new String[]{
                "golden_snitch", "patronus", "lumos", "phoenix_flame", "time_turner", "owl_post"
        };
        for (String req : required) {
            Assert.assertTrue("Закляття " + req + " має бути присутнє", spellIds.contains(req));
        }
    }

    @Test
    public void testMusicTracksAndHighlightSounds() {
        Assert.assertEquals(3, CatalogData.MUSIC_TRACKS.size());
        Assert.assertEquals(6, CatalogData.HIGHLIGHT_SOUNDS.size());
    }

    @Test
    public void testAppAliasMatching() {
        Assert.assertEquals("youtube", CatalogData.matchKind("com.google.android.youtube.tv", "YouTube on TV"));
        Assert.assertEquals("smarttube", CatalogData.matchKind("com.teamsmart.videomanager.tv", "SmartTube"));
        Assert.assertEquals("lampa", CatalogData.matchKind("top.rootintech.lampa", "Lampa"));
        Assert.assertEquals("uakino", CatalogData.matchKind("ua.kino.client", "UAKino"));
        Assert.assertEquals("kodi", CatalogData.matchKind("org.xbmc.kodi", "Kodi"));
        Assert.assertEquals("tvbro", CatalogData.matchKind("com.phlox.tvwebbrowser", "Browser"));
        Assert.assertEquals("kyivstar", CatalogData.matchKind("ua.kyivstar.tv", "Київстар ТБ"));
        Assert.assertEquals("sweettv", CatalogData.matchKind("tv.sweet.player", "SWEET.TV"));
        Assert.assertEquals("primevideo", CatalogData.matchKind("com.amazon.amazonvideo.livingroom", "Prime Video"));
    }
}
