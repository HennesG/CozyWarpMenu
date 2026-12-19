package me.hennesg.cozywarpmenu.render.text;

import me.hennesg.cozywarpmenu.render.RenderAssets;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

public final class Fonts {
    /** Verweist auf assets/hermannmod/font/inter.json */
    public static final FontDescription INTER =
            new FontDescription.Resource(Identifier.fromNamespaceAndPath(RenderAssets.NAMESPACE, "inter"));

    private Fonts() {}

    /** Text mit unserer Schrift statt der Vanilla-Schrift. */
    public static Component styled(String text, FontDescription font) {
        return Component.literal(text).withStyle(Style.EMPTY.withFont(font));
    }
}
