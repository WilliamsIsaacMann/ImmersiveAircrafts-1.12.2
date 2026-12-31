package immersive_aircraft;

import immersive_aircraft.cobalt.registration.Registration;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.item.AircraftItem;
import immersive_aircraft.item.DescriptionItem;
import immersive_aircraft.item.WeaponItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Supplier;

public interface Items {
    List<Supplier<Item>> items = new LinkedList<>();

    Supplier<Item> HULL = register("hull", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> ENGINE = register("engine", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> SAIL = register("sail", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> PROPELLER = register("propeller", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> BOILER = register("boiler", () -> new DescriptionItem() {}.setMaxStackSize(8));

    Supplier<Item> BIPLANE = register("biplane", () -> new AircraftItem(
            world -> new BiplaneEntity(world)));

    Supplier<Item> ROTARY_CANNON = register("rotary_cannon", () -> new WeaponItem(WeaponMount.Type.ROTATING));
    Supplier<Item> HEAVY_CROSSBOW = register("heavy_crossbow", () -> new WeaponItem(WeaponMount.Type.FRONT));
    Supplier<Item> TELESCOPE = register("telescope", () -> new WeaponItem(WeaponMount.Type.ROTATING));
    Supplier<Item> BOMB_BAY = register("bomb_bay", () -> new WeaponItem(WeaponMount.Type.DROP));

    Supplier<Item> ENHANCED_PROPELLER = register("enhanced_propeller", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> ECO_ENGINE = register("eco_engine", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> NETHER_ENGINE = register("nether_engine", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> STEEL_BOILER = register("steel_boiler", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> INDUSTRIAL_GEARS = register("industrial_gears", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> STURDY_PIPES = register("sturdy_pipes", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> GYROSCOPE = register("gyroscope", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> GYROSCOPE_HUD = register("gyroscope_hud", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> GYROSCOPE_DIALS = register("gyroscope_dials", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> HULL_REINFORCEMENT = register("hull_reinforcement", () -> new DescriptionItem() {}.setMaxStackSize(8));
    Supplier<Item> IMPROVED_LANDING_GEAR = register("improved_landing_gear", () -> new DescriptionItem() {}.setMaxStackSize(8));

    static Supplier<Item> register(String name, Supplier<Item> factory) {
        Item item = factory.get();
        item.setTranslationKey(Main.MOD_ID + "." + name);
        item.setCreativeTab(ItemGroups.MAIN);
        Registration.register(ForgeRegistries.ITEMS, Main.locate(name), item);
        Supplier<Item> supplier = () -> item;
        items.add(supplier);
        return supplier;
    }

    static void bootstrap() {
        // All items are registered when this interface is initialized during preInit.
    }

    static List<ItemStack> getSortedItems() {
        List<ItemStack> stacks = new ArrayList<>(items.size());
        for (Supplier<Item> supplier : items) {
            stacks.add(new ItemStack(supplier.get()));
        }
        return stacks;
    }
}
