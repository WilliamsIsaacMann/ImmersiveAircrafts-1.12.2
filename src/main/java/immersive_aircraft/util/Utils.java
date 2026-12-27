package immersive_aircraft.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import immersive_aircraft.config.Config;
import immersive_aircraft.util.math.Axis;
import immersive_aircraft.util.math.Vector3f;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Map;

/**
 * 1.12.2 port of upstream Utils.java.
 * Modern registries/tags/fluids do not exist on 1.12.2: item identifiers use
 * Item.getRegistryName(), vanilla fuel time uses TileEntityFurnace / GameRegistry,
 * and fluid fuel falls back to the config's fluidFuelList.
 */
public class Utils {
    public static double cosNoise(double time) {
        return cosNoise(time, 5);
    }

    public static double cosNoise(double time, int layers) {
        double value = 0.0f;
        for (int i = 0; i < layers; i++) {
            value += Math.cos(time);
            time *= 1.3;
        }
        return value;
    }

    public static int getFuelTime(ItemStack fuel) {
        if (fuel == null || fuel.isEmpty()) {
            return 0;
        }
        int time = getItemFuelTime(fuel);
        return time > 0 ? time : 0;
    }

    public static int getItemFuelTime(ItemStack fuel) {
        if (fuel == null || fuel.isEmpty()) {
            return 0;
        }

        // Custom fuel
        Map<String, Integer> fuelList = Config.getInstance().fuelList;
        String identifier = fuel.getItem().getRegistryName().toString();
        if (fuelList.containsKey(identifier)) {
            return fuelList.get(identifier);
        }

        // Vanilla fuel (and Forge IFuelHandler registrations)
        if (Config.getInstance().acceptVanillaFuel) {
            int fuelTime = GameRegistry.getFuelValue(fuel);
            if (fuelTime <= 0) {
                fuelTime = TileEntityFurnace.getItemBurnTime(fuel);
            }
            if (fuelTime > 0) {
                return fuelTime;
            }
        }

        return 0;
    }

    /** 1.12.2 has no fluid fuel registry; config-driven fluid IDs are supported for parity. */
    public static int getFluidFuelTime(String fluidIdentifier) {
        Map<String, Integer> fuels = Config.getInstance().fluidFuelList;
        if (fluidIdentifier == null) {
            return 0;
        }
        if (fuels.containsKey(fluidIdentifier)) {
            return fuels.get(fluidIdentifier);
        }
        for (Map.Entry<String, Integer> entry : fuels.entrySet()) {
            if (entry.getKey().startsWith("#") && entry.getKey().substring(1).equals(fluidIdentifier)) {
                return entry.getValue();
            }
        }
        return 0;
    }

    public static boolean getBooleanElement(JsonObject object, String member, boolean defaultValue) {
        JsonElement element = object.getAsJsonPrimitive(member);
        if (element == null) {
            return defaultValue;
        }
        return element.getAsBoolean();
    }

    public static boolean isNull(JsonObject object, String member) {
        return object.has(member) && object.get(member).isJsonNull();
    }

    public static int getIntElement(JsonObject object, String member) {
        return getIntElement(object, member, 0);
    }

    public static int getIntElement(JsonObject object, String member, int defaultValue) {
        JsonElement element = object.getAsJsonPrimitive(member);
        if (element == null) {
            return defaultValue;
        }
        if (element instanceof JsonPrimitive && ((JsonPrimitive) element).isNumber()) {
            return element.getAsInt();
        }
        return defaultValue;
    }

    public static float getFloatElement(JsonObject object, String member) {
        return getFloatElement(object, member, 0);
    }

    public static float getFloatElement(JsonObject object, String member, float defaultValue) {
        JsonElement element = object.getAsJsonPrimitive(member);
        if (element == null) {
            return defaultValue;
        }
        return element.getAsFloat();
    }

    public static Vector3f parseVector(JsonObject element, String member) {
        JsonArray array = element.getAsJsonArray(member);
        if (array == null) {
            return new Vector3f();
        }
        return new Vector3f(
                array.get(0).getAsFloat(),
                array.get(1).getAsFloat(),
                array.get(2).getAsFloat()
        );
    }

    /** JOML rotationZYX(roll, yaw, pitch); angles in radians, as in upstream. */
    public static Axis.Rotation fromXYZ(float pitch, float yaw, float roll) {
        return Axis.Rotation.fromXYZ(pitch, yaw, roll);
    }

    public static Axis.Rotation fromXYZ(Vector3f rotation) {
        return fromXYZ(rotation.x, rotation.y, rotation.z);
    }
}
