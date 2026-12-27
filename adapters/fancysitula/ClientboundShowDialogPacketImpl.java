package de.oliver.fancysitula.versions.v26_4.packets;

import com.google.gson.*;
import de.oliver.fancysitula.api.dialogs.*;
import de.oliver.fancysitula.api.dialogs.actions.*;
import de.oliver.fancysitula.api.dialogs.body.*;
import de.oliver.fancysitula.api.dialogs.inputs.*;
import de.oliver.fancysitula.api.dialogs.types.*;
import de.oliver.fancysitula.api.entities.FS_RealPlayer;
import de.oliver.fancysitula.api.packets.FS_ClientboundShowDialogPacket;
import nativehost.Packets;

public final class ClientboundShowDialogPacketImpl extends FS_ClientboundShowDialogPacket {
    public ClientboundShowDialogPacketImpl(FS_Dialog source) { super(source); }

    private static JsonObject button(FS_DialogActionButton b) {
        JsonObject obj = new JsonObject();
        var data = b.getButtonData();
        obj.addProperty("label",data.getLabel());
        obj.addProperty("tooltip",data.getTooltip());
        obj.addProperty("width",data.getWidth());
        JsonObject action = new JsonObject();
        switch (b.getAction()) {
            case FS_DialogRunCommandAction a -> {
                action.addProperty("type","run_command");
                action.addProperty("command",a.getCommand());
            }
            case FS_DialogCopyToClipboardAction a -> {
                action.addProperty("type","copy_to_clipboard");
                action.addProperty("value",a.getValue());
            }
            case FS_DialogCustomAction a -> {
                action.addProperty("type","custom");
                action.addProperty("id",a.getId());
                JsonObject additions = new JsonObject();
                if (a.getAdditions() != null) a.getAdditions().forEach(additions::addProperty);
                action.add("additions",additions);
            }
            case null, default -> { return obj; }
        }
        obj.add("action",action);
        return obj;
    }
    private static JsonObject encode(FS_Dialog dialog) {
        JsonObject obj = new JsonObject();
        FS_CommonDialogData data = switch (dialog) {
            case FS_ConfirmationDialog d -> {
                obj.addProperty("type","confirmation");
                obj.add("yes",button(d.getYesButton()));
                obj.add("no",button(d.getNoButton()));
                yield d.getDialogData();
            }
            case FS_NoticeDialog d -> {
                obj.addProperty("type","notice");
                if (d.getActionButton() != null) obj.add("action",button(d.getActionButton()));
                yield d.getDialogData();
            }
            case FS_MultiActionDialog d -> {
                obj.addProperty("type","multi_action");
                JsonArray actions = new JsonArray();
                d.getActions().forEach(b -> actions.add(button(b)));
                obj.add("actions",actions);
                obj.addProperty("columns",d.getColumns());
                if (d.getExitAction() != null) obj.add("exit_action",button(d.getExitAction()));
                yield d.getDialogData();
            }
            case FS_DialogListDialog d -> {
                obj.addProperty("type","dialog_list");
                JsonArray dialogs = new JsonArray();
                d.getDialogs().forEach(child -> dialogs.add(encode(child)));
                obj.add("dialogs",dialogs);
                obj.addProperty("columns",d.getColumns());
                obj.addProperty("button_width",d.getButtonWidth());
                if (d.getExitButton() != null) obj.add("exit_action",button(d.getExitButton()));
                yield d.getDialogData();
            }
            default -> throw new IllegalArgumentException(dialog.getClass().getName());
        };
        obj.addProperty("title",data.getTitle());
        obj.addProperty("external_title",data.getExternalTitle());
        obj.addProperty("can_close_with_escape",data.isCanCloseWithEscape());
        obj.addProperty("pause",data.isPause());
        if (data.getAfterAction() != null) obj.addProperty("after_action",data.getAfterAction().name().toLowerCase(java.util.Locale.ROOT));
        JsonArray body = new JsonArray();
        if (data.getBody() != null) for (var part : data.getBody()) {
            if (part instanceof FS_DialogTextBody text) {
                JsonObject line = new JsonObject();
                line.addProperty("type","plain_message");
                line.addProperty("contents",text.getText());
                line.addProperty("width",text.getWidth());
                body.add(line);
            }
        }
        obj.add("body",body);
        JsonArray inputs = new JsonArray();
        if (data.getInputs() != null) for (var input : data.getInputs()) {
            JsonObject field = new JsonObject();
            field.addProperty("key",input.getKey());
            switch (input.getControl()) {
                case FS_DialogTextInput t -> {
                    field.addProperty("type","text");
                    field.addProperty("label",t.getLabel());
                    field.addProperty("initial",t.getInitial());
                    field.addProperty("max_length",t.getMaxLength());
                    field.addProperty("width",t.getWidth());
                }
                case FS_DialogBooleanInput t -> {
                    field.addProperty("type","boolean");
                    field.addProperty("label",t.getLabel());
                    field.addProperty("initial",t.isInitial());
                    field.addProperty("on_true",t.getOnTrue());
                    field.addProperty("on_false",t.getOnFalse());
                }
                case FS_DialogNumberRangeInput t -> {
                    field.addProperty("type","number_range");
                    field.addProperty("label",t.getLabel());
                    field.addProperty("start",t.getStart());
                    field.addProperty("end",t.getEnd());
                    field.addProperty("initial",t.getInitial());
                    field.addProperty("step",t.getStep());
                }
                case FS_DialogSingleOptionInput t -> {
                    field.addProperty("type","single_option");
                    field.addProperty("label",t.getLabel());
                    JsonArray options = new JsonArray();
                    for (var e : t.getEntries()) {
                        JsonObject choice = new JsonObject();
                        choice.addProperty("id",e.getId());
                        choice.addProperty("display",e.getDisplay());
                        choice.addProperty("initial",e.isInitial());
                        options.add(choice);
                    }
                    field.add("options",options);
                }
                default -> { continue; }
            }
            inputs.add(field);
        }
        obj.add("inputs",inputs);
        return obj;
    }
    @Override public Object createPacket() { return Packets.dialog(encode(dialog)); }
    @Override protected void sendPacketTo(FS_RealPlayer player) {
        Packets.send(player.getBukkitPlayer(),(byte[])createPacket());
    }
}
