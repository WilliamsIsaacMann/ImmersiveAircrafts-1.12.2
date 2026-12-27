package immersive_aircraft.backport;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityTippedArrow;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.IItemPropertyGetter;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.World;

/**
 * 1.12.2 backport of the modern Crossbow: right-click loads one arrow from the
 * player's inventory, right-click again fires it at 11.0 damage with high
 * velocity, preserving tipped-arrow potion data in NBT.
 */
public class ItemCrossbow extends Item {
    public static final float CROSSBOW_DAMAGE = 11.0F;
    public static final float CROSSBOW_VELOCITY = 3.0F;
    private static final int FIRE_COOLDOWN_TICKS = 12;
    private static final int LOAD_COOLDOWN_TICKS = 6;
    private static final int OFFHAND_AMMO_SLOT = 40;

    public ItemCrossbow() {
        setMaxStackSize(1);
        setMaxDamage(465);
        setCreativeTab(CreativeTabs.COMBAT);
        setTranslationKey(BackportMod.MODID + ".crossbow");

        addPropertyOverride(new ResourceLocation("charged"), new IItemPropertyGetter() {
            @Override
            public float apply(ItemStack stack, World world, EntityLivingBase entity) {
                return isCharged(stack) ? 1.0F : 0.0F;
            }
        });
        addPropertyOverride(new ResourceLocation("firework"), new IItemPropertyGetter() {
            @Override
            public float apply(ItemStack stack, World world, EntityLivingBase entity) {
                NBTTagCompound tag = stack.getTagCompound();
                return tag != null && tag.getBoolean("Firework") ? 1.0F : 0.0F;
            }
        });
        addPropertyOverride(new ResourceLocation("pulling"), new IItemPropertyGetter() {
            @Override
            public float apply(ItemStack stack, World world, EntityLivingBase entity) {
                return entity != null && entity.getActiveItemStack() == stack ? 1.0F : 0.0F;
            }
        });
        addPropertyOverride(new ResourceLocation("pull"), new IItemPropertyGetter() {
            @Override
            public float apply(ItemStack stack, World world, EntityLivingBase entity) {
                return entity != null && entity.getActiveItemStack() == stack ? 1.0F : 0.0F;
            }
        });
    }

    public static boolean isCharged(ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) return false;
        if (tag.hasKey("Charged", 99)) return tag.getInteger("Charged") > 0;
        NBTTagCompound sub = stack.getSubCompound("Crossbow");
        return sub != null && sub.getInteger("Charged") > 0;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (player.getCooldownTracker().hasCooldown(this)) {
            return ActionResult.newResult(EnumActionResult.PASS, stack);
        }
        if (isCharged(stack)) {
            fire(world, player, stack);
        } else if (!load(world, player, stack)) {
            return ActionResult.newResult(EnumActionResult.PASS, stack);
        }
        return ActionResult.newResult(EnumActionResult.SUCCESS, stack);
    }

    private boolean load(World world, EntityPlayer player, ItemStack stack) {
        int ammoSlot = findAmmoSlot(player);
        if (ammoSlot < 0) return false;
        ItemStack ammo = ammoSlot == OFFHAND_AMMO_SLOT
                ? player.inventory.offHandInventory.get(0)
                : player.inventory.mainInventory.get(ammoSlot);

        if (!player.capabilities.isCreativeMode) {
            ammo.shrink(1);
            if (ammo.isEmpty()) {
                if (ammoSlot == OFFHAND_AMMO_SLOT) {
                    player.inventory.offHandInventory.set(0, ItemStack.EMPTY);
                } else {
                    player.inventory.mainInventory.set(ammoSlot, ItemStack.EMPTY);
                }
            }
        }

        NBTTagCompound tag = stack.getOrCreateSubCompound("Crossbow");
        tag.setInteger("Charged", 1);
        tag.setBoolean("Firework", false);
        NBTTagCompound root = stack.getTagCompound();
        root.setInteger("Charged", 1);
        root.setBoolean("Firework", false);
        if (ammo.hasTagCompound()) {
            NBTTagCompound arrowTag = ammo.getTagCompound().copy();
            tag.setTag("Arrow", arrowTag);
            root.setTag("Arrow", arrowTag.copy());
        } else {
            tag.removeTag("Arrow");
            root.removeTag("Arrow");
        }

        world.playSound(null, player.posX, player.posY, player.posZ,
                SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 0.5F, 0.8F);
        player.getCooldownTracker().setCooldown(this, LOAD_COOLDOWN_TICKS);
        return true;
    }

    private void fire(World world, EntityPlayer player, ItemStack stack) {
        NBTTagCompound tag = stack.getTagCompound();
        NBTTagCompound arrowTag = tag == null ? null : tag.getCompoundTag("Arrow");
        if (arrowTag == null || arrowTag.isEmpty()) {
            NBTTagCompound sub = stack.getSubCompound("Crossbow");
            arrowTag = sub == null ? null : sub.getCompoundTag("Arrow");
        }

        EntityTippedArrow arrow = new EntityTippedArrow(world, player);
        if (arrowTag != null && !arrowTag.isEmpty()) {
            ItemStack tippedArrow = new ItemStack(Items.TIPPED_ARROW);
            tippedArrow.setTagCompound(arrowTag.copy());
            arrow.setPotionEffect(tippedArrow);
        }
        arrow.setDamage(CROSSBOW_DAMAGE);
        arrow.setIsCritical(true);
        arrow.shoot(player, player.rotationPitch, player.rotationYaw, 0.0F, CROSSBOW_VELOCITY, 0.01F);
        world.spawnEntity(arrow);

        world.playSound(null, player.posX, player.posY, player.posZ,
                SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1.0F, 1.2F);
        if (!player.capabilities.isCreativeMode) {
            stack.damageItem(1, player);
        }
        if (tag != null) {
            tag.setInteger("Charged", 0);
            tag.removeTag("Arrow");
            tag.setBoolean("Firework", false);
        }
        NBTTagCompound sub = stack.getSubCompound("Crossbow");
        if (sub != null) {
            sub.setInteger("Charged", 0);
            sub.removeTag("Arrow");
        }
        player.getCooldownTracker().setCooldown(this, FIRE_COOLDOWN_TICKS);
    }

    private static int findAmmoSlot(EntityPlayer player) {
        if (player.getHeldItemOffhand().getItem() instanceof ItemArrow) return OFFHAND_AMMO_SLOT;
        for (int i = 0; i < player.inventory.mainInventory.size(); ++i) {
            if (player.inventory.mainInventory.get(i).getItem() instanceof ItemArrow) return i;
        }
        return -1;
    }
}
