package br.breach.origem;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Cria e identifica o Coração Primordial e os 7 fragmentos (relíquias). */
public final class Items {
    private Items() {}

    /** Ids dos modelos do resource pack (breach:<id>). */
    public static final String[] RELICS = {"ghost", "chameleon", "raven", "zombie", "sentinel", "vampire", "paradox", "specter"};
    /** Quantos fragmentos giram em volta do usuário nos efeitos (os 7 originais). */
    public static final int ORBIT = 7;
    private static final String[] NAMES = {"Fantasma", "Camaleão", "Corvo", "Zombie", "Sentinela", "Vampiro", "Paradoxo", "Espectro"};
    private static final int[] RGB = {0x6FF0E0, 0xA080F0, 0x8070C0, 0x7EC850, 0xF0C050, 0xF0505A, 0xE0A030, 0xC8C8E0};

    private static NamespacedKey heartKey;
    private static NamespacedKey fragKey;

    public static void init(OrigemPlugin plugin) {
        heartKey = new NamespacedKey(plugin, "heart");
        fragKey = new NamespacedKey(plugin, "fragment");
    }

    public static Color color(int i) {
        return Color.fromRGB(RGB[i]);
    }

    public static boolean isRelic(String id) {
        for (String r : RELICS) {
            if (r.equals(id)) return true;
        }
        return false;
    }

    public static int indexOf(String id) {
        for (int i = 0; i < RELICS.length; i++) {
            if (RELICS[i].equals(id)) return i;
        }
        return 0;
    }

    private static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    public static ItemStack heart() {
        ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(line("Coração Primordial", NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
        meta.lore(List.of(
                line("A origem de todas as relíquias.", NamedTextColor.GRAY),
                Component.empty(),
                line("Botão direito: Eco Primordial", NamedTextColor.GOLD),
                line("Shift + botão direito: Fragmentação", NamedTextColor.GOLD),
                line("Botão esquerdo: Clear (limpa quem está à frente)", NamedTextColor.GOLD),
                line("Tecla F: Auto Repartição", NamedTextColor.DARK_RED),
                Component.empty(),
                line("Quem o carrega é invencível.", NamedTextColor.LIGHT_PURPLE)
        ));
        NamespacedKey model = NamespacedKey.fromString("breach:origin");
        if (model != null) meta.setItemModel(model);
        meta.setMaxStackSize(1);
        meta.setEnchantmentGlintOverride(true);
        meta.setRarity(ItemRarity.EPIC);
        meta.getPersistentDataContainer().set(heartKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack fragment(String id) {
        int idx = indexOf(id);
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();
        TextColor tc = TextColor.color(RGB[idx]);
        meta.displayName(line("Fragmento do " + NAMES[idx], tc).decoration(TextDecoration.BOLD, true));
        meta.lore(List.of(
                line("Um estilhaço do Coração Primordial.", NamedTextColor.GRAY),
                line("Caiu do céu quando a Origem se partiu.", NamedTextColor.DARK_GRAY)
        ));
        // O Espectro ainda não tem modelo no resource pack: usa a ametista comum.
        if (!id.equals("specter")) {
            NamespacedKey model = NamespacedKey.fromString("breach:" + id);
            if (model != null) meta.setItemModel(model);
        }
        meta.setMaxStackSize(1);
        meta.setEnchantmentGlintOverride(true);
        meta.setRarity(ItemRarity.EPIC);
        meta.getPersistentDataContainer().set(fragKey, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    public static boolean isHeart(ItemStack item) {
        if (item == null || item.getType() != Material.HEART_OF_THE_SEA || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(heartKey, PersistentDataType.BYTE);
    }
}
