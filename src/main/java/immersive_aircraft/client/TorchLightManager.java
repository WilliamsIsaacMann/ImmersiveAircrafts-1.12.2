package immersive_aircraft.client;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Client-side dynamic block light for aircraft carrying a vanilla torch in the
 * dedicated torch slot. Uses the same 1.12.2 technique as client dynamic-light
 * mods: {@link World#setLightFor(EnumSkyBlock, BlockPos, int)} writes the chunk
 * block-light nibble array and {@code notifyLightSet} schedules a render update,
 * so terrain, entities and the aircraft itself are genuinely lit by surrounding
 * block light without placing any blocks or changing server world state.
 *
 * <p>Only light values brighter than the real block light are overridden; the
 * original value of every touched voxel is saved and restored when the aircraft
 * moves away, loses its torch, or the world changes.</p>
 */
@SideOnly(Side.CLIENT)
public final class TorchLightManager {
    public static final int RADIUS = 4;
    public static final int CENTER_LIGHT = 14;
    public static final int FALLOFF_PER_BLOCK = 2;

    private static final TorchLightManager INSTANCE = new TorchLightManager();

    private final Map<BlockPos, Integer> originalLight = new HashMap<>();
    private final Map<BlockPos, Integer> appliedLight = new HashMap<>();
    private final Map<BlockPos, Integer> desiredLight = new HashMap<>();
    private World lastWorld;
    private long lastTick = -1L;

    private TorchLightManager() {
    }

    public static TorchLightManager instance() {
        return INSTANCE;
    }

    public void update(World world) {
        if (world == null || !world.isRemote) {
            return;
        }
        if (world != lastWorld) {
            clear();
            lastWorld = world;
        }
        long time = world.getTotalWorldTime();
        if (lastTick >= 0L && time == lastTick) {
            return;
        }
        lastTick = time;

        desiredLight.clear();
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof InventoryVehicleEntity && hasTorch((InventoryVehicleEntity) entity)) {
                collect((InventoryVehicleEntity) entity, world);
            }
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

    private static boolean hasTorch(InventoryVehicleEntity vehicle) {
        for (ItemStack stack : vehicle.getSlots(VehicleInventoryDescription.TORCH)) {
            if (stack != null && !stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void collect(InventoryVehicleEntity vehicle, World world) {
        BlockPos center = new BlockPos(vehicle.posX, vehicle.posY + 0.5, vehicle.posZ);
        int r = RADIUS;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    int sq = dx * dx + dy * dy + dz * dz;
                    if (sq > r * r) {
                        continue;
                    }
                    int distance = (int) Math.round(Math.sqrt(sq));
                    int light = Math.max(0, CENTER_LIGHT - FALLOFF_PER_BLOCK * distance);
                    if (light <= 0) {
                        continue;
                    }
                    BlockPos pos = center.add(dx, dy, dz);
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
        lastTick = -1L;
    }
}
