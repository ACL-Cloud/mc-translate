import java.io.File;
import java.util.LinkedHashMap;
import me.lucko.jarrelocator.JarRelocator;

class Relocate {
    public static void main(String[] args) throws Exception {
        var rules = new LinkedHashMap<String, String>();
        for (int i = 2; i < args.length; i += 2) rules.put(args[i], args[i + 1]);
        new JarRelocator(new File(args[0]), new File(args[1]), rules).run();
    }
}
