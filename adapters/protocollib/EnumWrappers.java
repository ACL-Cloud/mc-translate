package com.comphenix.protocol.wrappers;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.reflect.EquivalentConverter;
import java.util.*;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;

@SuppressWarnings({"unchecked","rawtypes"})
public abstract class EnumWrappers {
    private static String camel(String s) {
        StringBuilder text=new StringBuilder();
        for (String part:s.toLowerCase(Locale.ROOT).split("_"))
            text.append(text.isEmpty() ? part : Character.toUpperCase(part.charAt(0))+part.substring(1));
        return text.toString();
    }
    public interface AliasedEnum { String[] getAliases(); }
    public static class EnumConverter<T extends Enum<T>> implements EquivalentConverter<T> {
        final Class<?> generic;
        final Class<T> specific;
        public EnumConverter(Class<?> generic,Class<T> specific) { this.generic=generic; this.specific=specific; }
        public Class<T> getSpecificType() { return specific; }
        public Object getGeneric(T value) {
            if (value==null || generic.isInstance(value)) return value;
            return Enum.valueOf((Class)generic,value.name());
        }
        public T getSpecific(Object value) {
            if (value==null || specific.isInstance(value)) return specific.cast(value);
            if (value instanceof Number n) return specific.getEnumConstants()[n.intValue()];
            return Enum.valueOf(specific,((Enum<?>)value).name());
        }
    }
    public static class IndexedEnumConverter<T extends Enum<T>> extends EnumConverter<T> {
        public IndexedEnumConverter(Class<T> specific,Class<?> generic) { super(generic,specific); }
        public Object getGeneric(T value) { return generic.isEnum() ? generic.getEnumConstants()[value.ordinal()] : value.ordinal(); }
        public T getSpecific(Object value) { return value instanceof Enum<?> e ? specific.getEnumConstants()[e.ordinal()] : super.getSpecific(value); }
        public Class<T> getSpecificType() { return specific; }
    }
    public static class FauxEnumConverter<T extends Enum<T>> extends EnumConverter<T> {
        public FauxEnumConverter(Class<T> specific,Class<?> generic) { super(generic,specific); }
        public Object getGeneric(T value) {
            try { return generic.getField(value.name()).get(null); }
            catch (ReflectiveOperationException e) { throw new IllegalArgumentException(value.name(),e); }
        }
        public T getSpecific(Object value) {
            for (T constant:specific.getEnumConstants()) if (getGeneric(constant)==value) return constant;
            return null;
        }
        public Class<T> getSpecificType() { return specific; }
    }
    public static class AliasedEnumConverter<T extends Enum<T> & AliasedEnum> extends EnumConverter<T> {
        public AliasedEnumConverter(Class<?> generic,Class<T> specific) { super(generic,specific); }
        public Object getGeneric(T value) {
            for (String alias:value.getAliases()) for (Object o:generic.getEnumConstants()) if (((Enum)o).name().equals(alias)) return o;
            return super.getGeneric(value);
        }
        public T getSpecific(Object value) {
            for (T v:specific.getEnumConstants()) if (Arrays.asList(v.getAliases()).contains(((Enum)value).name())) return v;
            return super.getSpecific(value);
        }
        public Class<T> getSpecificType() { return specific; }
    }
    private static final Map<Class<?>,EquivalentConverter<?>> TYPES=new HashMap<>();
    static {
        for (Class<?> c:List.of(
            ChatFormatting.class, ChatType.class, ChatVisibility.class, ClientCommand.class,
            ClientIntent.class, CombatEventType.class, Difficulty.class, Dimension.class, Direction.class,
            DisplaySlot.class, EntityPose.class, EntityUseAction.class, Hand.class, HeightmapType.class,
            ItemSlot.class, NativeGameMode.class, Particle.class, PlayerAction.class, PlayerDigType.class,
            PlayerInfoAction.class, RenderType.class, ResourcePackStatus.class, ScoreboardAction.class,
            SoundCategory.class, TeamCollisionRule.class, TeamVisibility.class, TitleAction.class,
            WorldBorderAction.class))
            TYPES.put(c,new EnumConverter(c,c));
        TYPES.put(PacketType.Protocol.class,new EnumConverter<>(PacketType.Protocol.class,PacketType.Protocol.class));
    }
    private static <T> EquivalentConverter<T> converter(Class<T> c) { return (EquivalentConverter<T>)TYPES.get(c); }
    public static Map<Class<?>,EquivalentConverter<?>> getFromNativeMap() { return Collections.unmodifiableMap(TYPES); }
    public static Map<Class<?>,EquivalentConverter<?>> getFromWrapperMap() { return getFromNativeMap(); }
    public static <T extends Enum<T>> EquivalentConverter<T> getGenericConverter(Class<?> generic,Class<T> specific) {
        return new EnumConverter<>(generic,specific);
    }
    public static <E extends Enum<E>> EnumSet<E> createEmptyEnumSet(Class<?> type) { return EnumSet.noneOf((Class)type); }
    public static Class<?> getChatFormattingClass() { return ChatFormatting.class; }
    public static EquivalentConverter<ChatFormatting> getChatFormattingConverter() { return converter(ChatFormatting.class); }
    public static Class<?> getChatTypeClass() { return ChatType.class; }
    public static EquivalentConverter<ChatType> getChatTypeConverter() { return converter(ChatType.class); }
    public static Class<?> getChatVisibilityClass() { return ChatVisibility.class; }
    public static EquivalentConverter<ChatVisibility> getChatVisibilityConverter() { return converter(ChatVisibility.class); }
    public static Class<?> getClientCommandClass() { return ClientCommand.class; }
    public static EquivalentConverter<ClientCommand> getClientCommandConverter() { return converter(ClientCommand.class); }
    public static Class<?> getClientIntentClass() { return ClientIntent.class; }
    public static EquivalentConverter<ClientIntent> getClientIntentConverter() { return converter(ClientIntent.class); }
    public static Class<?> getCombatEventTypeClass() { return CombatEventType.class; }
    public static EquivalentConverter<CombatEventType> getCombatEventTypeConverter() { return converter(CombatEventType.class); }
    public static Class<?> getDifficultyClass() { return Difficulty.class; }
    public static EquivalentConverter<Difficulty> getDifficultyConverter() { return converter(Difficulty.class); }
    public static Class<?> getDirectionClass() { return Direction.class; }
    public static EquivalentConverter<Direction> getDirectionConverter() { return converter(Direction.class); }
    public static Class<?> getDisplaySlotClass() { return DisplaySlot.class; }
    public static EquivalentConverter<DisplaySlot> getDisplaySlotConverter() { return converter(DisplaySlot.class); }
    public static Class<?> getEntityPoseClass() { return EntityPose.class; }
    public static EquivalentConverter<EntityPose> getEntityPoseConverter() { return converter(EntityPose.class); }
    public static Class<?> getEntityUseActionClass() { return EntityUseAction.class; }
    public static EquivalentConverter<EntityUseAction> getEntityUseActionConverter() { return converter(EntityUseAction.class); }
    public static Class<?> getHandClass() { return Hand.class; }
    public static EquivalentConverter<Hand> getHandConverter() { return converter(Hand.class); }
    public static Class<?> getHeightmapTypeClass() { return HeightmapType.class; }
    public static EquivalentConverter<HeightmapType> getHeightmapTypeConverter() { return converter(HeightmapType.class); }
    public static Class<?> getItemSlotClass() { return ItemSlot.class; }
    public static EquivalentConverter<ItemSlot> getItemSlotConverter() { return converter(ItemSlot.class); }
    public static Class<?> getGameModeClass() { return NativeGameMode.class; }
    public static EquivalentConverter<NativeGameMode> getGameModeConverter() { return converter(NativeGameMode.class); }
    public static Class<?> getParticleClass() { return Particle.class; }
    public static EquivalentConverter<Particle> getParticleConverter() { return converter(Particle.class); }
    public static Class<?> getPlayerActionClass() { return PlayerAction.class; }
    public static EquivalentConverter<PlayerAction> getEntityActionConverter() { return converter(PlayerAction.class); }
    public static Class<?> getPlayerDigTypeClass() { return PlayerDigType.class; }
    public static EquivalentConverter<PlayerDigType> getPlayerDiggingActionConverter() { return converter(PlayerDigType.class); }
    public static Class<?> getPlayerInfoActionClass() { return PlayerInfoAction.class; }
    public static EquivalentConverter<PlayerInfoAction> getPlayerInfoActionConverter() { return converter(PlayerInfoAction.class); }
    public static Class<?> getRenderTypeClass() { return RenderType.class; }
    public static EquivalentConverter<RenderType> getRenderTypeConverter() { return converter(RenderType.class); }
    public static Class<?> getResourcePackStatusClass() { return ResourcePackStatus.class; }
    public static EquivalentConverter<ResourcePackStatus> getResourcePackStatusConverter() { return converter(ResourcePackStatus.class); }
    public static Class<?> getScoreboardActionClass() { return ScoreboardAction.class; }
    public static EquivalentConverter<ScoreboardAction> getUpdateScoreActionConverter() { return converter(ScoreboardAction.class); }
    public static Class<?> getSoundCategoryClass() { return SoundCategory.class; }
    public static EquivalentConverter<SoundCategory> getSoundCategoryConverter() { return converter(SoundCategory.class); }
    public static Class<?> getTeamCollisionRuleClass() { return TeamCollisionRule.class; }
    public static EquivalentConverter<TeamCollisionRule> getTeamCollisionRuleConverter() { return converter(TeamCollisionRule.class); }
    public static Class<?> getTeamVisibilityClass() { return TeamVisibility.class; }
    public static EquivalentConverter<TeamVisibility> getTeamVisibilityConverter() { return converter(TeamVisibility.class); }
    public static Class<?> getTitleActionClass() { return TitleAction.class; }
    public static EquivalentConverter<TitleAction> getTitleActionConverter() { return converter(TitleAction.class); }
    public static Class<?> getWorldBorderActionClass() { return WorldBorderAction.class; }
    public static EquivalentConverter<WorldBorderAction> getWorldBorderActionConverter() { return converter(WorldBorderAction.class); }
    public static Class<?> getProtocolClass() { return PacketType.Protocol.class; }
    public static EquivalentConverter<PacketType.Protocol> getProtocolConverter() { return converter(PacketType.Protocol.class); }

    public enum ChatFormatting {
        BLACK, DARK_BLUE, DARK_GREEN, DARK_AQUA, DARK_RED, DARK_PURPLE, GOLD, GRAY, DARK_GRAY, BLUE, GREEN,
        AQUA, RED, LIGHT_PURPLE, YELLOW, WHITE, OBFUSCATED, BOLD, STRIKETHROUGH, UNDERLINE, ITALIC,
        RESET;
        public ChatColor toBukkit() {
            return switch(this) { case OBFUSCATED -> ChatColor.MAGIC; default -> ChatColor.valueOf(name()); };
        }
        public static ChatFormatting fromBukkit(ChatColor color) { return color==ChatColor.MAGIC ? OBFUSCATED : valueOf(color.name()); }
    }
    public enum ChatType {
        CHAT, SYSTEM, GAME_INFO;
        public byte getId() { return (byte)ordinal(); }
    }
    public enum ChatVisibility {
        FULL, SYSTEM, HIDDEN
    }
    public enum ClientCommand {
        PERFORM_RESPAWN, REQUEST_STATS, OPEN_INVENTORY_ACHIEVEMENT
    }
    public enum ClientIntent {
        STATUS, LOGIN, TRANSFER
    }
    public enum CombatEventType {
        ENTER_COMBAT, END_COMBAT, ENTITY_DIED
    }
    public enum Difficulty {
        PEACEFUL, EASY, NORMAL, HARD
    }
    public enum Dimension {
        OVERWORLD, THE_NETHER, THE_END;
        public int getId() { return this==THE_NETHER ? -1 : this==THE_END ? 1 : 0; }
        public static Dimension fromId(int id) {
            for (var d:values()) if (d.getId()==id) return d;
            throw new IllegalArgumentException("Invalid dimension");
        }
    }
    public enum Direction {
        DOWN, UP, NORTH, SOUTH, WEST, EAST
    }
    public enum DisplaySlot {
        LIST, SIDEBAR, BELOW_NAME, TEAM_BLACK, TEAM_DARK_BLUE, TEAM_DARK_GREEN, TEAM_DARK_AQUA,
        TEAM_DARK_RED, TEAM_DARK_PURPLE, TEAM_GOLD, TEAM_GRAY, TEAM_DARK_GRAY, TEAM_BLUE, TEAM_GREEN,
        TEAM_AQUA, TEAM_RED, TEAM_LIGHT_PURPLE, TEAM_YELLOW, TEAM_WHITE
    }
    public enum EntityPose {
        STANDING, FALL_FLYING, SLEEPING, SWIMMING, SPIN_ATTACK, CROUCHING, LONG_JUMPING, DYING, CROAKING,
        USING_TONGUE, SITTING, ROARING, SNIFFING, EMERGING, DIGGING, SLIDING, SHOOTING,
        INHALING;
        public Object toNms() { return this; }
        public static EntityPose fromNms(Object pose) { return getEntityPoseConverter().getSpecific(pose); }
    }
    public enum EntityUseAction {
        INTERACT, ATTACK, INTERACT_AT
    }
    public enum Hand {
        MAIN_HAND, OFF_HAND
    }
    public enum HeightmapType {
        WORLD_SURFACE_WG, WORLD_SURFACE, OCEAN_FLOOR_WG, OCEAN_FLOOR, MOTION_BLOCKING,
        MOTION_BLOCKING_NO_LEAVES
    }
    public enum ItemSlot {
        MAINHAND, OFFHAND, FEET, LEGS, CHEST, HEAD, BODY, SADDLE
    }
    public enum NativeGameMode {
        NOT_SET, SURVIVAL, CREATIVE, ADVENTURE, SPECTATOR, NONE;
        public GameMode toBukkit() { return this==NOT_SET || this==NONE ? null : GameMode.valueOf(name()); }
        public static NativeGameMode fromBukkit(GameMode mode) { return mode==null ? NOT_SET : valueOf(mode.name()); }
    }
    public enum Particle {
        EXPLOSION_NORMAL, EXPLOSION_LARGE, EXPLOSION_HUGE, FIREWORKS_SPARK, WATER_BUBBLE, WATER_SPLASH,
        WATER_WAKE, SUSPENDED, SUSPENDED_DEPTH, CRIT, CRIT_MAGIC, SMOKE_NORMAL, SMOKE_LARGE, SPELL,
        SPELL_INSTANT, SPELL_MOB, SPELL_MOB_AMBIENT, SPELL_WITCH, DRIP_WATER, DRIP_LAVA, VILLAGER_ANGRY,
        VILLAGER_HAPPY, TOWN_AURA, NOTE, PORTAL, ENCHANTMENT_TABLE, FLAME, LAVA, FOOTSTEP, CLOUD, REDSTONE,
        SNOWBALL, SNOW_SHOVEL, SLIME, HEART, BARRIER, ITEM_CRACK, BLOCK_CRACK, BLOCK_DUST, WATER_DROP,
        ITEM_TAKE, MOB_APPEARANCE, DRAGON_BREATH, END_ROD, DAMAGE_INDICATOR, SWEEP_ATTACK, FALLING_DUST,
        TOTEM, SPIT;
        public String getName() { return camel(name()); }
        public int getId() { return ordinal(); }
        public boolean isLongDistance() { return this==EXPLOSION_HUGE || this==EXPLOSION_LARGE || this==MOB_APPEARANCE; }
        public int getDataLength() {
            return switch(this) { case ITEM_CRACK -> 2; case BLOCK_CRACK,BLOCK_DUST,FALLING_DUST -> 1; default -> 0; };
        }
        public static Particle getByName(String name) {
            for (Particle p:values()) if (p.getName().equalsIgnoreCase(name)) return p;
            return null;
        }
        public static Particle getById(int id) { return id<0 || id>=values().length ? null : values()[id]; }
    }
    public enum PlayerAction implements AliasedEnum {
        START_SNEAKING, STOP_SNEAKING, STOP_SLEEPING, START_SPRINTING, STOP_SPRINTING, START_RIDING_JUMP,
        STOP_RIDING_JUMP, OPEN_INVENTORY, START_FALL_FLYING;
        public String[] getAliases() {
            return switch(this) {
                case START_SNEAKING -> new String[]{"PRESS_SHIFT_KEY"};
                case STOP_SNEAKING -> new String[]{"RELEASE_SHIFT_KEY"};
                default -> new String[0];
            };
        }
    }
    public enum PlayerDigType implements AliasedEnum {
        START_DESTROY_BLOCK, ABORT_DESTROY_BLOCK, STOP_DESTROY_BLOCK, DROP_ALL_ITEMS, DROP_ITEM,
        RELEASE_USE_ITEM, SWAP_HELD_ITEMS;
        public String[] getAliases() { return this==SWAP_HELD_ITEMS ? new String[]{"SWAP_ITEM_WITH_OFFHAND"} : new String[0]; }
    }
    public enum PlayerInfoAction {
        ADD_PLAYER, INITIALIZE_CHAT, UPDATE_GAME_MODE, UPDATE_LISTED, UPDATE_LATENCY, UPDATE_DISPLAY_NAME,
        UPDATE_LIST_ORDER, UPDATE_HAT, REMOVE_PLAYER
    }
    public enum RenderType {
        INTEGER, HEARTS
    }
    public enum ResourcePackStatus {
        SUCCESSFULLY_LOADED, DECLINED, FAILED_DOWNLOAD, ACCEPTED, DOWNLOADED, INVALID_URL, FAILED_RELOAD,
        DISCARDED
    }
    public enum ScoreboardAction {
        CHANGE, REMOVE
    }
    public enum SoundCategory {
        MASTER, MUSIC, RECORDS, WEATHER, BLOCKS, HOSTILE, NEUTRAL, PLAYERS, AMBIENT, VOICE,
        UI;
        public String getKey() {
            String key=name().toLowerCase(Locale.ROOT);
            return key.endsWith("s") ? key.substring(0,key.length()-1) : key;
        }
        public static SoundCategory getByKey(String key) {
            for (SoundCategory value:values()) if (value.getKey().equalsIgnoreCase(key)) return value;
            return null;
        }
    }
    public enum TeamCollisionRule {
        ALWAYS, NEVER, PUSH_OTHER_TEAMS, PUSH_OWN_TEAM;
        public String toString() { return camel(name()); }
        public static TeamCollisionRule fromName(String name) {
            for (var v:values()) if (v.toString().equalsIgnoreCase(name)) return v;
            return null;
        }
    }
    public enum TeamVisibility {
        ALWAYS, NEVER, HIDE_FOR_OTHER_TEAMS, HIDE_FOR_OWN_TEAM;
        public String toString() { return camel(name()); }
        public static TeamVisibility fromName(String name) {
            for (var v:values()) if (v.toString().equalsIgnoreCase(name)) return v;
            return null;
        }
    }
    public enum TitleAction {
        TITLE, SUBTITLE, ACTIONBAR, TIMES, CLEAR, RESET
    }
    public enum WorldBorderAction {
        SET_SIZE, LERP_SIZE, SET_CENTER, INITIALIZE, SET_WARNING_TIME, SET_WARNING_BLOCKS
    }
}
