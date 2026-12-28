package fenix.chestpack;

import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.Tag;

/** The blocks that have larger versions. The ids are used by recipes and by the resource pack. */
enum StorageKind {
    CHEST(Material.CHEST, "chest", "Baú", ""),
    TRAPPED_CHEST(Material.TRAPPED_CHEST, "trapped_chest", "Baú com armadilha", "trapped_chest_"),
    BARREL(Material.BARREL, "barrel", "Barril", "barrel_"),
    ENDER_CHEST(Material.ENDER_CHEST, "ender_chest", "Baú do fim", "ender_chest_"),
    /** Any colour. The material stands for the undyed one. */
    SHULKER_BOX(Material.SHULKER_BOX, "shulker_box", "Caixa de shulker", "shulker_box_");

    final Material material;
    final String id;
    final String displayName;
    private final String partPrefix;

    StorageKind(Material material, String id, String displayName, String partPrefix) {
        this.material = material;
        this.id = id;
        this.displayName = displayName;
        this.partPrefix = partPrefix;
    }

    String nameOf(ChestTier tier) {
        return displayName + " de " + tier.displayName;
    }

    /** Short names for the middle of a sentence, such as "o baú", "no baú" and "este baú". */
    String theNoun() {
        return this == SHULKER_BOX ? "a caixa" : "o " + masculineNoun();
    }

    String inNoun() {
        return this == SHULKER_BOX ? "na caixa" : "no " + masculineNoun();
    }

    String thisNoun() {
        return this == SHULKER_BOX ? "esta caixa" : "este " + masculineNoun();
    }

    private String masculineNoun() {
        return this == BARREL ? "barril" : "baú";
    }

    /** The model of a part shown over the placed block. */
    String partId(ChestTier tier, String part) {
        return tier.id + "_" + partPrefix + part;
    }

    static Optional<StorageKind> of(Material material) {
        if (Tag.SHULKER_BOXES.isTagged(material)) {
            return Optional.of(SHULKER_BOX);
        }
        for (StorageKind kind : values()) {
            if (kind.material == material) {
                return Optional.of(kind);
            }
        }
        return Optional.empty();
    }
}
