package dev.geco.gsit.mcv.v26_3.model;

import dev.geco.gsit.mcv.v26_3.event.PacketHandler;
import dev.geco.gsit.model.PoseType;
import dev.geco.gsit.model.Seat;
import org.bukkit.entity.Player;

public record Pose(Seat seat, PoseType type) implements dev.geco.gsit.model.Pose {
    public Seat getSeat() { return seat; }
    public Player getPlayer() { return (Player)seat.getEntity(); }
    public PoseType getPoseType() { return type; }
    public void spawn() {
        int pose = switch (type) {
            case LAY, LEGS_UP -> 2;
            case BELLYFLOP -> 3;
            case SPIN -> 4;
        };
        PacketHandler.show(getPlayer(),pose,pose == 2 ? seat.getLocation() : null);
    }
    public void remove() { PacketHandler.reset(getPlayer()); }
}
