import java.nio.file.*;
import java.util.*;
import org.bukkit.Bukkit;
import org.mockbukkit.mockbukkit.MockBukkit;

/** BlockDataTest FILE: every "block[property=value]" of the file must be understood and written back. */
public class BlockDataTest {
    public static void main(String[] a) throws Exception {
        MockBukkit.mock();
        int bad = 0;
        Map<String, Set<String>> seen = new TreeMap<>();
        for (String s : Files.readAllLines(Path.of(a[0]))) {
            try {
                String back = Bukkit.createBlockData(s).getAsString();
                String want = s.substring(s.indexOf('[') + 1, s.length() - 1);
                if (s.contains("[") && !back.contains(want)) throw new IllegalStateException("written as " + back);
            } catch (Throwable t) {
                bad++;
                seen.computeIfAbsent(s.replaceAll(".*\\[|=.*", "") + ": " + t.toString().replaceAll("'.*?'|written as .*", "").replaceAll(" to .*", ""), k -> new TreeSet<>()).add(s.replaceAll("minecraft:|\\[.*", ""));
            }
        }
        seen.forEach((k, v) -> System.out.println(k + " " + v.size() + " " + v.stream().limit(8).toList()));
        System.out.println(bad + " wrong");
        System.exit(0);
    }
}
