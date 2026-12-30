package immersive_aircraft.core;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

import java.util.Map;

/**
 * FML coremod entry point for Immersive Aircraft (1.12.2 Forge).
 *
 * <p>Ports the two upstream mixins that keep the player seated in a vehicle in 1.21.1:
 * {@code PlayerEntityMixin.wantsToStopRiding} (Shift never dismounts a vehicle rider) and
 * {@code ClientPlayerEntityMixin.isCrouching} (the rider's sneak state is hidden while
 * riding). 1.12.2 has no such hook points, and the vanilla code is spread across two classes
 * (EntityPlayer.updateRidden and EntityPlayerSP.isSneaking), so a tiny ASM transformer is
 * used instead of a mixin library.</p>
 *
 * <p>SortingIndex 1001 places this plugin after FML's own deobfuscation tweak (order 1000):
 * in production the transformer sees deobfuscated class names with SRG member names
 * ({@code func_70098_U}, {@code func_70093_af}); in a development environment it sees MCP
 * names. Every target accepts both spellings.</p>
 */
@IFMLLoadingPlugin.Name("immersive_aircraft")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(1001)
public final class ImmersiveAircraftPlugin implements IFMLLoadingPlugin {

    public ImmersiveAircraftPlugin() {
        System.out.println("[ImmersiveAircraft/ASM] core plugin loaded (SortingIndex=1001)");
    }

    @Override
    public String[] getASMTransformerClass() {
        return new String[]{ImmersiveAircraftTransformer.class.getName()};
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        System.out.println("[ImmersiveAircraft/ASM] injectData: runtimeDeobfuscationEnabled="
                + (data == null ? "?" : data.get("runtimeDeobfuscationEnabled")));
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
