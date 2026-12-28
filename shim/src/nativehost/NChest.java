package nativehost;

import static nativehost.Convert.*;
import java.util.*;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.data.type.Chest;
import org.bukkit.inventory.*;
import org.mockbukkit.mockbukkit.block.state.ChestStateMock;
import org.mockbukkit.mockbukkit.inventory.ChestInventoryMock;

final class NChest extends ChestStateMock {
    private final NBlock at;
    private final Live single;
    NChest(NBlock block) {
        super(block);
        at=block;
        single=new Live(this,block);
        getSnapshotInventory().setContents(single.getContents());
    }
    @Override public Inventory getBlockInventory() { return single; }
    @Override public Inventory getInventory() {
        if(!(at.getBlockData() instanceof Chest chest) || chest.getType()==Chest.Type.SINGLE) return single;
        var face=chest.getFacing();
        boolean left=chest.getType()==Chest.Type.LEFT;
        int direction=left?1:-1;
        var other=(NBlock)at.getRelative(-direction*face.getModZ(),0,direction*face.getModX());
        if(other.getType()!=at.getType() || !(other.getBlockData() instanceof Chest side) || side.getFacing()!=face ||
                side.getType()!=(left?Chest.Type.RIGHT:Chest.Type.LEFT)) return single;
        Live second=new NChest(other).single;
        return left?new Pair(single,second):new Pair(second,single);
    }
    @Override public boolean update(boolean force,boolean physics) {
        if(!NStates.apply(at,this,force,physics)) return false;
        single.setContents(getSnapshotInventory().getContents());
        NStates.keep(at,this);
        return true;
    }

    private static class Live extends ChestInventoryMock {
        final NBlock[] blocks;
        Live(InventoryHolder holder,NBlock... blocks) {
            super(holder,blocks.length*27);
            this.blocks=blocks;
        }
        @Override public ItemStack getItem(int slot) { return item(blocks[slot/27].request("slot",slot%27)); }
        @Override public void setItem(int slot,ItemStack s) { blocks[slot/27].request("setslot",slot%27,item(s)); }
        @Override public ItemStack[] getContents() {
            ItemStack[] out=new ItemStack[getSize()];
            for(int j=0;j<blocks.length;j++) {
                var values=list(blocks[j].request("contents"));
                if(values!=null) for(int k=0;k<Math.min(27,values.size());k++) out[27*j+k]=item(values.get(k));
            }
            return out;
        }
        @Override public void setContents(ItemStack[] contents) {
            for(int j=0;j<blocks.length;j++) {
                List<Object> values=new ArrayList<>(27);
                for(int k=27*j;k<27*(j+1);k++) values.add(k<contents.length?item(contents[k]):null);
                blocks[j].request("setcontents",values);
            }
        }
        @Override public ItemStack addItem(ItemStack s) {
            super.setContents(getContents());
            var left=super.addItem(s);
            setContents(super.getContents());
            return left;
        }
        @Override public int firstEmpty() { super.setContents(getContents()); return super.firstEmpty(); }
        @Override public boolean isEmpty() { return Arrays.stream(getContents()).allMatch(Objects::isNull); }
        @Override public void clear(int slot) { setItem(slot,null); }
        @Override public void clear() { setContents(new ItemStack[0]); }
    }
    private static final class Pair extends Live implements DoubleChestInventory {
        private final Live left,right;
        Pair(Live left,Live right) {
            super(null,left.blocks[0],right.blocks[0]);
            this.left=left; this.right=right;
        }
        @Override public Inventory getLeftSide() { return left; }
        @Override public Inventory getRightSide() { return right; }
        @Override public DoubleChest getHolder() { return new DoubleChest(this); }
    }
}
