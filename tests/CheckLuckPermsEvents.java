import java.util.*;
import net.luckperms.api.event.util.Param;
import java.util.concurrent.atomic.AtomicBoolean;
import me.lucko.luckperms.common.event.EventDispatcher;
import me.lucko.luckperms.common.event.gen.GeneratedEventClass;
import net.luckperms.api.event.player.lookup.UsernameValidityCheckEvent;
import net.luckperms.api.event.sync.PreSyncEvent;

class CheckLuckPermsEvents {
    static Object sample(Class<?> type) {
        if (type == boolean.class) return true;
        if (type == int.class) return 7;
        if (type == long.class) return 7L;
        if (type == String.class) return "sample";
        if (type == AtomicBoolean.class) return new AtomicBoolean();
        return null;
    }

    public static void main(String[] args) throws Throwable {
        GeneratedEventClass.preGenerate();
        var types = EventDispatcher.getKnownEventTypes();
        if (types.length != 42) throw new AssertionError();
        for (var type : types) {
            var getters = Arrays.stream(type.getMethods()).filter(m -> m.isAnnotationPresent(Param.class))
                .sorted(Comparator.comparingInt(m -> m.getAnnotation(Param.class).value())).toList();
            Object[] values = getters.stream().map(m -> sample(m.getReturnType())).toArray();
            var event = GeneratedEventClass.generate(type).newInstance(null, values);
            if (event.getEventType() != type || !type.isInstance(event)) throw new AssertionError(type);
            for (int i = 0; i < values.length; i++)
                if (!Objects.equals(getters.get(i).invoke(event), values[i])) throw new AssertionError(getters.get(i));
        }
        var state = new AtomicBoolean();
        var check = (UsernameValidityCheckEvent) GeneratedEventClass.generate(UsernameValidityCheckEvent.class)
            .newInstance(null, "Player", state);
        check.setValid(true);
        if (!state.get() || !check.getUsername().equals("Player") ||
            check.getEventType() != UsernameValidityCheckEvent.class) throw new AssertionError();
        var sync = (PreSyncEvent) GeneratedEventClass.generate(PreSyncEvent.class).newInstance(null, state);
        if (!sync.isCancelled()) throw new AssertionError();
        System.out.println("LuckPerms events OK");
    }
}
