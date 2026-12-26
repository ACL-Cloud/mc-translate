package io.papermc.paper.configuration;

/** Settings plugins read by name. The host talks to proxies itself: both stay off here. */
public final class GlobalConfiguration {
    private static final GlobalConfiguration INSTANCE = new GlobalConfiguration();
    public Proxies proxies = new Proxies();
    public static GlobalConfiguration get() { return INSTANCE; }

    public static final class Proxies {
        public BungeeCord bungeeCord = new BungeeCord();
        public Velocity velocity = new Velocity();
        public boolean proxyProtocol;
        public static final class BungeeCord { public boolean enabled; public boolean onlineMode = true; }
        public static final class Velocity { public boolean enabled; public boolean onlineMode = true; public String secret = ""; }
    }
}
