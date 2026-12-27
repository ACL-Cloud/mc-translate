"""Turns the in-memory test server into a base for a real one: no event history, no simulated world, errors logged like the reference server."""
import sys
root = sys.argv[1] + '/org/mockbukkit/mockbukkit/'

def edit(path, *pairs):
    s = open(root + path).read()
    for a, b in pairs:
        if s.count(a) != 1: sys.exit(f'{path}: expected once: {a[:60]!r}, found {s.count(a)}')
        s = s.replace(a, b)
    open(root + path, 'w').write(s)

edit('plugin/PluginManagerMock.java',
     ('\t\tevents.add(event);\n', ''),
     ('\t\t\tif (ex instanceof RuntimeException r)\n\t\t\t{\n\t\t\t\tthrow r; // Rethrow same exception if possible\n\t\t\t}\n\t\t\telse\n\t\t\t{\n\t\t\t\tthrow new EventHandlerException(ex);\n\t\t\t}',
      '\t\t\tserver.getLogger().log(Level.SEVERE, "Could not pass event " + event.getEventName() + " to " + registration.getPlugin().getDescription().getFullName(), ex);'),
     ('\t\tLevel prevLevel = plugin.getLogger().getLevel();\n\t\tplugin.getLogger().setLevel(Level.WARNING);\n', ''),
     ('\t\tplugin.getLogger().setLevel(prevLevel);\n', ''))
edit('scheduler/BukkitSchedulerMock.java',
     ('\t\tprocessWorlds();\n\t\tprocessEntities();\n', ''),
     ('\t\t\ttask.run();\n', '''\t\t\ttry
\t\t\t{
\t\t\t\ttask.run();
\t\t\t}
\t\t\tcatch (Throwable t)
\t\t\t{
\t\t\t\tjava.util.logging.Logger.getLogger("Minecraft").log(java.util.logging.Level.WARNING, "Task #" + task.getTaskId() + " for " + (task.getOwner() == null ? "server" : task.getOwner().getDescription().getFullName()) + " generated an exception", t);
\t\t\t}
'''))

# Every access through getItem and setItem: the player inventory lives in the server.
p = 'inventory/InventoryMock.java'
s = open(root + p).read()
i = s.index('		final int itemMaxStackSize = Math.min(item.getMaxStackSize(), this.maxStackSize);'); j = s.index('		return item;\n	}', i)
s = s[:i] + '''		int max = Math.min(item.getMaxStackSize(), this.maxStackSize);
		int slots = getStorageContents().length;
		item = item.clone();
		// Same order as the original server: started stacks first, then free slots.
		for (int i = 0; i < slots && item.getAmount() > 0; i++)
		{
			ItemStack have = getItem(i);
			if (have == null || !item.isSimilar(have) || have.getAmount() >= max)
			{
				continue;
			}
			int add = Math.min(item.getAmount(), max - have.getAmount());
			ItemStack now = have.clone();
			now.setAmount(have.getAmount() + add);
			setItem(i, now);
			item.setAmount(item.getAmount() - add);
		}
		for (int i = 0; i < slots && item.getAmount() > 0; i++)
		{
			if (getItem(i) != null && !getItem(i).isEmpty())
			{
				continue;
			}
			ItemStack now = item.clone();
			now.setAmount(Math.min(item.getAmount(), max));
			setItem(i, now);
			item.setAmount(item.getAmount() - now.getAmount());
		}
		if (item.getAmount() == 0)
		{
			return null;
		}
''' + s[j:]
for a, b in (('for (ItemStack itemstack : items)', 'for (ItemStack itemstack : getContents())'),):
    s = s.replace(a, b)
open(root + p, 'w').write(s)

# New abstract method of the current API.
p = '../../../io/papermc/paper/command/brigadier/argument/VanillaArgumentProviderMock.java'
s = open(root + p).read()
if 'ArgumentType<String> pattern' not in s:
    a = 'public class VanillaArgumentProviderMock implements VanillaArgumentProvider\n{\n'
    assert a in s
    s = s.replace(a, a + '\t@Override public ArgumentType<String> pattern(java.util.regex.Pattern p, @org.jspecify.annotations.Nullable Component c) { throw new UnimplementedOperationException(); }\n')
    open(root + p, 'w').write(s)

# Instrument only methods using persisted fields. The monitor covers the actual
# mutation as well as touch(), so an async setter cannot race a tick flush.
import re
from collections import defaultdict
state = defaultdict(set)
for cls, field in re.findall(r'bind\((\w+)\.class,"(\w+)"', open(sys.argv[1] + '/nativehost/EntityNbt.java').read()):
    state[cls].add(field)
state['DisplayMock'].add('transformationMatrix')
state['ArmorStandMock'].update(('locks','disabledSlots'))
state['HorseMock'].update(('color','style'))
state['VexMock'].add('hasLimitedLife')
state['ArrowMock'].update(('potionType','effects','color'))
state['FoxMock'].update(('firstTrustedPlayer','secondTrustedPlayer'))
state['ZombieMock'].add('converting')
state['SkeletonMock'].add('isConverting')
for cls in ('StorageMinecartMock','HopperMinecartMock','ChestBoatMock','LootableMinecart'):
    state[cls].update(('inventory','loot'))
method = re.compile(r'^(\t(?:@Override )?public (?!static )[^\n{;]+? (\w+)\([^\n{]*\)[^\n{]*(?:\n\t)?\{)([^\n}]*\}|.*?^\t\})',re.M|re.S)
for cls, names in state.items():
    p = root+'entity/'+cls+'.java'
    s = open(p).read()
    field = re.compile(r'\b(?:'+'|'.join(names)+r')\b')
    def instrument(m):
        signature, name, body = m.groups()
        if not field.search(body) or name in ('getType','toString'): return m[0]
        write = not name.startswith(('get','is','has','can')) or name in ('getInventory','getRecipes')
        if name in ('text','description') and '()' in signature: write = False
        hook = ' if (entityLink != null && stateDepth == 0) entityLink.touch('+str(write).lower()+');'
        return signature.replace('public ', 'public synchronized ',1)+hook+body
    s = method.sub(instrument,s)
    open(p,'w').write(s)

edit('util/EntitySnapshotMock.java', ('STATE = new State() {};','STATE = new nativehost.EntityNbt();'))
