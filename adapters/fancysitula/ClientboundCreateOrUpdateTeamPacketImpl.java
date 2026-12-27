package de.oliver.fancysitula.versions.v26_4.packets;

import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundCreateOrUpdateTeamPacket;
import nativehost.Packets;
import java.util.List;

public final class ClientboundCreateOrUpdateTeamPacketImpl extends FS_ClientboundCreateOrUpdateTeamPacket {
    public ClientboundCreateOrUpdateTeamPacketImpl(String name, CreateTeam t) { super(name, t); }
    public ClientboundCreateOrUpdateTeamPacketImpl(String name, RemoveTeam t) { super(name,t); }
    public ClientboundCreateOrUpdateTeamPacketImpl(String name, UpdateTeam t) { super(name,t); }
    public ClientboundCreateOrUpdateTeamPacketImpl(String name, AddEntity t) { super(name,t); }
    public ClientboundCreateOrUpdateTeamPacketImpl(String name, RemoveEntity t) { super(name,t); }

    @Override public Object createPacket() {
        Packets.Team options = null;
        List<String> members = switch (method) {
            case CREATE_TEAM -> createTeam.getEntities();
            case ADD_ENTITY -> addEntity.getEntities();
            case REMOVE_ENTITY -> removeEntity.getEntities();
            default -> List.of();
        };
        if (method == Method.CREATE_TEAM || method == Method.UPDATE_TEAM) {
            boolean create = method == Method.CREATE_TEAM;
            var color = create ? createTeam.getColor() : updateTeam.getColor();
            boolean fire = create ? createTeam.isAllowFriendlyFire() : updateTeam.isAllowFriendlyFire();
            boolean see = create ? createTeam.isCanSeeFriendlyInvisibles() : updateTeam.isCanSeeFriendlyInvisibles();
            options = new Packets.Team(create ? createTeam.getDisplayName() : updateTeam.getDisplayName(),
                create ? createTeam.getPrefix() : updateTeam.getPrefix(),
                create ? createTeam.getSuffix() : updateTeam.getSuffix(),
                (create ? createTeam.getNameTagVisibility() : updateTeam.getNameTagVisibility()).ordinal(),
                (create ? createTeam.getCollisionRule() : updateTeam.getCollisionRule()).ordinal(),
                color == null ? -1 : color.getId(),(fire ? 1 : 0) | (see ? 2 : 0));
        }
        return Packets.team(teamName,method.ordinal(),options,members);
    }

    @Override public void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(), (byte[])createPacket());
    }
}
