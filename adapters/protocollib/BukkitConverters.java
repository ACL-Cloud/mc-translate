package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.injector.PacketConstructor.Unwrapper;
import com.comphenix.protocol.reflect.EquivalentConverter;
import com.comphenix.protocol.wrappers.nbt.NbtBase;
import java.lang.reflect.Array;
import java.util.*;
import java.util.function.Function;
import org.bukkit.*;
import org.bukkit.advancement.Advancement;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.potion.*;
import org.bukkit.util.Vector;

@SuppressWarnings({"unchecked","rawtypes"})
public class BukkitConverters {
    private static <T> EquivalentConverter<T> convert(Class<?> type,Function<T,Object> write,Function<Object,T> read) {
        return Converters.ignoreNull(Converters.handle(write,o->type.isInstance(o) ? (T)o : read.apply(o),(Class<T>)type));
    }
    private static <T> EquivalentConverter<T> collection(Class<?> type,Function<T,Object> write,Function<Object,T> read) {
        return Converters.ignoreNull(Converters.handle(write,read,(Class<T>)type));
    }
    private static <K,V> Map<K,V> map(Map<?,?> input,Function<Object,K> key,Function<Object,V> value) {
        Map<K,V> out=new LinkedHashMap<>();
        input.forEach((k,v)->out.put(key.apply(k),value.apply(v))); return out;
    }
    public static <K,V> EquivalentConverter<Map<K,V>> getMapConverter(EquivalentConverter<K> k,EquivalentConverter<V> v) {
        return collection(Map.class,m->map(m,key->k.getGeneric((K)key),value->v.getGeneric((V)value)),
            m->map((Map)m,k::getSpecific,v::getSpecific));
    }
    private static <T> List<T> list(Iterable<?> items,Function<Object,T> convert) {
        List<T> result=new ArrayList<>();
        for (Object x:items) result.add(x==null ? null : convert.apply(x));
        return result;
    }
    public static <T> EquivalentConverter<List<T>> getListConverter(Class<?> type,EquivalentConverter<T> c) {
        return collection(List.class,l->list(l,x->c.getGeneric((T)x)),o->list((Iterable)o,c::getSpecific));
    }
    public static <T> EquivalentConverter<List<T>> getListConverter(EquivalentConverter<T> c) { return getListConverter(List.class,c); }
    public static <T> EquivalentConverter<Set<T>> getSetConverter(EquivalentConverter<T> c) {
        return collection(Set.class,s->new LinkedHashSet<>(list(s,x->c.getGeneric((T)x))),
            o->new LinkedHashSet<>(list((Iterable)o,c::getSpecific)));
    }
    public static <A,B> EquivalentConverter<Pair<A,B>> getPairConverter(EquivalentConverter<A> a,EquivalentConverter<B> b) {
        return collection(Pair.class,p->new Pair<>(a.getGeneric(p.getFirst()),b.getGeneric(p.getSecond())),
            o->new Pair<>(a.getSpecific(((Pair)o).getFirst()),b.getSpecific(((Pair)o).getSecond())));
    }
    public static <A,B> EquivalentConverter<Either<A,B>> getEitherConverter(EquivalentConverter<A> a,EquivalentConverter<B> b) {
        return collection(Either.class,e->e.map(x->Either.left(a.getGeneric(x)),x->Either.right(b.getGeneric(x))),
            o->((Either<?,?>)o).map(x->Either.left(a.getSpecific(x)),x->Either.right(b.getSpecific(x))));
    }
    public static <T> EquivalentConverter<Iterable<? extends T>> getArrayConverter(Class<?> type,EquivalentConverter<T> c) {
        return collection(Iterable.class,items->{
            List<Object> values=list(items,x->c.getGeneric((T)x));
            Object array=Array.newInstance(type,values.size());
            for (int i=0;i<values.size();i++) Array.set(array,i,values.get(i));
            return array;
        },o->{
            List<T> values=new ArrayList<>();
            for (int i=0;i<Array.getLength(o);i++) values.add(c.getSpecific(Array.get(o,i)));
            return values;
        });
    }
    public static EquivalentConverter<WrappedRegistrable> getWrappedRegistrable(Class<?> type) {
        return convert(WrappedRegistrable.class,WrappedRegistrable::getHandle,x->WrappedRegistrable.fromHandle(type,x));
    }
    public static EquivalentConverter<PacketContainer> getPacketContainerConverter() {
        return convert(PacketContainer.class,PacketContainer::getHandle,PacketContainer::fromPacket);
    }
    public static EquivalentConverter<Entity> getEntityConverter(World world) {
        return convert(Entity.class,Entity::getEntityId,id->{
            for (Entity e:world.getEntities()) if (e.getEntityId()==(Integer)id) return e;
            return null;
        });
    }
    public static EquivalentConverter<ItemStack> getItemStackConverter() {
        return convert(ItemStack.class,net.minecraft.world.item.ItemStack::new,o->((net.minecraft.world.item.ItemStack)o).bukkit());
    }
    public static EquivalentConverter<NbtBase<?>> getNbtConverter() { return (EquivalentConverter)Converters.passthrough(NbtBase.class); }
    public static EquivalentConverter<List<MerchantRecipe>> getMerchantRecipeListConverter() {
        return getListConverter(Converters.passthrough(MerchantRecipe.class));
    }
    public static Unwrapper asUnwrapper(Class<?> type,EquivalentConverter<Object> converter) {
        return o->o==converter.getSpecificType() ? type : converter.getSpecificType().isInstance(o) ? converter.getGeneric(o) : null;
    }
    public static Map<Class<?>,EquivalentConverter<Object>> getConvertersForGeneric() {
        Map<Class<?>,EquivalentConverter<Object>> map=new LinkedHashMap<>();
        map.put(net.minecraft.world.item.ItemStack.class,(EquivalentConverter)getItemStackConverter());
        map.put(net.minecraft.network.chat.Component.class,(EquivalentConverter)getWrappedChatComponentConverter());
        map.put(com.mojang.authlib.GameProfile.class,(EquivalentConverter)getWrappedGameProfileConverter());
        map.put(net.minecraft.world.level.block.state.BlockState.class,(EquivalentConverter)getWrappedBlockDataConverter());
        return map;
    }
    public static List<Unwrapper> getUnwrappers() {
        List<Unwrapper> out=new ArrayList<>(); getConvertersForGeneric().forEach((t,c)->out.add(asUnwrapper(t,c))); return out;
    }
    public abstract static class IgnoreNullConverter<T> implements EquivalentConverter<T> {
        public final Object getGeneric(T value) { return value==null ? null : getGenericValue(value); }
        public final T getSpecific(Object value) { return value==null ? null : getSpecificValue(value); }
        public abstract Object getGenericValue(T value);
        public abstract T getSpecificValue(Object value);
        public int hashCode() { return getSpecificType().hashCode(); }
        public boolean equals(Object o) { return o instanceof EquivalentConverter<?> c && c.getSpecificType()==getSpecificType(); }
    }
    public static EquivalentConverter<WrappedGameProfile> getWrappedGameProfileConverter() {
        return convert(WrappedGameProfile.class,WrappedGameProfile::getHandle,WrappedGameProfile::fromHandle);
    }
    public static EquivalentConverter<WrappedChatComponent> getWrappedChatComponentConverter() {
        return convert(WrappedChatComponent.class,WrappedChatComponent::getHandle,WrappedChatComponent::fromHandle);
    }
    public static EquivalentConverter<WrappedBlockData> getWrappedBlockDataConverter() {
        return convert(WrappedBlockData.class,WrappedBlockData::getHandle,WrappedBlockData::fromHandle);
    }
    public static EquivalentConverter<WrappedAttribute> getWrappedAttributeConverter() {
        return Converters.passthrough(WrappedAttribute.class);
    }
    public static EquivalentConverter<WrappedProfilePublicKey> getWrappedProfilePublicKeyConverter() {
        return convert(WrappedProfilePublicKey.class,WrappedProfilePublicKey::getHandle,WrappedProfilePublicKey::new);
    }
    public static EquivalentConverter<WrappedProfilePublicKey.WrappedProfileKeyData> getWrappedPublicKeyDataConverter() {
        return convert(WrappedProfilePublicKey.WrappedProfileKeyData.class,WrappedProfilePublicKey.WrappedProfileKeyData::getHandle,WrappedProfilePublicKey.WrappedProfileKeyData::new);
    }
    public static EquivalentConverter<WrappedRemoteChatSessionData> getWrappedRemoteChatSessionDataConverter() {
        return convert(WrappedRemoteChatSessionData.class,WrappedRemoteChatSessionData::getHandle,WrappedRemoteChatSessionData::new);
    }
    public static EquivalentConverter<WrappedSaltedSignature> getWrappedSignatureConverter() {
        return Converters.passthrough(WrappedSaltedSignature.class);
    }
    public static EquivalentConverter<WrappedMessageSignature> getWrappedMessageSignatureConverter() {
        return Converters.passthrough(WrappedMessageSignature.class);
    }
    public static EquivalentConverter<WrappedLevelChunkData.ChunkData> getWrappedChunkDataConverter() {
        return Converters.passthrough(WrappedLevelChunkData.ChunkData.class);
    }
    public static EquivalentConverter<WrappedLevelChunkData.LightData> getWrappedLightDataConverter() {
        return Converters.passthrough(WrappedLevelChunkData.LightData.class);
    }
    public static EquivalentConverter<WrappedTeamParameters> getWrappedTeamParametersConverter() {
        return convert(WrappedTeamParameters.class,WrappedTeamParameters::getHandle,WrappedTeamParameters::new);
    }
    public static EquivalentConverter<WrappedNumberFormat> getWrappedNumberFormatConverter() {
        return convert(WrappedNumberFormat.class,WrappedNumberFormat::getHandle,WrappedNumberFormat::fromHandle);
    }
    public static EquivalentConverter<WrappedWatchableObject> getWatchableObjectConverter() {
        return convert(WrappedWatchableObject.class,WrappedWatchableObject::getHandle,WrappedWatchableObject::new);
    }
    public static EquivalentConverter<WrappedDataValue> getDataValueConverter() {
        return convert(WrappedDataValue.class,WrappedDataValue::getHandle,WrappedDataValue::new);
    }
    public static EquivalentConverter<WrappedDataWatcher> getDataWatcherConverter() {
        return convert(WrappedDataWatcher.class,WrappedDataWatcher::getHandle,WrappedDataWatcher::new);
    }
    public static EquivalentConverter<WorldType> getWorldTypeConverter() {
        return Converters.passthrough(WorldType.class);
    }
    public static EquivalentConverter<EntityType> getEntityTypeConverter() {
        return Converters.passthrough(EntityType.class);
    }
    public static EquivalentConverter<WrappedServerPing> getWrappedServerPingConverter() {
        return convert(WrappedServerPing.class,WrappedServerPing::getHandle,WrappedServerPing::fromHandle);
    }
    public static EquivalentConverter<WrappedStatistic> getWrappedStatisticConverter() {
        return Converters.passthrough(WrappedStatistic.class);
    }
    public static EquivalentConverter<Material> getBlockConverter() {
        return Converters.passthrough(Material.class);
    }
    public static EquivalentConverter<World> getWorldConverter() {
        return Converters.passthrough(World.class);
    }
    public static EquivalentConverter<PotionEffect> getPotionEffectConverter() {
        return Converters.passthrough(PotionEffect.class);
    }
    public static EquivalentConverter<Vector> getVectorConverter() {
        return Converters.passthrough(Vector.class);
    }
    public static EquivalentConverter<Sound> getSoundConverter() {
        return Converters.passthrough(Sound.class);
    }
    public static EquivalentConverter<WrappedParticle> getParticleConverter() {
        return convert(WrappedParticle.class,WrappedParticle::getHandle,WrappedParticle::fromHandle);
    }
    public static EquivalentConverter<Advancement> getAdvancementConverter() {
        return Converters.passthrough(Advancement.class);
    }
    public static EquivalentConverter<PotionEffectType> getEffectTypeConverter() {
        return Converters.passthrough(PotionEffectType.class);
    }
    public static EquivalentConverter<World> getWorldKeyConverter() {
        return Converters.passthrough(World.class);
    }
    public static EquivalentConverter<World> getDimensionConverter() {
        return Converters.passthrough(World.class);
    }
    public static EquivalentConverter<Integer> getDimensionIDConverter() {
        return Converters.passthrough(Integer.class);
    }
    public static EquivalentConverter<BlockPosition> getSectionPositionConverter() {
        return Converters.passthrough(BlockPosition.class);
    }
    public static EquivalentConverter<Integer> getGameStateConverter() {
        return Converters.passthrough(Integer.class);
    }
}
