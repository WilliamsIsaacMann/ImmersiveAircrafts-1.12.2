package immersive_aircraft;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import immersive_aircraft.backport.BackportMod;
import immersive_aircraft.config.Config;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.item.upgrade.VehicleStat;
import immersive_aircraft.item.upgrade.VehicleUpgrade;
import immersive_aircraft.item.upgrade.VehicleUpgradeRegistry;
import immersive_aircraft.network.MessageHandler;
import immersive_aircraft.network.s2c.AircraftDataMessage;
import immersive_aircraft.network.s2c.VehicleUpgradesMessage;
import immersive_aircraft.screen.VehicleScreenHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.IGuiHandler;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 1.12.2 Forge entrypoint: 1:1 registration and bootstrap sequence of upstream
 * CommonFabric / CommonNeoForge for the Biplane.
 */
@Mod(modid = Main.MOD_ID, name = "Immersive Aircraft (Biplane)", version = "1.7.0",
        acceptedMinecraftVersions = "[1.12.2]",
        dependencies = "required-after:Forge@[14.23.5.2847,)")
public final class ImmersiveAircraftMod implements IGuiHandler {
    public static final int GUI_VEHICLE = 1;

    @Mod.Instance(Main.MOD_ID)
    public static ImmersiveAircraftMod instance;

    @SidedProxy(clientSide = "immersive_aircraft.ClientMain", serverSide = "immersive_aircraft.ServerMain")
    public static ServerMain proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Main.MOD_LOADER = "forge";
        Config.getInstance();

        NetworkRegistry.INSTANCE.registerGuiHandler(this, this);
        BackportMod.preInit(event);

        AircraftStats.bootstrap();
        Sounds.bootstrap();
        Items.bootstrap();
        Entities.register(this);
        WeaponRegistry.registerEntities(2);

        MinecraftForge.EVENT_BUS.register(new CommonEvents());
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MessageHandler.registerMessages();
        loadUpgrades();

        BackportMod.init(event);
        proxy.init(event);
        // Preload after proxy.init(), since ClientMain.init() calls VehicleDataLoader.reload().
        VehicleDataLoader.get(Entities.BIPLANE);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        BackportMod.postInit(event);
        proxy.postInit(event);
    }

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == GUI_VEHICLE && world != null) {
            Entity entity = world.getEntityByID(x);
            if (entity instanceof InventoryVehicleEntity) {
                return new VehicleScreenHandler(player, (InventoryVehicleEntity) entity);
            }
            return null;
        }
        return BackportMod.getServerGuiElement(id, player, world, x, y, z);
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == GUI_VEHICLE) {
            return proxy.getClientGuiElement(id, player, world, x, y, z);
        }
        return BackportMod.getClientGuiElement(id, player, world, x, y, z);
    }

    /** Loads data/immersive_aircraft/aircraft_upgrades/*.json, equivalent to upstream UpgradeDataLoader. */
    public static void loadUpgrades() {
        VehicleUpgradeRegistry.INSTANCE.reset();

        String folder = "/data/" + Main.MOD_ID + "/aircraft_upgrades/";
        List<String> names = new ArrayList<>();
        try (InputStream directory = ImmersiveAircraftMod.class.getResourceAsStream(folder)) {
            if (directory != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(directory, StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.endsWith(".json")) {
                        names.add(line.substring(0, line.length() - ".json".length()));
                    }
                }
            }
        } catch (IOException e) {
            Main.LOGGER.warn("Could not list aircraft upgrades: {}", e.getMessage());
        }

        for (String name : names) {
            ResourceLocation id = new ResourceLocation(Main.MOD_ID, name);
            try (InputStream stream = ImmersiveAircraftMod.class.getResourceAsStream(folder + name + ".json")) {
                if (stream == null) {
                    continue;
                }
                JsonObject json = new JsonParser()
                        .parse(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                Item item = ForgeRegistries.ITEMS.getValue(id);
                if (item == null) {
                    Main.LOGGER.error("There is no item {} to make it an upgrade!", id);
                    continue;
                }
                VehicleUpgrade upgrade = new VehicleUpgrade();
                for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                    VehicleStat stat = VehicleStat.STATS.get(entry.getKey());
                    if (stat != null) {
                        upgrade.set(stat, entry.getValue().getAsFloat());
                    }
                }
                VehicleUpgradeRegistry.INSTANCE.setUpgrade(item, upgrade);
            } catch (Exception e) {
                Main.LOGGER.error("Parsing error on aircraft upgrade {}: {}", id, e.getMessage());
            }
        }
    }

    /** Mirrors upstream SYNC_DATA_PACK_CONTENTS on player join. */
    public static final class CommonEvents {
        @SubscribeEvent
        public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
            EntityPlayer player = event.player;
            if (player instanceof EntityPlayerMP) {
                EntityPlayerMP mp = (EntityPlayerMP) player;
                VehicleDataLoader.get(Entities.BIPLANE);
                immersive_aircraft.cobalt.network.NetworkHandler
                        .sendToPlayer(new VehicleUpgradesMessage(), mp);
                immersive_aircraft.cobalt.network.NetworkHandler
                        .sendToPlayer(new AircraftDataMessage(), mp);
            }
        }
    }
}
