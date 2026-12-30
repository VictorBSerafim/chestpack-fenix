package fenix.chestpack;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

/** Offered on top of other server packs: a pack with its own id does not replace the one vane sends. */
record TexturePack(UUID id, String url, byte[] sha1, String prompt, boolean required) {
    private static final int SHA1_BYTES = 20;
    /** Java also accepts shortened ones. */
    private static final String FULL_UUID = "\\p{XDigit}{8}(-\\p{XDigit}{4}){3}-\\p{XDigit}{12}";

    static TexturePack from(ConfigurationSection config) {
        // Without a second argument, sections missing from an older config.yml use the values shipped with the plugin.
        String sha1 = Objects.requireNonNullElse(config.getString("sha1"), "");
        byte[] hash = HexFormat.of().parseHex(sha1);
        if (hash.length != SHA1_BYTES) {
            throw new IllegalArgumentException("sha1 must have 40 hexadecimal digits");
        }
        return new TexturePack(readId(config, sha1), Objects.requireNonNullElse(config.getString("url"), ""), hash,
            Objects.requireNonNullElse(config.getString("prompt"), ""), config.getBoolean("required"));
    }

    /** With a fixed id, other plugins can recognize the pack, and a new version of it replaces the old one. */
    private static UUID readId(ConfigurationSection config, String sha1) {
        // The id shipped with the plugin belongs to the pack shipped with it, not to one that someone set without an id.
        boolean isOtherPack = config.isSet("sha1") && !config.isSet("id");
        String id = isOtherPack ? "" : Objects.requireNonNullElse(config.getString("id"), "");
        if (id.isBlank()) {
            return UUID.nameUUIDFromBytes(("chestpack-fenix:" + sha1).getBytes(StandardCharsets.UTF_8));
        }
        if (!id.matches(FULL_UUID)) {
            throw new IllegalArgumentException("id must be a UUID such as 123e4567-e89b-42d3-a456-426614174000");
        }
        return UUID.fromString(id);
    }

    void offer(Player player) {
        player.addResourcePack(id, url, sha1, prompt, required);
    }
}
