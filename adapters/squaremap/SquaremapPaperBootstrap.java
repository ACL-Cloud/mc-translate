package xyz.jpenilla.squaremap.paper;

import java.io.IOException;
import java.nio.file.*;
import org.bukkit.plugin.java.JavaPlugin;
import squaremap.libraries.com.google.inject.*;
import xyz.jpenilla.squaremap.common.inject.SquaremapModulesBuilder;
import xyz.jpenilla.squaremap.common.util.*;
import xyz.jpenilla.squaremap.paper.inject.module.PaperModule;
import xyz.jpenilla.squaremap.common.util.concurrent.EntityScheduler.ImmediateEntityScheduler;
import xyz.jpenilla.squaremap.paper.world.*;

public final class SquaremapPaperBootstrap extends JavaPlugin {
    private SquaremapPaper platform;

    public void onEnable() {
        // Squaremap reads climateSettings.downfall reflectively. Prep registers named platform types.
        try {
            Class.forName("net.minecraft.world.level.biome.Biome");
            Class.forName("net.minecraft.world.level.biome.Biome$Climate");
        } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
        var modules=SquaremapModulesBuilder.forPlatform(SquaremapPaper.class);
        modules.withModule(new PaperModule(this)).squaremapJarAccess(Resources.class);
        modules.worldManager(PaperWorldManager.class).mapWorld(PaperMapWorld.class).entityScheduler(ImmediateEntityScheduler.class);
        platform=Guice.createInjector(modules.build()).getInstance(SquaremapPaper.class);
        platform.init();
    }
    public void onDisable() { if (platform!=null) platform.onDisable(); }

    // Native classes have no jar code source. The original archive still holds web and locale files.
    public static final class Resources implements SquaremapJarAccess {
        private final Path jar;
        @Inject public Resources(JavaPlugin plugin) { jar=((SquaremapPaperBootstrap)plugin).getFile().toPath(); }
        public void usePath(String name,CheckedConsumer<Path,IOException> action) throws IOException {
            try (var fs=FileSystems.newFileSystem(jar)) { action.accept(fs.getPath("/",name)); }
        }
    }
}
