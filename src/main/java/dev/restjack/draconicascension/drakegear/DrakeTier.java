package dev.restjack.draconicascension.drakegear;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.init.EquipCfg;
import com.brandon3055.draconicevolution.items.equipment.DETier;

/**
 * Draconic's Draconium tier ({@link TechLevel#DRACONIUM}, index 0: what DA calls Drake), with the stats from our config
 * instead of Draconic's. One subclass per tool, because the config holds the number the player sees and Draconic multiplies
 * the tier value by a per-tool factor ({@link DrakeStats#tierValue}).
 * <p>
 * DETier's constructor already calls these getters (to build the vanilla ToolMaterial), before a subclass has set any
 * field. So the subclasses keep no fields and only read static config; at that point the config isn't loaded and the
 * defaults are used. The ToolMaterial's own speed and damage aren't used by Draconic's tools (they set empty attributes
 * and work out mining speed themselves); its enchanting value stays Draconium's (12) and its "incorrect for drops" tag
 * stays Netherite's.
 */
abstract class DrakeTier extends DETier {
    DrakeTier() {
        super(TechLevel.DRACONIUM);
    }

    static final class Pickaxe extends DrakeTier {
        @Override
        public float getSpeed() {
            return (float) DrakeConfig.get(DrakeConfig.PICKAXE_MINING_SPEED);
        }

        @Override
        public float getAttackDamageBonus() {
            return (float) DrakeStats.tierValue(DrakeConfig.get(DrakeConfig.PICKAXE_ATTACK_DAMAGE), EquipCfg.pickaxeDamageMultiplier);
        }

        @Override
        public float getAttackSpeed() {
            return (float) DrakeStats.tierValue(DrakeConfig.get(DrakeConfig.PICKAXE_ATTACK_SPEED), EquipCfg.pickaxeSwingSpeedMultiplier);
        }
    }

    /** Mining speed (cobwebs and the like) stays Draconic's Draconium value. */
    static final class Sword extends DrakeTier {
        @Override
        public float getAttackDamageBonus() {
            return (float) DrakeStats.tierValue(DrakeConfig.get(DrakeConfig.SWORD_ATTACK_DAMAGE), EquipCfg.swordDamageMultiplier);
        }

        @Override
        public float getAttackSpeed() {
            return (float) DrakeStats.tierValue(DrakeConfig.get(DrakeConfig.SWORD_ATTACK_SPEED), EquipCfg.swordSwingSpeedMultiplier);
        }
    }
}
