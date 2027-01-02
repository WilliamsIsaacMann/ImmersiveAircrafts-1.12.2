package immersive_aircraft;

import immersive_aircraft.client.AircraftInput;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.client.MouseFlight;
import immersive_aircraft.client.OverlayRenderer;
import immersive_aircraft.client.TorchLightManager;
import immersive_aircraft.client.gui.GuiVehicle;
import immersive_aircraft.client.hud.HudCanvas;
import immersive_aircraft.client.render.entity.renderer.BiplaneEntityRenderer;
import immersive_aircraft.client.render.entity.renderer.IAPlayerRenderer;
import immersive_aircraft.client.render.entity.renderer.bullet.BulletEntityRenderer;
import immersive_aircraft.client.render.entity.renderer.bullet.TinyTNTRenderer;
import immersive_aircraft.config.Config;
import immersive_aircraft.cbc.CbcExplosionClient;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.core.VehicleCoreHooks;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.bullet.BulletEntity;
import immersive_aircraft.entity.bullet.TinyTNT;
import immersive_aircraft.item.DescriptionItem;
import immersive_aircraft.item.ItemTooltips;
import immersive_aircraft.util.FlowingText;
import immersive_aircraft.network.ClientMessageHandler;
import immersive_aircraft.network.c2s.OpenVehicleInventoryMessage;
import immersive_aircraft.resources.BBModelLoader;
import immersive_aircraft.data.VehicleDataLoader;
import immersive_aircraft.screen.VehicleScreenHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.client.registry.RenderingRegistry;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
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
        registerItemModels();
        RenderingRegistry.registerEntityRenderingHandler(BiplaneEntity.class,
                renderManager -> new BiplaneEntityRenderer<BiplaneEntity>(renderManager));
        // Upstream registers BulletEntityRenderer and TinyTNTRenderer alongside the vehicle
        // renderers. Without them 1.12.2 falls back to the missing-texture placeholder for
        // BulletEntity and to the vanilla full-size RenderTNTPrimed for TinyTNT (which extends
        // EntityTNTPrimed; RenderManager walks superclasses when resolving the renderer).
        RenderingRegistry.registerEntityRenderingHandler(BulletEntity.class,
                renderManager -> new BulletEntityRenderer<BulletEntity>(renderManager));
        RenderingRegistry.registerEntityRenderingHandler(TinyTNT.class,
                renderManager -> new TinyTNTRenderer(renderManager));
        // Verbatim Create Big Cannons / Create TNT crash explosion visuals (client only).
        CbcExplosionClient.register();
        MinecraftForge.EVENT_BUS.register(EVENTS);
        postLoad();
    }

    /**
     * Registers the vanilla {@code "inventory"} item model variant for every item in the
     * {@code immersive_aircraft} namespace (the 21 plain items, the 8 backport items and the
     * 9 backport ItemBlocks).
     *
     * <p>Forge 1.12.2 does NOT put a mod item into the ItemModelMesher on its own:
     * {@code ModelLoader.loadItemModels()} bakes {@code models/item/<registryname>.json} into the
     * ModelManager under {@code <name>#inventory}, but {@code ItemModelMesher.getItemModel}
     * only asks {@code ItemModelMesherForge}, which is populated exclusively from
     * {@code ModelLoader.setCustomModelResourceLocation} / {@code setCustomMeshDefinition}
     * (see {@code ModelLoader.onRegisterItems}, called from {@code RenderItem.registerItems}).
     * Without this call every mod item falls through to {@code ModelManager.getMissingModel()}
     * and renders with no texture (the "items still textureless" report).</p>
     *
     * <p>Called from preInit (the client proxy runs last in the mod's preInit, so all items are
     * already registered) and long before {@code RenderItem} is created in
     * {@code Minecraft.startGame()}.</p>
     */
    private static int registerItemModels() {
        int count = 0;
        for (Item item : ForgeRegistries.ITEMS) {
            ResourceLocation name = item.getRegistryName();
            if (name != null && Main.MOD_ID.equals(name.getNamespace())) {
                ModelLoader.setCustomModelResourceLocation(item, 0,
                        new ModelResourceLocation(name, "inventory"));
                count++;
            }
        }
        LOGGER.info("[immersive_aircraft] registered {} item models (ModelLoader.setCustomModelResourceLocation, inventory variant)", count);
        return count;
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
        /** Last vehicle entity the local player was riding, for the on-mount hook. */
        private Entity lastMountedVehicle;
        /** Vertical crosshair shift applied in Pre(CROSSHAIRS), undone in Post(CROSSHAIRS). */
        private int crosshairShiftY;

        /**
         * Upstream ClientPlayNetworkHandlerMixin.handleSetEntityPassengersPacket: when the
         * local player starts riding a vehicle, snap their rotation to the vehicle's yaw and
         * show the "mount.onboard" action bar hint (plus the seat controls hint when the
         * vehicle has more than one seat).
         */
        private void handleMountChange(Minecraft client, EntityPlayerSP player) {
            Entity vehicle = player == null ? null : player.getRidingEntity();
            if (vehicle == lastMountedVehicle) {
                return;
            }
            boolean wasVehicle = lastMountedVehicle instanceof VehicleEntity;
            lastMountedVehicle = vehicle;
            if (wasVehicle && !(vehicle instanceof VehicleEntity)) {
                // Exiting while Shift is still held (throttle-down key) must NOT instantly
                // become sneak: sneak-right-click opens the Vehicle Inventory, which made
                // "right-click to sit back in" show the inventory instead. Hide sneak until
                // the physical sneak key is released (cleared below on movementInput.sneak=false).
                boolean held = player != null && player.movementInput != null && player.movementInput.sneak;
                VehicleCoreHooks.setSuppressSneakAfterVehicleDismount(held);
            }
            if (player == null || !(vehicle instanceof VehicleEntity)) {
                return;
            }
            player.prevRotationYaw = vehicle.rotationYaw;
            player.rotationYaw = vehicle.rotationYaw;
            player.rotationYawHead = vehicle.rotationYaw;

            ITextComponent message = new TextComponentTranslation("mount.onboard",
                    KeyBindings.dismount.getDisplayName());
            if (((VehicleEntity) vehicle).getPassengerSpace() > 1) {
                message = new TextComponentString(message.getFormattedText() + " - "
                        + new TextComponentTranslation("immersive_aircraft.seat_controls").getFormattedText());
            }
            client.ingameGUI.setOverlayMessage(message, false);
        }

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
            handleMountChange(client, player);
            if (player == null || player.movementInput == null || !player.movementInput.sneak) {
                // Sneak key released (or left the world): allow normal sneaking again.
                VehicleCoreHooks.setSuppressSneakAfterVehicleDismount(false);
            }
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
            Minecraft client = Minecraft.getMinecraft();
            if (client.world != null) {
                TorchLightManager.instance().update(client.world, event.renderTickTime);
            }
        }

        @SubscribeEvent
        public void onCameraSetup(EntityViewRenderEvent.CameraSetup event) {
            Minecraft client = Minecraft.getMinecraft();
            // Attitude/perspective coupling is strictly FIRST PERSON. Third-person and
            // front-view cameras show the aircraft from outside and must keep the vanilla
            // orientation so the pilot sees the plane's actual tilt relative to the world.
            if (client.gameSettings.thirdPersonView != 0 || !Main.firstPersonGetter.isFirstPerson()) {
                return;
            }
            float partialTicks = (float) event.getRenderPartialTicks();
            Entity viewed = event.getEntity();
            Entity root = viewed.getLowestRidingEntity();
            if (!(root instanceof VehicleEntity) || !(viewed instanceof EntityPlayer)) {
                return;
            }
            VehicleEntity vehicle = (VehicleEntity) root;
            if (!vehicle.adaptPlayerRotation) {
                return;
            }
            // Upstream RotationalManager.getCamera applies ZP(+vehicle roll), XP(vehicle
            // pitch), XP(operator pitch), YP(operator yaw + 180). In 1.12.2 Forge's
            // CameraSetup the camera rotates roll(Z), pitch(X), yaw(Y), so adding the
            // FULL interpolated vehicle pitch and POSITIVE vehicle roll to the player's
            // current look angle makes first-person view match even very large tilts with
            // no clamp and no MouseFlight offset that could saturate at +/-90 degrees.
            event.setPitch(event.getPitch() + vehicle.getViewXRot(partialTicks));
            event.setRoll(event.getRoll() + vehicle.getRoll(partialTicks));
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

        /**
         * Upstream ClientPlayerInteractionManagerMixin.isServerControlledInventory: pressing
         * the inventory key (E) while riding an InventoryVehicleEntity opens the vehicle's
         * inventory instead of the player's. 1.12.2 opens GuiInventory directly from
         * Minecraft.processKeyBinds, so intercept the screen open and request the vehicle
         * container from the server (OpenVehicleInventoryMessage, id 13).
         */
        @SubscribeEvent
        public void onGuiOpen(GuiOpenEvent event) {
            if (!(event.getGui() instanceof GuiInventory)) {
                return;
            }
            EntityPlayerSP player = Minecraft.getMinecraft().player;
            if (player != null && player.getRidingEntity() instanceof InventoryVehicleEntity) {
                event.setCanceled(true);
                NetworkHandler.sendToServer(new OpenVehicleInventoryMessage());
            }
        }

        @SubscribeEvent
        public void onOverlayPre(RenderGameOverlayEvent.Pre event) {
            Minecraft client = Minecraft.getMinecraft();
            if (event.getType() == RenderGameOverlayEvent.ElementType.CROSSHAIRS) {
                // Upstream GuiMixin: while mouse flight is enabled, the crosshair is drawn in
                // every perspective and shifted to MouseFlight.CROSSHAIR_HEIGHT (0.33).
                if (MouseFlight.isEnabled() && client.player != null) {
                    int shift = (int) (event.getResolution().getScaledHeight()
                            * (MouseFlight.CROSSHAIR_HEIGHT - 0.5f));
                    if (client.gameSettings.thirdPersonView == 0) {
                        // Vanilla draws the crosshair; move the GUI matrix up for the draw
                        // and undo the translation in Post(CROSSHAIRS).
                        GlStateManager.translate(0.0f, shift, 0.0f);
                        crosshairShiftY = shift;
                    } else {
                        // Vanilla skips the crosshair in third person; draw it ourselves.
                        event.setCanceled(true);
                        MouseFlight.renderShiftedCrosshair(event.getResolution(), shift);
                    }
                }
                return;
            }
            if (event.getType() != RenderGameOverlayEvent.ElementType.HEALTH) {
                return;
            }
            if (client.player != null && client.player.getLowestRidingEntity() instanceof VehicleEntity) {
                // Upstream draws the vehicle health bar IN ADDITION to the player's own hearts.
                // Do NOT cancel HEALTH: cancelling it hid the player's red hearts completely.
                // Row 39 is the 1.12.2 mount-health row while riding: Forge hides the hunger bar
                // while riding, so the right side of the health row is free for the aircraft's own
                // icons.png bar (red player hearts on the left, aircraft health on the right).
                HudCanvas canvas = new HudCanvas(client, event.getResolution().getScaledWidth(),
                        event.getResolution().getScaledHeight());
                OverlayRenderer.renderVehicleHealth(canvas, 39);
            }
        }

        @SubscribeEvent
        public void onOverlayPost(RenderGameOverlayEvent.Post event) {
            if (event.getType() == RenderGameOverlayEvent.ElementType.CROSSHAIRS) {
                if (crosshairShiftY != 0) {
                    GlStateManager.translate(0.0f, -crosshairShiftY, 0.0f);
                    crosshairShiftY = 0;
                }
                return;
            }
            if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
                return;
            }
            Minecraft client = Minecraft.getMinecraft();
            HudCanvas canvas = new HudCanvas(client, event.getResolution().getScaledWidth(),
                    event.getResolution().getScaledHeight());
            OverlayRenderer.renderOverlay(canvas, event.getPartialTicks(), 39, event.getPartialTicks());
            OverlayRenderer.renderEngineGauge(canvas, event.getPartialTicks());
        }

        /**
         * Upstream DescriptionItem.addInformation applied to backported items and ItemBlocks,
         * which cannot extend DescriptionItem. DescriptionItem subclasses (all aircraft,
         * weapons, base parts and upgrades) handle their own tooltips in addInformation.
         */
        @SubscribeEvent
        public void onItemTooltip(ItemTooltipEvent event) {
            ItemStack stack = event.getItemStack();
            if (stack == null || stack.isEmpty()) {
                return;
            }
            Item item = stack.getItem();
            ResourceLocation id = item.getRegistryName();
            if (id == null || !Main.MOD_ID.equals(id.getNamespace())) {
                return;
            }
            if (item instanceof DescriptionItem) {
                return;
            }
            String key = ItemTooltips.descriptionKey(item);
            if (I18n.hasKey(key)) {
                ITextComponent text = new TextComponentTranslation(key).setStyle(ItemTooltips.GRAY_ITALIC);
                for (ITextComponent line : FlowingText.wrap(text, 180)) {
                    event.getToolTip().add(line.getFormattedText());
                }
            }
            ItemTooltips.appendUpgradeCategory(stack, event.getToolTip());
            ItemTooltips.appendUpgradeStats(stack, event.getToolTip());
        }
    }
}
