package clib.net.kyori.adventure.text;

public interface TranslatableComponent extends Component {
    interface Builder extends ComponentBuilder {
        Builder key(String key);
    }
}
