package clib.net.kyori.adventure.text;

public interface TextComponent extends Component {
    default Component append(ComponentBuilder other) {
        var joined = value().append(other.build().value());
        return () -> joined;
    }
}
