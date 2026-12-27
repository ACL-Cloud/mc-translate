package com.comphenix.protocol.events;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.injector.packet.PacketRegistry;
import com.comphenix.protocol.reflect.StructureModifier;
import com.comphenix.protocol.wrappers.*;
import io.netty.buffer.*;
import com.mojang.brigadier.suggestion.*;
import com.mojang.brigadier.context.StringRange;
import java.io.*;
import java.util.*;
import net.minecraft.network.protocol.game.Frame;
import net.minecraft.network.protocol.game.SoundRef;

public class PacketContainer extends AbstractStructure implements Serializable {
    private static final long serialVersionUID=3L;
    private final PacketType type;
    public PacketContainer(PacketType type) { this(type,Frame.format(type).factory().get()); }
    public PacketContainer(PacketType type,Object handle) {
        this(type,handle,new StructureModifier<>(handle.getClass(),Object.class,false));
    }
    public PacketContainer(PacketType type,Object handle,StructureModifier<Object> structure) {
        super(handle,structure.withTarget(handle)); this.type=type;
    }
    public static PacketContainer fromPacket(Object packet) {
        return new PacketContainer(PacketRegistry.getPacketType(packet.getClass()),packet);
    }
    public Object getHandle() { return handle; }
    public StructureModifier<Object> getModifier() { return structureModifier; }
    public StructureModifier<InternalStructure> getStructures() {
        return structureModifier.withType(Object.class,InternalStructure.getConverter());
    }
    public StructureModifier<Optional<InternalStructure>> getOptionalStructures() {
        return structureModifier.withType(Optional.class,Converters.optional(InternalStructure.getConverter()));
    }
    @SuppressWarnings("unchecked")
    public <T> StructureModifier<T> getSpecificModifier(Class<T> type) {
        if (type!=Suggestions.class || this.type!=PacketType.Play.Server.TAB_COMPLETE) return super.getSpecificModifier(type);
        return (StructureModifier<T>)structureModifier.withType(List.class,Converters.handle(value->{
            getIntegers().write(1,value.getRange().getStart()).write(2,value.getRange().getLength());
            return value.getList();
        },entries->{
            int start=getIntegers().read(1);
            return new Suggestions(StringRange.between(start,start+getIntegers().read(2)),(List<Suggestion>)entries);
        },Suggestions.class));
    }
    public StructureModifier<WrappedChatComponent> getChatComponents() { return structureModifier.withType(net.minecraft.network.chat.Component.class,BukkitConverters.getWrappedChatComponentConverter()); }

    public StructureModifier<Set<EnumWrappers.PlayerInfoAction>> getPlayerInfoActions() { return structureModifier.withType(Set.class); }
    public StructureModifier<List<PlayerInfoData>> getPlayerInfoDataLists() {
        return structureModifier.withType(Collection.class,BukkitConverters.getListConverter(PlayerInfoData.getConverter()));
    }
    public StructureModifier<List<UUID>> getUUIDLists() { return structureModifier.withType(List.class); }
    public StructureModifier<List<Integer>> getIntLists() { return structureModifier.withType(List.class); }
    public StructureModifier<org.bukkit.util.Vector> getVectors() { return structureModifier.withType(org.bukkit.util.Vector.class); }
    public StructureModifier<org.bukkit.entity.EntityType> getEntityTypeModifier() { return structureModifier.withType(org.bukkit.entity.EntityType.class); }

    public StructureModifier<List<WrappedDataValue>> getDataValueCollectionModifier() { return structureModifier.withType(List.class); }
    public StructureModifier<List<Pair<EnumWrappers.ItemSlot,org.bukkit.inventory.ItemStack>>> getSlotStackPairLists() { return structureModifier.withType(List.class); }
    public StructureModifier<org.bukkit.inventory.ItemStack> getItemModifier() { return structureModifier.withType(org.bukkit.inventory.ItemStack.class); }
    public StructureModifier<List<org.bukkit.inventory.ItemStack>> getItemListModifier() { return structureModifier.withType(List.class); }
    public StructureModifier<BlockPosition> getBlockPositionModifier() { return structureModifier.withType(BlockPosition.class); }
    public StructureModifier<WrappedBlockData> getBlockData() { return structureModifier.withType(WrappedBlockData.class); }

    public StructureModifier<EnumWrappers.Hand> getHands() {
        return type==PacketType.Play.Client.USE_ENTITY ? handForInteraction() : structureModifier.withType(EnumWrappers.Hand.class);
    }
    public StructureModifier<EnumWrappers.Direction> getDirections() { return structureModifier.withType(EnumWrappers.Direction.class); }
    public StructureModifier<EnumWrappers.PlayerDigType> getPlayerDigTypes() { return structureModifier.withType(EnumWrappers.PlayerDigType.class); }
    public StructureModifier<EnumWrappers.PlayerAction> getPlayerActions() { return structureModifier.withType(EnumWrappers.PlayerAction.class); }
    public StructureModifier<EnumWrappers.ClientCommand> getClientCommands() { return structureModifier.withType(EnumWrappers.ClientCommand.class); }
    public StructureModifier<EnumWrappers.ChatVisibility> getChatVisibilities() { return structureModifier.withType(EnumWrappers.ChatVisibility.class); }
    public StructureModifier<MovingObjectPositionBlock> getMovingBlockPositions() { return structureModifier.withType(MovingObjectPositionBlock.class); }
    public StructureModifier<WrappedEnumEntityUseAction> getEnumEntityUseActions() { return structureModifier.withType(WrappedEnumEntityUseAction.class); }
    public StructureModifier<CustomPacketPayloadWrapper> getCustomPacketPayloads() { return structureModifier.withType(CustomPacketPayloadWrapper.class); }
    public StructureModifier<BlockPosition> getSectionPositions() { return structureModifier.withType(BlockPosition.class); }
    public StructureModifier<WrappedBlockData[]> getBlockDataArrays() { return structureModifier.withType(WrappedBlockData[].class); }

    public StructureModifier<EnumWrappers.DisplaySlot> getDisplaySlots() { return structureModifier.withType(EnumWrappers.DisplaySlot.class); }
    public StructureModifier<EnumWrappers.RenderType> getRenderTypes() { return structureModifier.withType(EnumWrappers.RenderType.class); }
    public StructureModifier<Optional<WrappedTeamParameters>> getOptionalTeamParameters() { return structureModifier.withType(Optional.class); }
    public StructureModifier<EnumWrappers.NativeGameMode> getGameModes() { return structureModifier.withType(EnumWrappers.NativeGameMode.class); }
    public StructureModifier<EnumWrappers.SoundCategory> getSoundCategories() { return structureModifier.withType(EnumWrappers.SoundCategory.class); }
    public StructureModifier<MinecraftKey> getMinecraftKeys() {
        if (type==PacketType.Play.Server.NAMED_SOUND_EFFECT)
            return structureModifier.withType(SoundRef.class,Converters.handle(SoundRef::direct,o->((SoundRef)o).name(),MinecraftKey.class));
        return structureModifier.withType(MinecraftKey.class);
    }
    public StructureModifier<org.bukkit.Sound> getSoundEffects() {
        return structureModifier.withType(SoundRef.class,Converters.handle(
            s->{
                var key=org.bukkit.Registry.SOUND_EVENT.getKeyOrThrow(s);
                return SoundRef.direct(new MinecraftKey(key.getNamespace(),key.getKey()));
            },o->((SoundRef)o).sound(),org.bukkit.Sound.class));
    }
    public StructureModifier<WrappedParticle> getNewParticles() { return structureModifier.withType(WrappedParticle.class); }
    public StructureModifier<WrappedServerPing> getServerPings() { return getSpecificModifier(WrappedServerPing.class); }
    public StructureModifier<Integer> getGameStateIDs() { return getIntegers(); }
    public StructureModifier<Integer> getDimensions() { return getIntegers(); }
    public StructureModifier<WrappedDataWatcher> getDataWatcherModifier() { return getSpecificModifier(WrappedDataWatcher.class); }
    public StructureModifier<WrappedGameProfile> getGameProfiles() { return getSpecificModifier(WrappedGameProfile.class); }
    public StructureModifier<com.comphenix.protocol.wrappers.nbt.NbtBase<?>> getNbtModifier() {
        return structureModifier.withType(com.comphenix.protocol.wrappers.nbt.NbtBase.class);
    }
    public StructureModifier<WrappedNumberFormat> getNumberFormats() { return getSpecificModifier(WrappedNumberFormat.class); }
    public StructureModifier<List<WrappedWatchableObject>> getWatchableCollectionModifier() {
        return structureModifier.withType(List.class,BukkitConverters.getListConverter(Converters.handle(
            o->new WrappedDataValue(o.getIndex(),o.getWatcherObject().getSerializer(),o.getValue()),
            v->{
                WrappedDataValue data=(WrappedDataValue)v;
                return new WrappedWatchableObject(new WrappedDataWatcher.WrappedDataWatcherObject(data.getIndex(),data.getSerializer()),data.getValue());
            },WrappedWatchableObject.class)));
    }
    public StructureModifier<EnumWrappers.EntityUseAction> getEntityUseActions() {
        return structureModifier.withType(WrappedEnumEntityUseAction.class,Converters.handle(a->switch(a) {
            case ATTACK -> WrappedEnumEntityUseAction.attack();
            case INTERACT -> WrappedEnumEntityUseAction.interact(EnumWrappers.Hand.MAIN_HAND);
            case INTERACT_AT -> WrappedEnumEntityUseAction.interactAt(EnumWrappers.Hand.MAIN_HAND,new org.bukkit.util.Vector());
        },o->((WrappedEnumEntityUseAction)o).getAction(),EnumWrappers.EntityUseAction.class));
    }
    public StructureModifier<WrappedMessageSignature> getMessageSignatures() { return getSpecificModifier(WrappedMessageSignature.class); }
    private StructureModifier<EnumWrappers.Hand> handForInteraction() {
        return structureModifier.withType(WrappedEnumEntityUseAction.class,Converters.handle(
            hand->{
                var current=getEnumEntityUseActions().read(0).deepClone();
                current.setHand(hand); return current;
            },o->((WrappedEnumEntityUseAction)o).getHand(),EnumWrappers.Hand.class));
    }
    public int getId() { return Frame.wireId(type,handle); }
    public PacketType getType() { return type; }
    public PacketContainer shallowClone() {
        PacketContainer copy=new PacketContainer(type);
        for (int i=0;i<structureModifier.size();i++) copy.getModifier().write(i,structureModifier.read(i));
        return copy;
    }
    public PacketContainer deepClone() {
        ByteBuf b=(ByteBuf)serializeToBuffer();
        try { return new PacketContainer(type,deserializeFromBuffer(type,b)); }
        finally { b.release(); }
    }
    public static ByteBuf createPacketBuffer() { return Unpooled.buffer(); }
    public static Object deserializeFromBuffer(PacketType type,Object buffer) { return Frame.decode(type,(ByteBuf)buffer); }
    public Object serializeToBuffer() {
        ByteBuf b=createPacketBuffer();
        try { Frame.encode(handle,b); return b; }
        catch (RuntimeException | Error e) { b.release(); throw e; }
    }
    public <T> Optional<T> getMeta(String key) { return PacketMetadata.get(handle,key); }
    public <T> void setMeta(String key,T value) { PacketMetadata.set(handle,key,value); }
    public void removeMeta(String key) { PacketMetadata.remove(handle,key); }
    public String toString() { return type.name()+" "+structureModifier.getValues(); }
}
