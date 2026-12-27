package oshi.hardware;

import java.io.IOException;
import java.nio.file.*;
import java.util.regex.*;

/** The processor as Linux describes it, for the line about the machine in /co status. */
public class CentralProcessor {
    private static final String TEXT = read();

    private static String read() {
        try { return Files.readString(Path.of("/proc/cpuinfo")); } catch (IOException e) { return ""; }
    }
    private static String find(String pattern, String otherwise) {
        Matcher m = Pattern.compile(pattern).matcher(TEXT);
        return m.find() ? m.group(1).trim() : otherwise;
    }

    public ProcessorIdentifier getProcessorIdentifier() { return new ProcessorIdentifier(find("model name\\s*: (.*)", "Unknown Processor")); }
    public long getMaxFreq() {
        String told = find("model name\\s*:.*@ ([\\d.]+)GHz", "");
        return (long) (told.isEmpty() ? Double.parseDouble(find("cpu MHz\\s*: ([\\d.]+)", "0")) * 1e6 : Double.parseDouble(told) * 1e9);
    }

    public record ProcessorIdentifier(String getName) {}
}
