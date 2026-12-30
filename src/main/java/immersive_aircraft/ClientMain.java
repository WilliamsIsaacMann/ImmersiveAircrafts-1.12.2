package immersive_aircraft;

import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.client.OverlayRenderer;
import immersive_aircraft.client.gui.GuiVehicle;
import immersive_aircraft.client.hud.HudCanvas;
import immersive_aircraft.client.render.entity.renderer.BiplaneEntityRenderer;
import immersive_aircraft.client.render.entity.renderer.IAPlayerRenderer;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.network.ClientMessageHandler;
import immersive_aircraft.resources.BBModelLoader;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.screen.VehicleScreenHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.util.Map;

/** 1.12.2 client proxy and platform hooks (port of upstream ClientMain.java). */
public class ClientMain extends ServerMain {
    private static final Logger LOGGER = LogManager.getLogger("immersive_aircraft");
    private static int activeTicks;
    private static boolean isZooming;
    private static boolean isInVehicle;
    private static Integer lastPerspective;
    private static long lastTime;
    private static float lastFov = 70.0f;

    public static final ClientEvents EVENTS = new ClientEvents();

    public static float getFov() {
        return lastFov;
    }

    /** Mirrors upstream ClientMain.postLoad(). */
    public static void postLoad() {
        ClientMessageHandler.init();
        Main.cameraGetter = ActiveRenderInfo::getCameraPosition;
        Main.firstPersonGetter = () -> Minecraft.getMinecraft().gameSettings.thirdPersonView == 0;
        Main.debouncingGetter = KeyBindings::debounce;
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        for (net.minecraft.client.settings.KeyBinding binding : KeyBindings.list) {
            ClientRegistry.registerKeyBinding(binding);
        }
        BBModelLoader.load();
        RenderingRegistry.registerEntityRenderingHandler(BiplaneEntity.class,
                renderManager -> new BiplaneEntityRenderer<BiplaneEntity>(renderManager));
        MinecraftForge.EVENT_BUS.register(EVENTS);
        postLoad();
    }

    @Override
    public void init(FMLInitializationEvent event) {
        // 1.12.2 Forge creates Minecraft.renderManager AFTER FMLPreInitializationEvent
        // (beginMinecraftLoading runs before startGame constructs RenderManager), so the
        // player renderer must be swapped in here, during FMLInitializationEvent.
        registerPlayerRenderer();
        VehicleDataLoader.get(Entities.BIPLANE);
    }

    /**
     * Replaces the vanilla default/slim RenderPlayer entries in RenderManager.skinMap
     * with IAPlayerRenderer, which adds the upstream seated/crouching posture and
     * vehicle tilt to the player model (1.12.2 has no mixin/rendering hooks for this).
     *
     * <p>1.12.2 {@code RenderManager.getSkinMap()} returns
     * {@code Collections.unmodifiableMap(skinMap)}, so calling {@code put()} on it throws
     * {@link UnsupportedOperationException} at mod init. The real mutable map lives in the
     * private field {@code skinMap} (SRG {@code field_178636_l}), which
     * {@code RenderManager.getEntityRenderObject} reads directly. We fetch it through
     * Forge's {@code ObfuscationReflectionHelper} (remaps the SRG name to the runtime name)
     * with {@code ReflectionHelper.findField} trying both raw names as a fallback.</p>
     */
    private static void registerPlayerRenderer() {
        Minecraft minecraft = Minecraft.getMinecraft();
        RenderManager renderManager = minecraft == null ? null : minecraft.getRenderManager();
        if (renderManager == null) {
            return;
        }
        try {
            Field field;
            try {
                field = ObfuscationReflectionHelper.findField(RenderManager.class, "field_178636_l");
            } catch (Throwable remapFailure) {
                field = ReflectionHelper.findField(RenderManager.class, "skinMap", "field_178636_l");
            }
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            Map<String, RenderPlayer> skins = (Map<String, RenderPlayer>) field.get(renderManager);
            if (skins == null) {
                LOGGER.warn("[immersive_aircraft] RenderManager.skinMap is null; player posture renderer not installed");
                return;
            }
            if (skins.containsKey("default")) {
                skins.put("default", new IAPlayerRenderer(renderManager, false));
            }
            if (skins.containsKey("slim")) {
                skins.put("slim", new IAPlayerRenderer(renderManager, true));
            }
            LOGGER.info("[immersive_aircraft] installed seated/tilt player renderer into RenderManager.skinMap");
        } catch (Throwable t) {
            LOGGER.error("[immersive_aircraft] failed to install player posture renderer", t);
        }
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        if (id == ImmersiveAircraftMod.GUI_VEHICLE && world != null) {
            Entity entity = world.getEntityByID(x);
            if (entity instanceof InventoryVehicleEntity) {
                return new GuiVehicle(new VehicleScreenHandler(player, (InventoryVehicleEntity) entity),
                        player.inventory);
            }
        }
        return super.getClientGuiElement(id, player, world, x, y, z);
    }

    /** Port of upstream ClientMain.tick() and the client-side mixins' camera/FOV hooks. */
    public static final class ClientEvents {
        @SubscribeEvent
        public void onClientTick(TickEvent.ClientTickEvent event) {
            if (event.phase != TickEvent.Phase.START) {
                return;
            }
            Minecraft client = Minecraft.getMinecraft();
            Main.frameTime = 1.0f;

            AircraftInput.init();
            KeyBindings.update();
            MouseFlight.tick();

            EntityPlayerSP player = client.player;
            boolean inVehicle = player != null && player.getLowestRidingEntity() instanceof VehicleEntity;
            if (client.currentScreen != null || !inVehicle) {
                KeyBindings.consumeClick(KeyBindings.boost);
                KeyBindings.consumeClick(KeyBindings.dismount);
            }

            if (client.world == null || client.world.getTotalWorldTime() == lastTime) {
                return;
            }
            lastTime = client.world.getTotalWorldTime();

            // Toggle view when entering a vehicle
            if (Config.getInstance().separateCamera) {
                if (inVehicle != isInVehicle) {
                    if (lastPerspective == null) {
                        lastPerspective = Config.getInstance().useThirdPersonByDefault ? 1 : 0;
                    }
                    isInVehicle = inVehicle;
                    int perspective = client.gameSettings.thirdPersonView;
                    client.gameSettings.thirdPersonView = lastPerspective;
                    lastPerspective = perspective;
                }
            }

            boolean scoping = player != null
                    && player.getRidingEntity() instanceof InventoryVehicleEntity
                    && ((InventoryVehicleEntity) player.getRidingEntity()).isScoping(player);
            if (scoping != isZooming) {
                isZooming = scoping;
                if (isZooming) {
                    if (lastPerspective == null) {
                        lastPerspective = client.gameSettings.thirdPersonView;
                    }
                    client.gameSettings.thirdPersonView = 0;
                } else if (lastPerspective != null) {
                    client.gameSettings.thirdPersonView = lastPerspective;
                    lastPerspective = null;
                }
            }

            if (player != null && player.getRidingEntity() instanceof InventoryVehicleEntity) {
                activeTicks++;
                if (activeTicks > 20
                        && AircraftInput.strength(KeyBindings.use) > 0.5f
                        && player.getHeldItemMainhand().isEmpty()) {
                    ((InventoryVehicleEntity) player.getRidingEntity()).clientFireWeapons(player);
                }
            } else {
                activeTicks = 0;
            }
        }

        @SubscribeEvent
        public void onRenderTick(TickEvent.RenderTickEvent event) {
            Main.frameTime = event.renderTickTime;
        }

        @SubscribeEvent
        public void onCameraSetup(EntityViewRenderEvent.CameraSetup event) {
            float partialTicks = (float) event.getRenderPartialTicks();
            Entity viewed = event.getEntity();
            Entity root = viewed.getLowestRidingEntity();
            if (!(root instanceof VehicleEntity)) {
                return;
            }
            VehicleEntity vehicle = (VehicleEntity) root;
            boolean thirdPerson = Minecraft.getMinecraft().gameSettings.thirdPersonView != 0;
            if (thirdPerson && viewed instanceof EntityPlayer
                    && MouseFlight.isEnabled(vehicle)) {
                event.setPitch(event.getPitch() + MouseFlight.getCameraPitchOffset());
            } else if (!thirdPerson && vehicle.adaptPlayerRotation) {
                if (viewed instanceof EntityPlayer && MouseFlight.isEnabled(vehicle)) {
                    event.setPitch(event.getPitch() + MouseFlight.getCameraPitchOffset());
                } else {
                    // Upstream CameraMixin: camera yaw stays the player's look yaw (which follows
                    // the vehicle via copyEntityData), pitch adds the vehicle's pitch, roll follows
                    // the vehicle. Do not replace the player's own look pitch/yaw.
                    event.setPitch(event.getPitch() + vehicle.getViewXRot(partialTicks));
                    event.setRoll(-vehicle.getRoll(partialTicks));
                }
            }
        }

        @SubscribeEvent
        public void onFovModifier(EntityViewRenderEvent.FOVModifier event) {
            float fov = event.getFOV();
            Entity viewed = event.getEntity();
            Entity root = viewed.getLowestRidingEntity();
            if (root instanceof InventoryVehicleEntity
                    && ((InventoryVehicleEntity) root).isScoping(viewed instanceof EntityPlayer ? (EntityPlayer) viewed : null)) {
                // Upstream AbstractClientPlayerMixin returns 0.05f for getFieldOfViewModifier(),
                // a multiplier on the base FOV (70 * 0.05 = 3.5 degrees on 1.21.1).
                // 1.12.2's FOVModifier event carries absolute degrees, so apply the same
                // multiplier to the configured FOV, overriding other modifiers.
                fov = Minecraft.getMinecraft().gameSettings.fovSetting * 0.05f;
            }
            lastFov = fov;
            event.setFOV(fov);
        }

        @SubscribeEvent
        public void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
            EntityPlayer player = event.getEntityPlayer();
            if (player == Minecraft.getMinecraft().player
                    && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0
                    && player.getLowestRidingEntity() instanceof VehicleEntity) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public void onOverlayPre(RenderGameOverlayEvent.Pre event) {
            if (event.getType() != RenderGameOverlayEvent.ElementType.HEALTH) {
                return;
            }
            Minecraft client = Minecraft.getMinecraft();
            if (client.player != null && client.player.getLowestRidingEntity() instanceof VehicleEntity) {
                event.setCanceled(true);
                HudCanvas canvas = new HudCanvas(client, event.getResolution().getScaledWidth(),
                        event.getResolution().getScaledHeight());
                OverlayRenderer.renderVehicleHealth(canvas, 39);
            }
        }

        @SubscribeEvent
        public void onOverlayPost(RenderGameOverlayEvent.Post event) {
            if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
                return;
            }
            Minecraft client = Minecraft.getMinecraft();
            HudCanvas canvas = new HudCanvas(client, event.getResolution().getScaledWidth(),
                    event.getResolution().getScaledHeight());
            OverlayRenderer.renderOverlay(canvas, event.getPartialTicks(), 39, event.getPartialTicks());
            OverlayRenderer.renderEngineGauge(canvas, event.getPartialTicks());
        }
    }
}
