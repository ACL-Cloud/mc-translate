package org.bukkit.plugin.java;

import java.nio.file.Path;
import java.util.List;
import java.util.function.BiFunction;
import java.util.logging.Logger;
import org.bukkit.plugin.PluginDescriptionFile;

/** Downloads nothing: the libraries a plugin declares are translated with it. */
public class LibraryLoader {
    public static BiFunction<java.net.URL[], ClassLoader, java.net.URLClassLoader> LIBRARY_LOADER_FACTORY;

    public LibraryLoader(Logger logger) {}

    public ClassLoader createLoader(PluginDescriptionFile desc) { return null; }

    public ClassLoader createLoader(PluginDescriptionFile desc, List<Path> libraries) { return null; }
}
