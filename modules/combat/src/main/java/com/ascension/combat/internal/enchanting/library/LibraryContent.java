package com.ascension.combat.internal.enchanting.library;

import com.ascension.combat.AscensionCombat;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Unit;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers the Enchantment Library: block, item, block entity and menu. */
public final class LibraryContent {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, AscensionCombat.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, AscensionCombat.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, AscensionCombat.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, AscensionCombat.MOD_ID);

    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, AscensionCombat.MOD_ID);

    /** Experience points a library that is carried about still holds. */
    public static final Supplier<DataComponentType<Integer>> EXPERIENCE = COMPONENTS.register("library_experience",
            () -> DataComponentType.<Integer>builder().persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** On a book that a library wrote: it cost no other book, so it does not count as one more when it is put into a library. */
    public static final Supplier<DataComponentType<Unit>> COPY = COMPONENTS.register("library_copy",
            () -> DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)).build());

    /** Not occluding: its shelves are recessed, so what stands behind them shows. */
    public static final Supplier<Block> BLOCK = BLOCKS.register("enchantment_library", () -> new EnchantmentLibraryBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0f, 12.0f).sound(SoundType.WOOD).noOcclusion()));

    public static final Supplier<Item> ITEM = ITEMS.register("enchantment_library", () -> new BlockItem(BLOCK.get(), new Item.Properties()) {
        @Override
        public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
            super.appendHoverText(stack, context, lines, flag);
            int points = stack.getOrDefault(EXPERIENCE.get(), 0);
            if (points > 0) {
                lines.add(Component.translatable("container.ascension_combat.enchantment_library.holds", StoredExperience.levelOf(points))
                        .withStyle(ChatFormatting.GREEN));
            }
        }
    });

    public static final Supplier<BlockEntityType<EnchantmentLibraryBlockEntity>> BLOCK_ENTITY = BLOCK_ENTITIES.register(
            "enchantment_library", () -> BlockEntityType.Builder.of(EnchantmentLibraryBlockEntity::new, BLOCK.get()).build(null));

    public static final Supplier<MenuType<LibraryMenu>> MENU = MENUS.register("enchantment_library",
            () -> IMenuTypeExtension.create((id, inventory, buffer) -> new LibraryMenu(id, inventory)));

    private LibraryContent() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(LibraryContent::addToCreativeTabs);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(ITEM.get());
        }
    }
}
