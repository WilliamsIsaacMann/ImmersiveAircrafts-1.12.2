package immersive_aircraft.client.render.entity.renderer;

import immersive_aircraft.Main;
import immersive_aircraft.WeaponRendererRegistry;
import immersive_aircraft.client.render.entity.renderer.utils.BBModelRenderer;
import immersive_aircraft.client.render.entity.renderer.utils.ModelPartRenderHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.inventory.VehicleInventoryDescription;
import immersive_aircraft.entity.weapon.Weapon;
import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.resources.bbmodel.BBMesh;
import immersive_aircraft.resources.bbmodel.BBObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemBanner;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.BannerPattern;

import java.util.ArrayList;
import java.util.List;

/** 1.12.2 port of upstream InventoryVehicleRenderer. */
public abstract class InventoryVehicleRenderer<T extends InventoryVehicleEntity> extends DyeableVehicleEntityRenderer<T> {
    public InventoryVehicleRenderer(RenderManager renderManager) {
        super(renderManager);
    }

    @Override
    public void renderLocal(T entity, float yaw, float partialTicks) {
        super.renderLocal(entity, yaw, partialTicks);

        // Render weapons
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        for (List<Weapon> weapons : entity.getWeapons().values()) {
            for (Weapon weapon : weapons) {
                if (!weapon.getMount().blocking()
                    || !Main.firstPersonGetter.isFirstPerson()
                    || player == null
                    || !entity.isPassenger(player)) {
                    Object renderer = WeaponRendererRegistry.get(weapon);
                    if (renderer instanceof WeaponRendererRegistry.WeaponRenderer) {
                        ((WeaponRendererRegistry.WeaponRenderer) renderer).render(entity, weapon, partialTicks);
                    }
                }
            }
        }
    }

    /** Renders the banner textures onto banner_0, banner_1, ... objects. */
    public void renderBanners(BBModel model, BBObject ignoredObject, T entity, float ignoredTime,
                              ModelPartRenderHandler<T> ignoredHandler) {
        List<ItemStack> slots = entity.getSlots(VehicleInventoryDescription.BANNER);
        int i = 0;
        for (ItemStack slot : slots) {
            if (!slot.isEmpty() && slot.getItem() instanceof ItemBanner) {
                EnumDyeColor baseColor = ItemBanner.getBaseColor(slot);
                List<BannerPattern> patterns = new ArrayList<>();
                List<EnumDyeColor> colors = new ArrayList<>();
                NBTTagCompound tag = slot.getTagCompound();
                if (tag != null && tag.hasKey("BlockEntityTag", 10)) {
                    NBTTagCompound blockEntityTag = tag.getCompoundTag("BlockEntityTag");
                    NBTTagList patternList = blockEntityTag.getTagList("Patterns", 10);
                    for (int p = 0; p < patternList.tagCount(); p++) {
                        NBTTagCompound entry = patternList.getCompoundTagAt(p);
                        BannerPattern pattern = BannerPattern.byHash(entry.getString("Pattern"));
                        if (pattern != null) {
                            patterns.add(pattern);
                            colors.add(EnumDyeColor.byDyeDamage(entry.getInteger("Color") & 15));
                        }
                    }
                }
                // Upstream post-increments the banner index on every banner slot containing a
                // BannerItem (whether or not the model has a matching banner_<i> object).
                BBObject bannerObject = model.objectsByName.get("banner_" + (i++));
                if (bannerObject instanceof immersive_aircraft.resources.bbmodel.BBFaceContainer) {
                    BBModelRenderer.renderBanner((immersive_aircraft.resources.bbmodel.BBFaceContainer) bannerObject,
                            BBModelRenderer.FULL_LIGHT, true, baseColor, patterns, colors);
                }
            }
        }
    }

    public void renderSails(BBObject object, T entity, float time) {
        List<ItemStack> slots = entity.getSlots(VehicleInventoryDescription.DYE);
        ItemStack stack = slots.isEmpty() ? ItemStack.EMPTY : slots.get(0);
        EnumDyeColor color = stack.getItem() instanceof ItemDye
                ? EnumDyeColor.byDyeDamage(stack.getMetadata() & 15)
                : EnumDyeColor.WHITE;
        int c = color.getColorValue();
        float r = ((c >> 16) & 0xFF) / 255.0f;
        float g = ((c >> 8) & 0xFF) / 255.0f;
        float b = (c & 0xFF) / 255.0f;

        if (object instanceof BBMesh) {
            BBModelRenderer.renderSailObject((BBMesh) object, time, r, g, b, 1.0f);
        }
    }
}
