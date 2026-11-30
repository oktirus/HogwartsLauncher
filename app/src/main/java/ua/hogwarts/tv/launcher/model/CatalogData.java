package ua.hogwarts.tv.launcher.model;

import java.util.*;

public class CatalogData {

    public static int parseColor(String hex) {
        if (hex == null || !hex.startsWith("#")) return 0xFFFFFFFF;
        String clean = hex.substring(1);
        if (clean.length() == 6) {
            return 0xFF000000 | (int) Long.parseLong(clean, 16);
        } else if (clean.length() == 8) {
            return (int) Long.parseLong(clean, 16);
        }
        return 0xFFFFFFFF;
    }

    public static final String DEFAULT_SCENE_ID = "hogwarts_lake";
    public static final String DEFAULT_TECHNIQUE_ID = "golden_snitch";
    public static final String DEFAULT_MUSIC_ID = "castle_twilight";
    public static final String DEFAULT_HIGHLIGHT_SOUND_ID = "lumos_chime";

    public static final List<Scene> SCENES = Arrays.asList(
        new Scene("hogwarts_lake", "Прибуття до Гоґвортсу", "Чорне озеро в сутінках", "Човни першокурсників і вежі замку", "#e6b84c",
            false, "Світло<br><em>у темряві.</em>", "Човни першокурсників пливуть до освітлених свічками веж замку.",
            "scenes/scene-hogwarts_lake.jpg", "scenes/thumb-hogwarts_lake.webp", "candle",
            new int[]{parseColor("#f3d895"), parseColor("#e6b84c")}),
        new Scene("great_hall", "Велика зала свічок", "Зоряна стеля Гоґвортсу", "Ширяючі свічки над столами", "#f0c869",
            false, "Дім<br><em>чарівників.</em>", "Сотні свічок пливуть під зачарованим нічним небом Великої зали.",
            "scenes/scene-great_hall.jpg", "scenes/thumb-great_hall.webp", "candle",
            new int[]{parseColor("#ffe59b"), parseColor("#e8a84a")}),
        new Scene("diagon_alley", "Алея Діаґон", "Крамниці за цегляною стіною", "Мітли, котли й старі вітрини", "#d98c4a",
            false, "Початок<br><em>пригоди.</em>", "Криві вітрини алеї мерехтять теплим світлом старовинних ліхтарів.",
            "scenes/scene-diagon_alley.jpg", "scenes/thumb-diagon_alley.webp", "pages",
            new int[]{parseColor("#f2c879"), parseColor("#d98c4a")}),
        new Scene("hogwarts_express", "Гоґвортський експрес", "Платформа 9¾ і шотландський віадук", "Червоний паровоз серед пагорбів", "#c85b4c",
            false, "Дорога<br><em>до замку.</em>", "Пара червоного експреса тане в ранковому тумані над долинами.",
            "scenes/scene-hogwarts_express.jpg", "scenes/thumb-hogwarts_express.webp", "mist",
            new int[]{parseColor("#e8dcc4"), parseColor("#c5c9d8")}),
        new Scene("library_candles", "Заборонена секція", "Тиша давніх фоліантів", "Високі полиці й світло ліхтаря", "#d7b46a",
            true, "Таємниці<br><em>сторінок.</em>", "Між пожовклими сторінками давніх книжок дрімають забуті закляття.",
            "scenes/scene-library_candles.jpg", "scenes/thumb-library_candles.webp", "pages",
            new int[]{parseColor("#f2dfb6"), parseColor("#c79d52")}),
        new Scene("burrow_garden", "Барліг у сутінках", "Затишний дім Візлів", "Туманні луки, теплі вікна й дим з комина", "#9ac47a",
            true, "Тепло<br><em>родини.</em>", "Кривобока вежа Барлогу світиться теплими вікнами серед вечірнього туману.",
            "scenes/scene-burrow_garden.jpg", "scenes/thumb-burrow_garden.webp", "owl_feather",
            new int[]{parseColor("#f6ecd4"), parseColor("#c5d99e")}),
        new Scene("quidditch_twilight", "Поле для квідичу", "Вежі трибун у сутінках", "Прапори факультетів і золотий снич", "#df7f54",
            true, "Сміливість<br><em>польоту.</em>", "Над вежами трибун вітер кружляє прапорами в очікуванні свистка.",
            "scenes/scene-quidditch_twilight.jpg", "scenes/thumb-quidditch_twilight.webp", "owl_feather",
            new int[]{parseColor("#f5d17a"), parseColor("#d67e55")}),
        new Scene("hogsmeade_winter", "Засніжений Гоґсмід", "Зимовий вечір біля «Трьох мітел»", "Сніг на дахах і теплі вікна", "#b9d4e8",
            true, "Зимове<br><em>диво.</em>", "М’який сніг огортає дахи Гоґсміда, а з вікон ллється тепло вершкового пива.",
            "scenes/scene-hogsmeade_winter.jpg", "scenes/thumb-hogsmeade_winter.webp", "snow",
            new int[]{parseColor("#eef6fc"), parseColor("#b9d4e8")})
    );

    public static final Map<String, Quote> QUOTES = new HashMap<>();
    static {
        QUOTES.put("hogwarts_lake", new Quote("dumbledore", "Албус Дамблдор", "Щастя можна знайти навіть у найтемніші часи, якщо не забувати звертатися до світла."));
        QUOTES.put("great_hall", new Quote("harry", "Гаррі Поттер", "Гоґвортс — це мій справжній дім."));
        QUOTES.put("diagon_alley", new Quote("hagrid", "Рубеус Геґрід", "Ти — чарівник, Гаррі. І попереду на тебе чекає цілий світ див."));
        QUOTES.put("hogwarts_express", new Quote("hermione", "Герміона Ґрейнджер", "Книжки й розум — це важливо, але є речі значно важливіші: дружба і відвага."));
        QUOTES.put("library_candles", new Quote("dumbledore", "Албус Дамблдор", "Слова — це наше найневичерпніше джерело магії."));
        QUOTES.put("burrow_garden", new Quote("molly", "Молі Візлі", "Дім — там, де тебе завжди чекає тепла вечеря і рідні серця."));
        QUOTES.put("quidditch_twilight", new Quote("sirius", "Сіріус Блек", "Ті, хто любить нас, ніколи нас не покидають — їх завжди можна знайти у власному серці."));
        QUOTES.put("hogsmeade_winter", new Quote("luna", "Луна Лавґуд", "Речі, які ми втрачаємо, завжди знаходять спосіб повернутися до нас."));
    }

    public static final List<Technique> TECHNIQUES = Arrays.asList(
        new Technique(DEFAULT_TECHNIQUE_ID, "Золотий снич", "Квідич · крилатий супутник", parseColor("#f2c85b"), "golden_snitch", "Крилата золота кулька перелітає між іконками, залишаючи легкий зоряний слід."),
        new Technique("patronus", "Експекто Патронум", "Сріблястий щит світла", parseColor("#9cd8ff"), "patronus", "Сріблясто-блакитне сяйво й захисні хвилі Патронуса навколо картки."),
        new Technique("lumos", "Люмос Максима", "Кіноспалах чарівної палички", parseColor("#6bc5ff"), "lumos", "Крижано-блакитне анаморфотне сяйво чарівної палички та яскраві промені."),
        new Technique("phoenix_flame", "Полум’я Фенікса", "Фоукс · пісня відродження", parseColor("#f07855"), "phoenix_flame", "Рубіново-золотий вінок полум’я та жаркі іскри фенікса."),
        new Technique("time_turner", "Часоворот", "Золоті кільця часу", parseColor("#e6bc66"), "time_turner", "Обертові гравіровані кільця астролябії та піщинки часу."),
        new Technique("owl_post", "Совина пошта", "Гедвіґа · вісниця Гоґвортсу", parseColor("#ede6d6"), "owl_post", "Біле совине пір’я й золоті відблиски поштових печаток.")
    );

    public static final List<MusicTrack> MUSIC_TRACKS = Arrays.asList(
        new MusicTrack("castle_twilight", "Сутінки над Чорним озером", "audio/music-castle_twilight.ogg"),
        new MusicTrack("great_hall_candles", "Свічки Великої зали", "audio/music-great_hall_candles.ogg"),
        new MusicTrack("hogsmeade_snow", "Зимовий вечір у Гоґсміді", "audio/music-hogsmeade_snow.ogg")
    );

    public static final List<HighlightSound> HIGHLIGHT_SOUNDS = Arrays.asList(
        new HighlightSound("lumos_chime", "Дзвін Люмоса", "audio/hp-lumos-focus.wav"),
        new HighlightSound("snitch_flutter", "Помах снича", "audio/hp-golden_snitch-focus.wav"),
        new HighlightSound("patronus_shimmer", "Подих Патронуса", "audio/hp-patronus-focus.wav"),
        new HighlightSound("page_turn", "Шелест пергаменту", "audio/hp-owl_post-focus.wav"),
        new HighlightSound("time_tick", "Цокіт Часовороту", "audio/hp-time_turner-focus.wav"),
        new HighlightSound("phoenix_ember", "Іскра Фенікса", "audio/hp-phoenix_flame-focus.wav")
    );

    public static class AppDefinition {
        public final String pkg;
        public final String name;
        public final String kind;
        public final String description;
        public final List<String> aliases;

        public AppDefinition(String pkg, String name, String kind, String description, String... aliases) {
            this.pkg = pkg;
            this.name = name;
            this.kind = kind;
            this.description = description;
            this.aliases = Arrays.asList(aliases);
        }
    }

    public static final List<AppDefinition> KNOWN_APPS = Arrays.asList(
        new AppDefinition("preview.uakino", "UAKino", "uakino", "Кіно українською"),
        new AppDefinition("preview.lampa", "Lampa", "lampa", "Кіно на цей вечір"),
        new AppDefinition("preview.kodi", "Kodi", "kodi", "Медіатека"),
        new AppDefinition("preview.smarttube", "SmartTube", "smarttube", "Відео без поспіху"),
        new AppDefinition("preview.netflix", "Netflix", "netflix", "Ще одна серія"),
        new AppDefinition("preview.spotify", "Spotify", "spotify", "Музика та подкасти"),
        new AppDefinition("preview.crunchyroll", "Crunchyroll", "crunchyroll", "Світ аніме"),
        new AppDefinition("preview.vlc", "VLC", "vlc", "Відеоплеєр"),
        new AppDefinition("preview.plex", "Plex", "plex", "Домашнє кіно"),
        new AppDefinition("preview.youtube", "YouTube", "youtube", "Відео та трансляції", "com.google.android.youtube.tv"),
        new AppDefinition("preview.tvbro", "TV Bro", "tvbro", "Браузер для телевізора", "com.phlox.tvwebbrowser", "browser"),
        new AppDefinition("preview.kyivstar", "Київстар ТБ", "kyivstar", "Телебачення та кіно", "kyivstar", "київстар", "ua.kyivstar.tv"),
        new AppDefinition("preview.megogo", "MEGOGO", "megogo", "Кіно, канали та спорт"),
        new AppDefinition("preview.sweettv", "SWEET.TV", "sweettv", "Канали та кіно українською", "sweet.tv", "sweet tv", "tv.sweet"),
        new AppDefinition("preview.primevideo", "Prime Video", "primevideo", "Фільми та серіали", "prime video", "com.amazon.amazonvideo.livingroom"),
        new AppDefinition("preview.disneyplus", "Disney+", "disneyplus", "Історії та анімація", "disney", "com.disney.disneyplus"),
        new AppDefinition("preview.jellyfin", "Jellyfin", "jellyfin", "Особиста медіатека"),
        new AppDefinition("preview.sendfiles", "Send Files to TV", "sendfiles", "Передавання файлів", "send files", "com.yablio.sendfilestotv"),
        new AppDefinition("preview.xplore", "X-plore", "xplore", "Файловий менеджер", "x-plore", "com.lonelycatgames.xplore", "com.android.documentsui", "файли", "files", "documents", "document")
    );

    public static String matchKind(String pkg, String label) {
        String query = (label + " " + pkg).toLowerCase(Locale.ROOT);
        for (int i = KNOWN_APPS.size() - 1; i >= 0; i--) {
            AppDefinition def = KNOWN_APPS.get(i);
            if (query.contains(def.kind.toLowerCase(Locale.ROOT))) return def.kind;
            for (String alias : def.aliases) {
                if (query.contains(alias.toLowerCase(Locale.ROOT))) return def.kind;
            }
        }
        return "";
    }

    public static String matchDescription(String pkg, String label) {
        String query = (label + " " + pkg).toLowerCase(Locale.ROOT);
        for (int i = KNOWN_APPS.size() - 1; i >= 0; i--) {
            AppDefinition def = KNOWN_APPS.get(i);
            if (query.contains(def.kind.toLowerCase(Locale.ROOT))) return def.description;
            for (String alias : def.aliases) {
                if (query.contains(alias.toLowerCase(Locale.ROOT))) return def.description;
            }
        }
        return "Встановлений застосунок";
    }
}
