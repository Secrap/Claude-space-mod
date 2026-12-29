package io.github.secrap.claudespace.registry;

import io.github.secrap.claudespace.ClaudeSpace;
import io.github.secrap.claudespace.block.PilotSeatBlock;
import io.github.secrap.claudespace.entity.PilotSeatEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ClaudeSpace.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ClaudeSpace.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, ClaudeSpace.MOD_ID);

    public static final DeferredBlock<PilotSeatBlock> PILOT_SEAT = BLOCKS.registerBlock("pilot_seat", PilotSeatBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(2.0F).sound(SoundType.METAL).noOcclusion());

    private static final DeferredItem<BlockItem> PILOT_SEAT_ITEM = ITEMS.registerSimpleBlockItem(PILOT_SEAT);

    public static final DeferredHolder<EntityType<?>, EntityType<PilotSeatEntity>> PILOT_SEAT_ENTITY =
            ENTITIES.register("pilot_seat", () -> EntityType.Builder.<PilotSeatEntity>of(PilotSeatEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .noSummon()
                    .build("pilot_seat"));

    private ModContent() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                event.accept(PILOT_SEAT_ITEM.get());
            }
        });
    }
}
