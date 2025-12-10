package dev.muon.reactivemusicadditions.mixin;

import circuitlord.reactivemusic.SongPicker;
import circuitlord.reactivemusic.SongpackEventType;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.muon.reactivemusicadditions.CombatMusicState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

@Mixin(value = SongPicker.class, remap = false)
public class SongPickerMixin {

    // TODO: CONFIG
    @Unique
    private static final long COMBAT_TIMEOUT_TICKS = 80;
    @Unique
    private static final double HORIZONTAL_DETECTION_RADIUS = 24;
    @Unique
    private static final double VERTICAL_DETECTION_RADIUS = 6;

    // TODO: Better in-combat state logic
    @Unique
    private static boolean rmAdditions$isInCombat(LocalPlayer player, Level world) {
        if (player == null || world == null) {
            return false;
        }

        // Check 1: Recently damaged by hostile
        if (CombatMusicState.lastPlayerDamagedByHostileTime > 0 && (world.getGameTime() - CombatMusicState.lastPlayerDamagedByHostileTime) < COMBAT_TIMEOUT_TICKS) {
            return true;
        }

        // Radius
        AABB combatCheckBox = new AABB(player.getX() - HORIZONTAL_DETECTION_RADIUS, player.getY() - VERTICAL_DETECTION_RADIUS, player.getZ() - HORIZONTAL_DETECTION_RADIUS,
                player.getX() + HORIZONTAL_DETECTION_RADIUS, player.getY() + VERTICAL_DETECTION_RADIUS, player.getZ() + HORIZONTAL_DETECTION_RADIUS);

        // Check 2: Being actively targeted by live monsters
        List<Monster> nearbyTargetingHostiles = world.getEntitiesOfClass(Monster.class, combatCheckBox,
                monster -> monster != null && monster.isAlive() && monster.canAttack(player, TargetingConditions.forCombat().range(HORIZONTAL_DETECTION_RADIUS)));

        if (!nearbyTargetingHostiles.isEmpty()){
            return true;
        }

        // Check 3: Player's most recent hurt source is a nearby monster, even if not actively targeted
        List<Monster> nearbyHostiles = world.getEntitiesOfClass(Monster.class, combatCheckBox,
                monster -> monster != null && monster.isAlive());

        Entity lastAttacker = player.getLastDamageSource() != null ? player.getLastDamageSource().getDirectEntity() : null;
        if (lastAttacker instanceof Monster && nearbyHostiles.contains(lastAttacker)) {
            return true;
        }

        return false;
    }

    /**
     * Inject after the original NEARBY_MOBS check and overwrite its result
     * with our more specific combat logic.
     */
    @Inject(
            method = "tickEventMap()V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Gui;getBossOverlay()Lnet/minecraft/client/gui/components/BossHealthOverlay;",
                    shift = At.Shift.BEFORE,
                    remap = true
            ),
            remap = false
    )
    private static void overwriteNearbyMobsCheck(CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level world = mc.level;
        if (player == null || world == null) {
            return;
        }

        boolean isInCombat = rmAdditions$isInCombat(player, world);
        SongPicker.songpackEventMap.put(SongpackEventType.NEARBY_MOBS, isInCombat);
    }
}