package immersive_aircraft.client;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.inventory.slots.SlotPredicates;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client-side dynamic block light for aircraft carrying a vanilla torch.
 * Uses the same 1.12.2 technique as client dynamic-light mods:
 * {@link World#setLightFor(EnumSkyBlock, BlockPos, int)} writes the chunk
 * block-light nibble array and {@code notifyLightSet} schedules a render update,
 * so terrain, entities and the aircraft itself are genuinely lit by surrounding
 * block light without placing any blocks or changing server world state.
 *
 * <p>The light centre tracks the aircraft's INTERPOLATED render position on every
 * frame with a wide 15 -> 1 gradual falloff (radius 8), rather than snapping to the
 * integer block the plane occupies. Original light values are saved and restored
 * whenever the light moves, the torch is removed, or the world changes.</p>
 */
@SideOnly(Side.CLIENT)
public final class TorchLightManager {
    public static final int RADIUS = 8;
    public static final int MAX_LIGHT = 15;
    /** Re-apply light when the interpolated centre moves at least this many blocks. */
    public static final double MOVE_THRESHOLD_SQ = 0.04;
    /** Refresh even while parked, in case vanilla chunk light updates overwrote our values. */
    public static final int REFRESH_FRAMES = 20;

    private static final TorchLightManager INSTANCE = new TorchLightManager();

    private final Map<BlockPos, Integer> originalLight = new HashMap<>();
    private final Map<BlockPos, Integer> appliedLight = new HashMap<>();
    private final Map<BlockPos, Integer> desiredLight = new HashMap<>();
    private final Map<Integer, double[]> appliedCenters = new HashMap<>();
    private final List<double[]> litCenters = new ArrayList<>();
    private World lastWorld;
    private int framesSinceApply;

    private TorchLightManager() {
    }

    public static TorchLightManager instance() {
        return INSTANCE;
    }

    public void update(World world, float partialTicks) {
        if (world == null || !world.isRemote) {
            return;
        }
        if (world != lastWorld) {
            clear();
            lastWorld = world;
        }

        litCenters.clear();
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof InventoryVehicleEntity && hasTorch((InventoryVehicleEntity) entity)) {
                double px = entity.prevPosX + (entity.posX - entity.prevPosX) * partialTicks;
                double py = entity.prevPosY + (entity.posY - entity.prevPosY) * partialTicks;
                double pz = entity.prevPosZ + (entity.posZ - entity.prevPosZ) * partialTicks;
                litCenters.add(new double[]{entity.getEntityId(), px, py + 0.5, pz});
            }
        }

        boolean dirty = litCenters.size() != appliedCenters.size();
        if (!dirty) {
            for (double[] center : litCenters) {
                double[] previous = appliedCenters.get((int) center[0]);
                if (previous == null || moved(previous, center)) {
                    dirty = true;
                    break;
                }
            }
        }
        framesSinceApply++;
        if (!dirty && framesSinceApply < REFRESH_FRAMES) {
            return;
        }
        framesSinceApply = 0;

        appliedCenters.clear();
        desiredLight.clear();
        for (double[] center : litCenters) {
            appliedCenters.put((int) center[0], new double[]{center[1], center[2], center[3]});
            collect(center[1], center[2], center[3], world);
        }

        // Restore every voxel that is no longer illuminated by any torch aircraft.
        Iterator<Map.Entry<BlockPos, Integer>> it = appliedLight.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> entry = it.next();
            BlockPos pos = entry.getKey();
            if (!desiredLight.containsKey(pos)) {
                Integer original = originalLight.remove(pos);
                if (original != null && world.isBlockLoaded(pos)) {
                    world.setLightFor(EnumSkyBlock.BLOCK, pos, original);
                }
                it.remove();
            }
        }

        for (Map.Entry<BlockPos, Integer> entry : desiredLight.entrySet()) {
            BlockPos pos = entry.getKey();
            int want = entry.getValue();
            int current = world.getLightFor(EnumSkyBlock.BLOCK, pos);
            boolean applied = appliedLight.containsKey(pos);
            if (current == want) {
                if (applied) {
                    appliedLight.put(pos, want);
                }
                continue;
            }
            if (!applied && current >= want) {
                // Real light is already at least as bright; never dim it.
                continue;
            }
            if (!applied) {
                originalLight.put(pos, current);
            }
            world.setLightFor(EnumSkyBlock.BLOCK, pos, want);
            appliedLight.put(pos, want);
        }
    }

    private static boolean moved(double[] previous, double[] now) {
        double dx = previous[0] - now[1];
        double dy = previous[1] - now[2];
        double dz = previous[2] - now[3];
        return dx * dx + dy * dy + dz * dz >= MOVE_THRESHOLD_SQ;
    }

    private static boolean hasTorch(InventoryVehicleEntity vehicle) {
        for (int i = 0; i < vehicle.getSizeInventory(); i++) {
            if (SlotPredicates.isTorch(vehicle.getStackInSlot(i))) {
                return true;
            }
        }
        return false;
    }

    private void collect(double cx, double cy, double cz, World world) {
        int r = RADIUS;
        int bx = net.minecraft.util.math.MathHelper.floor(cx);
        int by = net.minecraft.util.math.MathHelper.floor(cy);
        int bz = net.minecraft.util.math.MathHelper.floor(cz);
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    double dist = Math.sqrt((bx + dx + 0.5 - cx) * (bx + dx + 0.5 - cx)
                            + (by + dy + 0.5 - cy) * (by + dy + 0.5 - cy)
                            + (bz + dz + 0.5 - cz) * (bz + dz + 0.5 - cz));
                    if (dist > r) {
                        continue;
                    }
                    int light = Math.max(1, (int) Math.round(MAX_LIGHT * (1.0 - dist / (r + 1.0))));
                    BlockPos pos = new BlockPos(bx + dx, by + dy, bz + dz);
                    if (!world.isBlockLoaded(pos)) {
                        continue;
                    }
                    Integer previous = desiredLight.get(pos);
                    if (previous == null || light > previous) {
                        desiredLight.put(pos, light);
                    }
                }
            }
        }
    }

    /** Restores all overridden block-light values, e.g. on logout or dimension change. */
    public void clear() {
        World world = lastWorld;
        if (world != null) {
            for (Map.Entry<BlockPos, Integer> entry : originalLight.entrySet()) {
                BlockPos pos = entry.getKey();
                if (world.isBlockLoaded(pos)) {
                    world.setLightFor(EnumSkyBlock.BLOCK, pos, entry.getValue());
                }
            }
        }
        originalLight.clear();
        appliedLight.clear();
        desiredLight.clear();
        appliedCenters.clear();
        framesSinceApply = 0;
    }
}
