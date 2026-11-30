package ua.hogwarts.tv.launcher.game;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Physics & 4-phase animation state machine for "Політ над замком" (Hogwarts Runner).
 * Supports 3 wizarding heroes: Harry on broomstick ("harry"), Hedwig ("hedwig"), Golden Snitch ("snitch").
 */
public class RunnerPhysics {
    public static final double W = 1280.0;
    public static final double H = 540.0;
    public static final double GROUND = 440.0;

    public static class HeroDef {
        public final String id;
        public final String name;
        public final String title;
        public final double width;
        public final double height;

        public HeroDef(String id, String name, String title, double width, double height) {
            this.id = id;
            this.name = name;
            this.title = title;
            this.width = width;
            this.height = height;
        }
    }

    public static final HeroDef HERO_HARRY = new HeroDef("harry", "Гаррі на мітлі", "Ловець Гріфіндору летить крізь ніч.", 62.0, 74.0);
    public static final HeroDef HERO_HEDWIG = new HeroDef("hedwig", "Гедвіґа", "Біла сова несе лист із Гоґвортсу.", 60.0, 68.0);
    public static final HeroDef HERO_SNITCH = new HeroDef("snitch", "Золотий снич", "Невловимий помах золотих крил.", 54.0, 68.0);

    public static final String[] HERO_IDS = {"harry", "hedwig", "snitch"};

    public static class Rect {
        public double x, y, w, h;
        public Rect(double x, double y, double w, double h) {
            this.x = x; this.y = y; this.w = w; this.h = h;
        }
    }

    public static boolean overlap(Rect a, Rect b) {
        return a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y;
    }

    public static class Obstacle {
        public int id;
        public String kind; // "cauldron", "tower", "bludger"
        public double x, y, w, h;
        public boolean passed;

        public Obstacle(int id, String kind, double x, double y, double w, double h) {
            this.id = id;
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.passed = false;
        }
    }

    public static class Pose {
        public int frame;
        public String mode; // "jump", "slide", "run", "idle"
        public double hop;

        public Pose(int frame, String mode, double hop) {
            this.frame = frame;
            this.mode = mode;
            this.hop = hop;
        }
    }

    public static Pose poseFor(RunnerPhysics run) {
        double baseCadence = "snitch".equals(run.hero) ? 10.5 : "hedwig".equals(run.hero) ? 8.8 : 9.2;
        double rate = baseCadence * Math.sqrt(run.speed / 360.0);
        if (run.y > 1.0) {
            return new Pose(4, "jump", 0.0);
        }
        if (run.duck > 0.0) {
            double progress = Math.max(0.0, Math.min(0.999, 1.0 - run.duck / 0.72));
            int frame = Math.min(3, (int) Math.floor(progress * 4.0));
            return new Pose(frame, "slide", 0.0);
        }
        if ("running".equals(run.status) || "paused".equals(run.status)) {
            double phase = (run.elapsed * rate) % 4.0;
            if (phase < 0) phase += 4.0;
            int frame = (int) Math.floor(phase) % 4;
            double bounce = "snitch".equals(run.hero) ? 7.5 : "hedwig".equals(run.hero) ? 6.5 : 5.0;
            double hop = -Math.abs(Math.sin(phase * Math.PI * 0.5)) * bounce;
            return new Pose(frame, "run", hop);
        }
        return new Pose(5, "idle", 0.0);
    }

    public interface RandomSource {
        double nextDouble();
    }

    private final RandomSource randomSource;
    public String hero = "harry";
    public String status = "ready";
    public double distance = 0.0;
    public double elapsed = 0.0;
    public double y = 0.0;
    public double vy = 0.0;
    public double duck = 0.0;
    public double speed = 360.0;
    public List<Obstacle> obstacles = new ArrayList<>();
    public double next = 1.8;
    public int sequence = 0;
    public int cleared = 0;

    public RunnerPhysics() {
        this("harry", new Random()::nextDouble);
    }

    public RunnerPhysics(String hero) {
        this(hero, new Random()::nextDouble);
    }

    public RunnerPhysics(String hero, RandomSource randomSource) {
        this.randomSource = randomSource;
        setHero(hero);
        reset();
    }

    public void setHero(String hero) {
        if ("hedwig".equals(hero)) {
            this.hero = "hedwig";
        } else if ("snitch".equals(hero)) {
            this.hero = "snitch";
        } else {
            this.hero = "harry";
        }
    }

    public HeroDef getHeroDef() {
        if ("hedwig".equals(hero)) return HERO_HEDWIG;
        if ("snitch".equals(hero)) return HERO_SNITCH;
        return HERO_HARRY;
    }

    public void reset() {
        status = "ready";
        distance = 0.0;
        elapsed = 0.0;
        y = 0.0;
        vy = 0.0;
        duck = 0.0;
        speed = 360.0;
        obstacles.clear();
        next = 1.8;
        sequence = 0;
        cleared = 0;
    }

    public void start() {
        reset();
        status = "running";
    }

    public boolean jump() {
        if (!"running".equals(status) || y > 0.5) return false;
        duck = 0.0;
        vy = -810.0;
        y = 0.01;
        return true;
    }

    public void crouch() {
        if (!"running".equals(status)) return;
        if (y > 0.0) {
            vy = Math.max(400.0, vy);
        } else {
            duck = 0.72;
        }
    }

    public Rect box() {
        HeroDef h = getHeroDef();
        double height = duck > 0.0 ? 28.0 : h.height;
        return new Rect(185.0, GROUND - y - height, h.width, height);
    }

    public void spawn() {
        double pick = randomSource.nextDouble();
        String kind;
        if (distance > 900.0 && pick > 0.67) {
            kind = "bludger";
        } else if (pick < 0.5) {
            kind = "cauldron";
        } else {
            kind = "tower";
        }

        double w = "bludger".equals(kind) ? 42.0 : "cauldron".equals(kind) ? 62.0 : 44.0;
        double h = "bludger".equals(kind) ? 36.0 : "cauldron".equals(kind) ? 50.0 : 74.0;
        double yPos = "bludger".equals(kind) ? GROUND - 96.0 : GROUND - h;

        obstacles.add(new Obstacle(++sequence, kind, W + 70.0, yPos, w, h));
    }

    public void step(double dt) {
        if (!"running".equals(status)) return;
        double remaining = Math.min(Math.max(dt, 0.0), 0.25);
        while (remaining > 0.0 && "running".equals(status)) {
            double s = Math.min(remaining, 1.0 / 120.0);
            remaining -= s;
            elapsed += s;
            speed = Math.min(760.0, 360.0 + distance * 0.012);
            distance += speed * s;
            duck = Math.max(0.0, duck - s);

            if (y > 0.0 || vy < 0.0) {
                vy += 2100.0 * s;
                y -= vy * s;
                if (y < 0.0) {
                    y = 0.0;
                    vy = 0.0;
                }
            }

            next -= s;
            if (next <= 0.0) {
                spawn();
                next = 1.28 + randomSource.nextDouble() * 0.72;
            }

            Rect player = box();
            for (Obstacle o : obstacles) {
                o.x -= speed * s;
                if (!o.passed && o.x + o.w < player.x) {
                    o.passed = true;
                    cleared++;
                }
                Rect oBox = new Rect(o.x + 5.0, o.y + 5.0, o.w - 10.0, o.h - 7.0);
                if (overlap(player, oBox)) {
                    status = "over";
                    break;
                }
            }

            Iterator<Obstacle> it = obstacles.iterator();
            while (it.hasNext()) {
                Obstacle o = it.next();
                if (o.x + o.w <= -60.0) {
                    it.remove();
                }
            }
        }
    }

    public int getScore() {
        return (int) Math.floor(distance / 10.0);
    }
}
