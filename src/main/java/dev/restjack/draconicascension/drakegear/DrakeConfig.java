package dev.restjack.draconicascension.drakegear;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

import static dev.restjack.draconicascension.drakegear.DrakeStats.*;

/**
 * Drake gear numbers: {@code [drakeGear]} in the server config ({@code config/draconicascension-server.toml}, #134;
 * NeoForge sends it to the clients, so tooltips match). Every value is read when it is used, so a change applies without a
 * restart: damage on the next tick, attack speed and the chestpiece's armour when the piece is next equipped (#77).
 */
public final class DrakeConfig {
    private DrakeConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;

    static {
        B.comment("Drake gear: the Drake tier of Draconic's pickaxe, sword, bow and chestpiece, fused from Netherite.", ConfigFiles.LIVE)
                .push("drakeGear");
        B.comment("Drake Pickaxe. Netherite: speed 9, damage 6, attack speed 1.2. Wyvern: 15, 6.25, 1.5.",
                "A held tool picks up a new attack speed when it is next equipped.").push("pickaxe");
    }
    public static final ModConfigSpec.DoubleValue PICKAXE_MINING_SPEED = B.comment("Mining speed.")
            .defineInRange("miningSpeed", PICKAXE_SPEED, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue PICKAXE_ATTACK_DAMAGE = B.comment("Attack damage (before damage modules).")
            .defineInRange("attackDamage", PICKAXE_DAMAGE, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue PICKAXE_ATTACK_SPEED = B.comment("Attack speed (before speed modules).")
            .defineInRange("attackSpeed", PICKAXE_SWING, 0.1, 100.0);

    static {
        B.pop().comment("Drake Sword. Netherite: damage 8, attack speed 1.6. Wyvern: 8.75, 2.0.",
                "A held sword picks up a new attack speed when it is next equipped.").push("sword");
    }
    public static final ModConfigSpec.DoubleValue SWORD_ATTACK_DAMAGE = B.comment("Attack damage (before damage modules).")
            .defineInRange("attackDamage", SWORD_DAMAGE, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue SWORD_ATTACK_SPEED = B.comment("Attack speed (before speed modules).")
            .defineInRange("attackSpeed", SWORD_SWING, 0.1, 100.0);

    static {
        B.pop().comment("Drake Chestpiece (no shield at this tier). Netherite chestplate: armour 8, toughness 3, knockback resistance 0.1.",
                "A worn chestpiece picks up new numbers when it is next put on or charged.").push("chestpiece");
    }
    public static final ModConfigSpec.IntValue CHESTPIECE_ARMOR = B.comment("Armour points.")
            .defineInRange("armor", CHEST_ARMOR, 0, 30);
    public static final ModConfigSpec.DoubleValue CHESTPIECE_TOUGHNESS = B.comment("Armour toughness.")
            .defineInRange("toughness", CHEST_TOUGHNESS, 0.0, 20.0);
    public static final ModConfigSpec.DoubleValue CHESTPIECE_KNOCKBACK = B.comment("Knockback resistance (0.1 = 10 %).")
            .defineInRange("knockbackResistance", CHEST_KNOCKBACK, 0.0, 1.0);

    static {
        B.pop().comment("Built-in energy (OP). Energy modules add to it. The bow uses Draconic's own cost per shot (about 6,000 OP).").push("energy");
    }
    public static final ModConfigSpec.LongValue TOOL_CAPACITY = B.comment("OP the pickaxe, sword and bow hold with no energy module.")
            .defineInRange("toolCapacity", TOOL_ENERGY, 0L, Long.MAX_VALUE);
    public static final ModConfigSpec.LongValue TOOL_RECEIVE = B.comment("OP per tick the pickaxe, sword and bow take in while charging.")
            .defineInRange("toolTransfer", TOOL_TRANSFER, 0L, Long.MAX_VALUE);
    public static final ModConfigSpec.LongValue CHESTPIECE_CAPACITY = B.comment("OP the chestpiece holds with no energy module.")
            .defineInRange("chestpieceCapacity", CHEST_ENERGY, 0L, Long.MAX_VALUE);
    public static final ModConfigSpec.LongValue CHESTPIECE_RECEIVE = B.comment("OP per tick the chestpiece takes in while charging.")
            .defineInRange("chestpieceTransfer", CHEST_TRANSFER, 0L, Long.MAX_VALUE);

    static {
        B.pop(2);
    }


    /** The value, or its default before the config is loaded (registration time, or a client not yet on a server). */
    static double get(ModConfigSpec.DoubleValue v) {
        return ConfigFiles.SERVER.isLoaded() ? v.get() : v.getDefault();
    }

    static long get(ModConfigSpec.LongValue v) {
        return ConfigFiles.SERVER.isLoaded() ? v.get() : v.getDefault();
    }

    static int get(ModConfigSpec.IntValue v) {
        return ConfigFiles.SERVER.isLoaded() ? v.get() : v.getDefault();
    }
}
