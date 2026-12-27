package immersive_aircraft.combat;

import immersive_aircraft.WeaponRegistry;
import immersive_aircraft.entity.bullet.BulletEntity;
import immersive_aircraft.screen.VehicleScreenHandler;
import immersive_aircraft.util.Rect2iCommon;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.12.2 port of the shared damage/impact helpers of upstream combat/CombatUtils.java,
 * excluding the JEICCombat / REICombat third-party integrations.
 */
public final class CombatUtils {
    private CombatUtils() {
    }

    /** Convenience entry point delegating to WeaponRegistry's entity registration. */
    public static void registerEntities(int startId) {
        WeaponRegistry.registerEntities(startId);
    }

    /** Matches upstream AbstractHurtingProjectile#canHitEntity on 1.12.2. */
    public static boolean canHitEntity(Entity projectile, Entity target) {
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        if (target instanceof EntityLivingBase && ((EntityLivingBase) target).isSpectator()) {
            return false;
        }
        boolean pickable = target instanceof immersive_aircraft.entity.VehicleEntity
                ? ((immersive_aircraft.entity.VehicleEntity) target).isPickable()
                : target.canBeCollidedWith();
        if (!pickable) {
            return false;
        }
        Entity owner = projectile instanceof BulletEntity ? ((BulletEntity) projectile).getOwner() : null;
        return owner == null || !owner.isRidingOrBeingRiddenBy(target);
    }

    public static DamageSource hurtSource(Entity projectile, Entity owner) {
        return DamageSource.causeThrownDamage(projectile,
                owner instanceof EntityLivingBase ? (EntityLivingBase) owner : null);
    }

    public static void applyImpact(Entity target, Entity projectile, Entity owner, float damage) {
        if (canHitEntity(projectile, target)) {
            target.attackEntityFrom(hurtSource(projectile, owner), damage);
        }
    }

    /** Screen-space exclusion rectangles for container overlays (upstream getAreas). */
    public static List<Rect2iCommon> getAreas(GuiContainer containerScreen) {
        List<Rect2iCommon> areas = new ArrayList<>();
        if (!(containerScreen.inventorySlots instanceof VehicleScreenHandler)) {
            return areas;
        }
        VehicleScreenHandler handler = (VehicleScreenHandler) containerScreen.inventorySlots;
        int x = containerScreen.getGuiLeft();
        int y = containerScreen.getGuiTop();
        for (Rect2iCommon r : handler.getVehicle().getInventoryDescription().getRectangles()) {
            areas.add(new Rect2iCommon(x + r.getX(), y + r.getY(), r.getWidth(), r.getHeight()));
        }
        return areas;
    }

}
