package immersive_aircraft;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression guards for the round-23 fixes (user report: "many features, particles,
 * inventory, item render, is all wrong"):
 *
 * <ol>
 *   <li>Vehicle GUI frame tiles were drawn 1:1 instead of stretched (garbled bevel frame) and
 *       {@code HudCanvas.blit} left blending disabled (opaque slot overlays, broken slot item
 *       rendering).</li>
 *   <li>BulletEntity and TinyTNT had no renderers (placeholder bullet, full-size vanilla TNT).</li>
 *   <li>Holding Shift (throttle/down) dismounted the pilot via vanilla EntityPlayer.updateRidden.</li>
 *   <li>The repair sparkle particle used vanilla smoke instead of the COMPOSTER equivalent.</li>
 *   <li>Weapon renderers were fed world-seconds instead of tickDelta (rotary cannon/telescope
 *       jitter) and also wrote animation variables from tick().</li>
 *   <li>The inventory key (E) while riding opened the player inventory instead of the vehicle's.</li>
 *   <li>Mounting did not snap the player's yaw to the vehicle or show the mount.onboard hint.</li>
 *   <li>Mining while riding was not 5x faster and mouse flight did not render the shifted
 *       crosshair.</li>
 * </ol>
 */
public class Round23ParityTest {
    private static final String ROOT = "src/main/java/immersive_aircraft/";

    private static String source(String relativePath) throws IOException {
        Path path = Paths.get(ROOT + relativePath);
        assertTrue(Files.exists(path), "missing source file: " + path);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private static String stripComments(String source) {
        String noBlock = source.replaceAll("(?s)/\\*.*?\\*/", "");
        return noBlock.replaceAll("(?m)//.*$", "");
    }

    private static String methodBody(String source, String signature) {
        int start = source.indexOf(signature);
        assertTrue(start >= 0, "method not found: " + signature);
        int open = source.indexOf('{', start);
        int depth = 0;
        for (int i = open; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return source.substring(open + 1, i);
            }
        }
        throw new AssertionError("unbalanced braces for " + signature);
    }

    // --------------------------------------------------------- HUD / inventory frame

    @Test
    public void guiRectangleStretchesItsTilesAndHudCanvasRestoresBlend() throws Exception {
        String gui = stripComments(source("client/gui/GuiVehicle.java"));
        String rectangle = methodBody(gui, "protected void drawRectangle(HudCanvas context, int x, int y, int w, int h)");
        // Upstream: 9-arg blit (1:1) for the four corners, 11-arg blit (stretched) for the
        // four edges and the centre.
        int stretched = count(rectangle, "blitStretched(");
        int oneToOne = count(rectangle, "drawImage(");
        assertTrue(stretched >= 5, "edges + centre must use the stretched blit, got " + stretched);
        assertTrue(oneToOne >= 4, "all four corners must stay 1:1 blits, got " + oneToOne);
        assertFalse(rectangle.contains("176 + 16, 0, w - 32"),
                "the old 1:1 edge blit with width = w - 32 sampled outside the sixteen-pixel tile");
        assertTrue(rectangle.contains("blitStretched(TEXTURE, x + 16, y, w - 32, 16, 176 + 16, 0, 16, 16, 512, 256)"),
                "top edge must stretch the 16x16 source tile from (192, 0)");
        assertTrue(rectangle.contains("blitStretched(TEXTURE, x + 16, y + 16, w - 32, h - 32, 176 + 16, 16, 16, 16, 512, 256)"),
                "centre must stretch the 16x16 tile at (192, 16)");

        String canvas = stripComments(source("client/hud/HudCanvas.java"));
        assertTrue(canvas.contains("public void blitStretched("), "HudCanvas needs the modern 11-arg stretched blit");
        String quad = methodBody(canvas, "private void drawTexturedQuad(");
        int enable = quad.indexOf("GlStateManager.enableBlend()");
        int draw = quad.indexOf("tessellator.draw()");
        assertTrue(enable >= 0 && enable < draw,
                "blending must be enabled BEFORE the quad is drawn (old code drew unblended)");
        assertTrue(quad.contains("boolean blendWasEnabled = GL11.glIsEnabled(GL11.GL_BLEND)"),
                "must record the incoming blend state");
        assertTrue(quad.contains("if (!blendWasEnabled) {\n            GlStateManager.disableBlend();"),
                "must restore the incoming blend state instead of unconditionally disabling blend");
    }

    // ------------------------------------------------------------- projectile renderers

    @Test
    public void bulletAndTinyTntHaveRenderersRegisteredInPreInit() throws Exception {
        String client = stripComments(source("ClientMain.java"));
        String preInit = methodBody(client, "public void preInit(FMLPreInitializationEvent event)");
        assertTrue(preInit.contains("RenderingRegistry.registerEntityRenderingHandler(BulletEntity.class"),
                "BulletEntityRenderer must be registered");
        assertTrue(preInit.contains("new BulletEntityRenderer<BulletEntity>(renderManager)"));
        assertTrue(preInit.contains("RenderingRegistry.registerEntityRenderingHandler(TinyTNT.class"),
                "TinyTNTRenderer must be registered (TinyTNT extends EntityTNTPrimed; vanilla would draw full-size TNT)");
        assertTrue(preInit.contains("new TinyTNTRenderer(renderManager)"));

        String bullet = stripComments(source("client/render/entity/renderer/bullet/BulletEntityRenderer.java"));
        assertTrue(bullet.contains("textures/entity/bullet.png"), "upstream bullet texture");
        assertTrue(bullet.contains("entity.getScale()"), "quad is scaled by BulletEntity.getScale()");
        assertTrue(bullet.contains("translate(0.0f, 0.5f, 0.0f)"), "upstream +0.5 vertical quad offset");
        // Modern cameraOrientation() == Ry(PI - yaw) * Rx(-pitch), then Ry(180).
        assertTrue(bullet.contains("rotate(180.0f - this.renderManager.playerViewY, 0.0f, 1.0f, 0.0f)"));
        assertTrue(bullet.contains("rotate(-this.renderManager.playerViewX, 1.0f, 0.0f, 0.0f)"));
        assertTrue(bullet.contains("buffer.pos(-0.5, -0.5, 0.0).tex(0.0, 1.0)"));
        assertTrue(bullet.contains("buffer.pos(0.5, 0.5, 0.0).tex(1.0, 0.0)"));

        String tnt = stripComments(source("client/render/entity/renderer/bullet/TinyTNTRenderer.java"));
        assertTrue(tnt.contains("this.shadowSize = 0.2f"), "upstream shadowRadius 0.2");
        assertTrue(tnt.contains("GlStateManager.translate((float) x, (float) y + 0.5f, (float) z)"));
        assertTrue(tnt.contains("f *= f;\n                f *= f;"), "fuse flash scale is squared twice");
        assertTrue(tnt.contains("1.0f + f * 0.3f"), "flash scale 1 + f * 0.3");
        assertTrue(tnt.contains("GlStateManager.scale(0.375f, 0.375f, 0.375f)"), "upstream tiny scale 0.375");
        assertTrue(tnt.contains("GlStateManager.rotate(-90.0f, 0.0f, 1.0f, 0.0f)"));
        assertTrue(tnt.contains("GlStateManager.rotate(90.0f, 0.0f, 1.0f, 0.0f)"));
        assertTrue(tnt.contains("blockRenderer.renderBlockBrightness(Blocks.TNT.getDefaultState(), 1.0f)"));
        assertTrue(tnt.contains("fuse / 5 % 2 == 0"), "1.12.2 RenderTNTPrimed white flash cadence");
        assertTrue(tnt.contains("TextureMap.LOCATION_BLOCKS_TEXTURE"));
    }

    // ----------------------------------------------------------------- particles

    @Test
    public void repairParticlesAreTheComposterSparkleWithUpwardMotion() throws Exception {
        String vehicle = stripComments(source("entity/VehicleEntity.java"));
        int repair = vehicle.indexOf("EnumParticleTypes.VILLAGER_HAPPY");
        assertTrue(repair >= 0, "repair must use the 1.12.2 COMPOSTER equivalent (VILLAGER_HAPPY)");
        String call = "EnumParticleTypes.VILLAGER_HAPPY, px, py, pz, 0.0, rand.nextDouble(), 0.0";
        assertTrue(vehicle.contains(call),
                "upstream: addParticle(ParticleTypes.COMPOSTER, x, y, z, 0, random.nextDouble(), 0)");
        String body = methodBody(vehicle, "public EnumActionResult interact(EntityPlayer player, EnumHand hand)");
        assertFalse(body.contains("EnumParticleTypes.SMOKE_NORMAL"),
                "the repair sparkle must not use vanilla smoke (that is only the damage smoke)");
    }

    // ------------------------------------------------------------ weapon animation

    @Test
    public void weaponAnimationUsesPartialTicksNotWorldSeconds() throws Exception {
        String registry = stripComments(source("WeaponRendererRegistry.java"));
        String render = methodBody(registry, "public void render(InventoryVehicleEntity vehicle, Weapon weapon, float partialTicks)");
        assertTrue(render.contains("weapon.setAnimationVariables(vehicle, partialTicks)"),
                "upstream WeaponRenderer.render passes tickDelta to setAnimationVariables");
        assertTrue(render.contains("BBModelRenderer.renderModel(model, vehicle, partialTicks,"),
                "upstream WeaponRenderer.render passes tickDelta to renderModel");
        assertFalse(render.contains("getTotalWorldTime"),
                "world seconds made RotaryCannon/Telescope tickDelta = time % 1 cycle once per second");

        String rotary = stripComments(source("entity/weapon/RotaryCannon.java"));
        String rotaryTick = methodBody(rotary, "public void tick()");
        assertFalse(rotaryTick.contains("setAnimationVariables"),
                "upstream RotaryCannon.tick does not write render animation variables");
        String telescope = stripComments(source("entity/weapon/Telescope.java"));
        String telescopeTick = methodBody(telescope, "public void tick()");
        assertFalse(telescopeTick.contains("setAnimationVariables"),
                "upstream Telescope.tick does not write render animation variables");
    }

    // ----------------------------------------------------------- banner index parity

    @Test
    public void renderBannersPostIncrementsTheBannerIndex() throws Exception {
        String renderer = stripComments(source("client/render/entity/renderer/InventoryVehicleRenderer.java"));
        assertTrue(renderer.contains("model.objectsByName.get(\"banner_\" + (i++))"),
                "upstream InventoryVehicleRenderer post-increments i on every banner slot");
    }

    // ------------------------------------------------------------ E key / inventory

    @Test
    public void inventoryKeyWhileRidingOpensTheVehicleInventory() throws Exception {
        String message = stripComments(source("network/c2s/OpenVehicleInventoryMessage.java"));
        assertTrue(message.contains("player.getRidingEntity()"));
        assertTrue(message.contains("vehicle instanceof InventoryVehicleEntity"));
        assertTrue(message.contains("((InventoryVehicleEntity) vehicle).openInventory(player)"));

        String handler = stripComments(source("network/MessageHandler.java"));
        assertTrue(handler.contains("int OPEN_VEHICLE_INVENTORY = 13;"));
        assertTrue(handler.contains("NetworkHandler.register(OPEN_VEHICLE_INVENTORY, OpenVehicleInventoryMessage.class);"));

        String client = stripComments(source("ClientMain.java"));
        String guiOpen = methodBody(client, "public void onGuiOpen(GuiOpenEvent event)");
        assertTrue(guiOpen.contains("event.getGui() instanceof GuiInventory"));
        assertTrue(guiOpen.contains("player.getRidingEntity() instanceof InventoryVehicleEntity"));
        assertTrue(guiOpen.contains("event.setCanceled(true)"));
        assertTrue(guiOpen.contains("NetworkHandler.sendToServer(new OpenVehicleInventoryMessage())"));
    }

    // -------------------------------------------------------------- mount / controls

    @Test
    public void mountingSnapsYawAndShowsTheOnboardHint() throws Exception {
        String client = stripComments(source("ClientMain.java"));
        String mount = methodBody(client, "private void handleMountChange(Minecraft client, EntityPlayerSP player)");
        assertTrue(mount.contains("player.prevRotationYaw = vehicle.rotationYaw;"),
                "upstream ClientPlayNetworkHandlerMixin snaps the player's yaw on mount");
        assertTrue(mount.contains("player.rotationYaw = vehicle.rotationYaw;"));
        assertTrue(mount.contains("player.rotationYawHead = vehicle.rotationYaw;"));
        assertTrue(mount.contains("new TextComponentTranslation(\"mount.onboard\""), "action bar mount hint");
        assertTrue(mount.contains("KeyBindings.dismount.getDisplayName()"));
        assertTrue(mount.contains("getPassengerSpace() > 1"), "seat controls hint only for multi-seat vehicles");
        assertTrue(mount.contains("immersive_aircraft.seat_controls"));
        assertTrue(mount.contains("client.ingameGUI.setOverlayMessage(message, false)"));
        String tick = methodBody(client, "public void onClientTick(TickEvent.ClientTickEvent event)");
        assertTrue(tick.contains("handleMountChange(client, player)"));
    }

    @Test
    public void miningWhileRidingIsFiveTimesFaster() throws Exception {
        String mod = stripComments(source("ImmersiveAircraftMod.java"));
        String hook = methodBody(mod, "public void onBreakSpeed(net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed event)");
        assertTrue(hook.contains("getLowestRidingEntity() instanceof VehicleEntity"));
        assertTrue(hook.contains("event.setNewSpeed(event.getNewSpeed() * 5.0f)"),
                "upstream PlayerEntityMixin.getDestroySpeed multiplies by 5 while riding a vehicle");
    }

    @Test
    public void mouseFlightShowsTheShiftedCrosshairInEveryPerspective() throws Exception {
        String client = stripComments(source("ClientMain.java"));
        String pre = methodBody(client, "public void onOverlayPre(RenderGameOverlayEvent.Pre event)");
        assertTrue(pre.contains("RenderGameOverlayEvent.ElementType.CROSSHAIRS"));
        assertTrue(pre.contains("MouseFlight.CROSSHAIR_HEIGHT - 0.5f"));
        assertTrue(pre.contains("GlStateManager.translate(0.0f, shift, 0.0f)"),
                "first person: translate the GUI matrix around the vanilla crosshair draw");
        assertTrue(pre.contains("MouseFlight.renderShiftedCrosshair(event.getResolution(), shift)"),
                "third person: vanilla skips the crosshair, draw it ourselves");
        String post = methodBody(client, "public void onOverlayPost(RenderGameOverlayEvent.Post event)");
        assertTrue(post.contains("GlStateManager.translate(0.0f, -crosshairShiftY, 0.0f)"),
                "the temporary crosshair translation must be undone");

        String mouse = stripComments(source("client/MouseFlight.java"));
        assertTrue(mouse.contains("public static void renderShiftedCrosshair(ScaledResolution resolution, int shiftY)"));
    }

    // -------------------------------------------------------------- coremod wiring

    @Test
    public void coremodManifestAndDependenciesAreWiredWithoutShading() throws Exception {
        String gradle = new String(Files.readAllBytes(Paths.get("build.gradle")), StandardCharsets.UTF_8);
        assertTrue(gradle.contains("'FMLCorePlugin': 'immersive_aircraft.core.ImmersiveAircraftPlugin'"),
                "jar manifest must declare the FML coremod plugin");
        assertTrue(gradle.contains("'FMLCorePluginContainsFMLMod': 'true'"));
        assertTrue(gradle.contains("compile 'net.minecraft:launchwrapper:1.12'"), "launchwrapper is provided by Forge");
        assertTrue(gradle.contains("compile 'org.ow2.asm:asm-debug-all:5.2'"), "ASM is provided by Forge (not shaded)");
        assertFalse(Files.exists(Paths.get("src/main/resources/META-INF/MANIFEST.MF")),
                "no MANIFEST.MF resource: Gradle owns the manifest attributes");

        String transformer = stripComments(source("core/ImmersiveAircraftTransformer.java"));
        assertTrue(transformer.contains("findMethod(cn, \"updateRidden\", \"func_70098_U\", \"()V\")"),
                "EntityPlayer.updateRidden must match MCP and SRG names");
        assertTrue(transformer.contains("findMethod(cn, \"isSneaking\", \"func_70093_af\", \"()Z\")"),
                "EntityPlayerSP.isSneaking must match MCP and SRG names");
        assertTrue(transformer.contains("new FrameNode(Opcodes.F_SAME, 0, null, 0, null)"),
                "the new branch target at the original body needs an explicit stack map frame");

        String hooks = stripComments(source("core/VehicleCoreHooks.java"));
        assertFalse(hooks.contains("net.minecraft.client"),
                "coremod hooks must not reference client-only classes (dedicated server)");
        assertFalse(hooks.contains("import immersive_aircraft."),
                "coremod hooks must not reference mod classes (loaded before the mod)");
        assertTrue(hooks.contains("\"immersive_aircraft.entity.VehicleEntity\""),
                "VehicleEntity is recognised by superclass name walk");

        String smoke = stripComments(source("SmokeTest.java"));
        assertTrue(smoke.contains("wasPatched(\"net.minecraft.entity.player.EntityPlayer\")"),
                "the headless server smoke test must fail when the coremod did not patch EntityPlayer");
    }

    private static int count(String haystack, String needle) {
        int count = 0;
        int index = 0;
        while ((index = haystack.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
