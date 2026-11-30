package ua.hogwarts.tv.launcher;

import android.content.res.AssetManager;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import ua.hogwarts.tv.launcher.game.RunnerCue;
import ua.hogwarts.tv.launcher.model.CatalogData;
import ua.hogwarts.tv.launcher.model.HighlightSound;
import ua.hogwarts.tv.launcher.model.MusicTrack;
import ua.hogwarts.tv.launcher.model.Scene;
import ua.hogwarts.tv.launcher.model.Technique;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.Assert.assertTrue;

/**
 * Verifies every declared scene, thumbnail, icon prop, effect plate, runner sprite,
 * font, music loop, and SFX asset actually exists and is non-empty inside APK assets.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public class CatalogAssetsTest {

    private void assertAssetPresent(AssetManager assets, String path) throws IOException {
        try (InputStream is = assets.open(path)) {
            int firstByte = is.read();
            assertTrue("Asset must be non-empty: " + path, firstByte >= 0);
        }
    }

    @Test
    public void allScenesAndThumbsExist() throws IOException {
        AssetManager assets = RuntimeEnvironment.getApplication().getAssets();
        for (Scene scene : CatalogData.SCENES) {
            assertAssetPresent(assets, scene.getImageAsset());
            assertAssetPresent(assets, scene.getThumbAsset());
        }
    }

    @Test
    public void allTwentyAppAndArchivePropIconsExist() throws IOException {
        AssetManager assets = RuntimeEnvironment.getApplication().getAssets();
        assertAssetPresent(assets, "icons/icon-archive.webp");
        for (CatalogData.AppDefinition app : CatalogData.KNOWN_APPS) {
            assertAssetPresent(assets, "icons/icon-" + app.kind + ".webp");
        }
    }

    @Test
    public void allEffectAndRunnerSpritesExist() throws IOException {
        AssetManager assets = RuntimeEnvironment.getApplication().getAssets();
        String[] required = {
                "effects/effect-golden_snitch-idle.webp",
                "effects/effect-golden_snitch-jump.webp",
                "game/hogwarts-skyline.webp",
                "game/game-harry-motion.webp",
                "game/game-harry-slide.webp",
                "game/game-hedwig-motion.webp",
                "game/game-hedwig-slide.webp",
                "game/obstacle-cauldron.webp",
                "game/obstacle-tower.webp",
                "game/obstacle-bludger.webp"
        };
        for (String path : required) {
            assertAssetPresent(assets, path);
        }
    }

    @Test
    public void allFontsAndAudioFilesExist() throws IOException {
        AssetManager assets = RuntimeEnvironment.getApplication().getAssets();
        String[] fonts = {
                "fonts/Philosopher-Regular.ttf",
                "fonts/Philosopher-Bold.ttf",
                "fonts/Philosopher-Italic.ttf",
                "fonts/Philosopher-BoldItalic.ttf",
                "fonts/Montserrat.ttf"
        };
        for (String path : fonts) {
            assertAssetPresent(assets, path);
        }

        assertAssetPresent(assets, "audio/hp-ui-chime.wav");
        for (MusicTrack track : CatalogData.MUSIC_TRACKS) {
            assertAssetPresent(assets, track.getAssetPath());
        }
        for (HighlightSound hs : CatalogData.HIGHLIGHT_SOUNDS) {
            assertAssetPresent(assets, hs.getCueAsset());
        }
        for (Technique tech : CatalogData.TECHNIQUES) {
            assertAssetPresent(assets, "audio/hp-" + tech.getId() + "-confirm.wav");
        }
        for (RunnerCue cue : RunnerCue.values()) {
            assertAssetPresent(assets, "audio/runner/" + cue.assetName + ".wav");
        }
    }
}
