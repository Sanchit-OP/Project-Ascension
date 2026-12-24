package com.ascension.compat.sable.internal;

import com.ascension.compat.sable.AscensionCompatSable;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What this jar registers: the Gravity Sensor. */
public final class SableContent {

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, AscensionCompatSable.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, AscensionCompatSable.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AscensionCompatSable.MOD_ID);

    public static final Supplier<Block> GRAVITY_SENSOR = BLOCKS.register("gravity_sensor",
            () -> new GravitySensorBlock(BlockBehaviour.Properties.of().instabreak().noOcclusion().sound(SoundType.STONE).pushReaction(PushReaction.DESTROY)));

    static final Supplier<Item> GRAVITY_SENSOR_ITEM = ITEMS.register("gravity_sensor",
            () -> new BlockItem(GRAVITY_SENSOR.get(), new Item.Properties()));

    public static final Supplier<BlockEntityType<GravitySensorBlockEntity>> GRAVITY_SENSOR_ENTITY = BLOCK_ENTITIES.register("gravity_sensor",
            () -> BlockEntityType.Builder.of(GravitySensorBlockEntity::new, GRAVITY_SENSOR.get()).build(null));

    private SableContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
                event.accept(GRAVITY_SENSOR_ITEM.get());
            }
        });
    }
}
