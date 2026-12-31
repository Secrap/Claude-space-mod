package io.github.secrap.claudespace.registry;

import io.github.secrap.claudespace.ClaudeSpace;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.secrap.claudespace.block.CryoPodBlock;
import io.github.secrap.claudespace.block.HatchBlock;
import io.github.secrap.claudespace.block.PilotSeatBlock;
import io.github.secrap.claudespace.block.RampBlock;
import io.github.secrap.claudespace.block.RampControlBlock;
import io.github.secrap.claudespace.block.ShipPartBlock;
import io.github.secrap.claudespace.block.SlidingDoorBlock;
import io.github.secrap.claudespace.entity.CryoPodEntity;
import io.github.secrap.claudespace.entity.PilotSeatEntity;
import io.github.secrap.claudespace.ship.ShipBlueprint;
import java.util.ArrayList;
import java.util.List;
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

    public static final DeferredHolder<EntityType<?>, EntityType<CryoPodEntity>> CRYO_POD_ENTITY =
            ENTITIES.register("cryo_pod", () -> EntityType.Builder.<CryoPodEntity>of(CryoPodEntity::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .noSummon()
                    .build("cryo_pod"));

    static {
        registerShipBlocks();
    }

    private ModContent() {
    }

    /** The ship's blocks have no items: they only exist as part of a spawned ship. */
    private static void registerShipBlocks() {
        BLOCKS.registerBlock("sliding_door", SlidingDoorBlock::new, shipProperties().noOcclusion());
        BLOCKS.registerBlock("bridge_door", SlidingDoorBlock::new, shipProperties().noOcclusion());
        BLOCKS.registerBlock("ramp", RampBlock::new, shipProperties().noOcclusion().lightLevel(
                state -> state.getValue(RampBlock.EDGE) == RampBlock.Edge.NONE ? 0 : 9));
        BLOCKS.registerBlock("ramp_hatch", HatchBlock::new, shipProperties());
        BLOCKS.registerBlock("ramp_control", RampControlBlock::new, shipProperties().noOcclusion().lightLevel(state -> 6));
        BLOCKS.registerBlock("cryo_foot", properties -> new CryoPodBlock(properties, false), shipProperties().noOcclusion());
        for (int number = 1; number <= 5; number++) {
            BLOCKS.registerBlock("cryo_head_" + number, properties -> new CryoPodBlock(properties, true),
                    shipProperties().noOcclusion().lightLevel(state -> 5));
        }
        ShipBlueprint.readJson("parts").entrySet()
                .forEach(entry -> registerPart(entry.getKey(), entry.getValue().getAsJsonObject()));
    }

    private static void registerPart(String name, JsonObject part) {
        List<double[]> boxes = new ArrayList<>();
        for (var box : part.getAsJsonArray("boxes")) {
            JsonArray values = box.getAsJsonArray();
            double[] corners = new double[6];
            for (int i = 0; i < 6; i++) {
                corners[i] = values.get(i).getAsDouble();
            }
            boxes.add(corners);
        }
        boolean collide = part.get("collide").getAsBoolean();
        String hint = part.has("hint") ? part.get("hint").getAsString() : null;
        int light = part.get("light").getAsInt();
        BlockBehaviour.Properties properties = shipProperties().lightLevel(state -> light);
        if (!part.get("opaque").getAsBoolean()) {
            properties.noOcclusion();
        }
        BLOCKS.registerBlock(name, p -> new ShipPartBlock(p, boxes, collide, hint), properties);
    }

    private static BlockBehaviour.Properties shipProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL)
                .noLootTable();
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
