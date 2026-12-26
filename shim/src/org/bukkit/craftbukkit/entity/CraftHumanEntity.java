package org.bukkit.craftbukkit.entity;

import java.util.Set;
import java.util.UUID;
import org.bukkit.permissions.PermissibleBase;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.permissions.PermissionAttachmentInfo;
import org.bukkit.plugin.Plugin;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Permission plugins replace the field "perm" with their own. */
public abstract class CraftHumanEntity extends PlayerMock {
    protected PermissibleBase perm = new PermissibleBase(this);

    protected CraftHumanEntity(ServerMock server, String name, UUID id) { super(server, name, id); }

    // The base constructor runs first.
    private PermissibleBase perm() { return perm == null ? perms : perm; }
    @Override public boolean isPermissionSet(String n) { return perm().isPermissionSet(n); }
    @Override public boolean isPermissionSet(Permission p) { return perm().isPermissionSet(p); }
    @Override public boolean hasPermission(String n) { return perm().hasPermission(n); }
    @Override public boolean hasPermission(Permission p) { return perm().hasPermission(p); }
    @Override public PermissionAttachment addAttachment(Plugin p, String n, boolean v) { return perm().addAttachment(p, n, v); }
    @Override public PermissionAttachment addAttachment(Plugin p) { return perm().addAttachment(p); }
    @Override public PermissionAttachment addAttachment(Plugin p, String n, boolean v, int t) { return perm().addAttachment(p, n, v, t); }
    @Override public PermissionAttachment addAttachment(Plugin p, int t) { return perm().addAttachment(p, t); }
    @Override public void removeAttachment(PermissionAttachment a) { perm().removeAttachment(a); }
    @Override public void recalculatePermissions() { perm().recalculatePermissions(); }
    @Override public Set<PermissionAttachmentInfo> getEffectivePermissions() { return perm().getEffectivePermissions(); }
}
