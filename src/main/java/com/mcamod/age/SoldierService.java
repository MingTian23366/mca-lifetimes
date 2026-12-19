package com.mcamod.age;

import net.conczin.mca.entity.VillagerEntityMCA;
import net.conczin.mca.registry.ProfessionsMCA;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.VillagerProfession;

/** Server-side identity checks and the two ways a soldier stops being one. */
public final class SoldierService {

    private SoldierService() {
    }

    public static boolean isGuard(VillagerEntityMCA villager) {
        return villager.getProfession() == ProfessionsMCA.GUARD;
    }

    public static boolean isArcher(VillagerEntityMCA villager) {
        return villager.getProfession() == ProfessionsMCA.ARCHER;
    }

    public static boolean isSoldier(VillagerEntityMCA villager) {
        return isGuard(villager) || isArcher(villager);
    }

    public static int kills(VillagerEntityMCA villager) {
        return ((SoldierAccess) villager).mcaage$kills();
    }

    public static boolean veteran(VillagerEntityMCA villager) {
        return ((SoldierAccess) villager).mcaage$veteran();
    }

    /**
     * Rank that grants the attack and health bonus. Two conditions, not one: the villager must be
     * on the payroll right now <em>and</em> must have met a player. MCA staffs its own village
     * guards before anyone arrives, and a guard nobody has seen yet must not be quietly tougher
     * than vanilla; the moment the player walks into the village the man enlists like any recruit.
     *
     * <p>A retired hero keeps the title but not the muscle: only an active soldier swings harder.</p>
     */
    public static SoldierRank buffRank(VillagerEntityMCA villager) {
        return isSoldier(villager) && veteran(villager) ? SoldierRank.of(kills(villager)) : null;
    }

    /** Called after a successful recruitment so the villager keeps veteran status forever. */
    public static void markService(VillagerEntityMCA villager) {
        ((SoldierAccess) villager).mcaage$setVeteran(true);
        SoldierBuffs.update(villager);
    }

    /**
     * A village guard or archer joins the roster the first time a player meets him. MCA staffs its
     * villages on its own, so before that meeting the man carries no rank, no kill count and no
     * buff; the kills he made while nobody was watching are forgotten on purpose, and his record
     * starts at zero on the day the player walks into the village.
     */
    public static void discover(VillagerEntityMCA villager) {
        if (veteran(villager) || !isSoldier(villager)) {
            return;
        }
        ((SoldierAccess) villager).mcaage$setKills(0);
        markService(villager);
    }

    /**
     * Drops the guard/archer profession without locking the villager's future: MCA is free to
     * hand out any other job afterwards. Veterans may be recruited again until they turn 60.
     *
     * @return true when the villager actually left the job, so callers can tell the player
     */
    public static boolean retire(VillagerEntityMCA villager) {
        if (!isSoldier(villager) || !(villager.level() instanceof ServerLevel)) {
            return false;
        }
        if (((PrisonerAccess) villager).mcaage$isPrisoner()) {
            // A prisoner must not strip his rank through the 卸甲 button while serving a sentence.
            return false;
        }
        ((SoldierAccess) villager).mcaage$setVeteran(true);
        // MCA's setProfession already rebuilds the brain and drops patrol points, targets and
        // follow state left over from the job.
        villager.setProfession(BuiltInRegistries.VILLAGER_PROFESSION
                .getOrThrow(VillagerProfession.NONE).value());
        SoldierBuffs.update(villager);
        return true;
    }

    /** Age-driven retirement, skipped while the villager is locked up or already dying. */
    public static void tick(VillagerEntityMCA villager, double years) {
        if (!villager.isAlive() || villager.isRemoved()) {
            return;
        }
        SoldierBuffs.ensure(villager);
        if (years < SoldierRules.RETIRE_AGE || !isSoldier(villager)) {
            return;
        }
        if (((PrisonerAccess) villager).mcaage$isPrisoner()) {
            return;
        }
        // A villager whose death is already scheduled must die as a soldier; flipping the
        // profession here would strip the rank buffs and turn a battle death into a job change.
        LifespanAccess lifespan = (LifespanAccess) villager;
        if (lifespan.mcaage$dying() || lifespan.mcaage$deathAt() >= 0L) {
            return;
        }
        if (retire(villager)) {
            announceRetirement(villager);
        }
    }

    /**
     * A soldier who ages out deserves to be noticed. The action bar reaches every player close
     * enough to have seen him on duty; the speech bubble rides MCA's own chat range and its
     * "cannot speak" rule instead of duplicating them here.
     */
    private static void announceRetirement(VillagerEntityMCA villager) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        Component bar = Component.translatable("mcaage.soldier.auto_retired", villager.getName());
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(villager) <= 48.0 * 48.0) {
                player.connection.send(new ClientboundSetActionBarTextPacket(bar));
            }
        }
        int variant = 1 + level.getRandom().nextInt(2);
        villager.sendChatToAllAround(
                Component.translatable("mcaage.soldier.auto_retired.say." + variant));
    }

    /** Battle death: a soldier, or a veteran who has kills, cut down by hostile hands. */
    public static boolean battleDeath(VillagerEntityMCA villager, DamageSource source) {
        boolean fought = isSoldier(villager) || (veteran(villager) && kills(villager) > 0);
        return fought && hostileKill(villager, source);
    }

    /**
     * True when hostile hands dealt the killing blow, regardless of the victim's service record.
     * The damage source catches arrows and explosions; the recent attacker catches deaths whose
     * source lost its owner before {@code die} ran.
     */
    public static boolean hostileKill(VillagerEntityMCA villager, DamageSource source) {
        Entity direct = source == null ? null : source.getEntity();
        if (direct instanceof LivingEntity) {
            // A living killer is authoritative. A player finishing a wounded villager is a
            // murder, not a monster kill, even if a zombie hit the same villager moments ago.
            return isHostile(direct);
        }
        LivingEntity attacker = villager.getLastHurtByMob();
        if (!isHostile(attacker)) {
            return false;
        }
        // LastHurtByMob survives long after the fight; only a recent wound belongs to this death.
        int sinceHurt = villager.tickCount - villager.getLastHurtByMobTimestamp();
        return sinceHurt >= 0 && sinceHurt <= 100;
    }

    static boolean isHostile(Entity entity) {
        if (entity instanceof Enemy) {
            return true;
        }
        // A few modded monsters skip Enemy but still carry the monster category.
        return entity instanceof Mob mob && mob.getType().getCategory() == MobCategory.MONSTER;
    }
}
