package dev.sableforcebridge;

import dev.ryanhcode.sable.api.physics.force.ForceGroup;
import dev.ryanhcode.sable.api.physics.force.ForceGroups;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

@Mod(SableForceBridge.ID)
public final class SableForceBridge {
    public static final String ID = "sable_force_bridge";
    private static final DeferredRegister<ForceGroup> GROUPS = DeferredRegister.create(ForceGroups.REGISTRY_KEY, ID);
    private static final Supplier<ForceGroup> UNCLASSIFIED = register("unclassified", 0x25DACC);
    private static final Supplier<ForceGroup> MECHANICAL = register("mechanical", 0xFF9435);
    private static final Supplier<ForceGroup> CONSTRAINT = register("constraint", 0x78C943);
    private static final Supplier<ForceGroup> RESIDUAL = register("residual", 0xFFD43B);
    private static final Supplier<ForceGroup> FLUID_BUOYANCY = register("water_buoyancy", 0x559AFF);
    private static final Supplier<ForceGroup> FLUID_DRAG = register("water_drag", 0xBD82FF);
    private static final ResourceKey<ForceGroup> PROPULSION = ResourceKey.create(
            ForceGroups.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("sable", "propulsion"));
    private static final ResourceKey<ForceGroup> DRAG = ResourceKey.create(
            ForceGroups.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("sable", "drag"));

    private static Supplier<ForceGroup> register(String id, int color) {
        String key = "force." + ID + "." + id;
        return GROUPS.register(id, () -> new ForceGroup(Component.translatable(key),
                Component.translatable(key + ".description"), color, true));
    }

    public static ForceGroup group(Category category) {
        return switch (category) {
            case PROPULSION -> ForceGroups.REGISTRY.getOrThrow(PROPULSION);
            case DRAG -> ForceGroups.REGISTRY.getOrThrow(DRAG);
            case MECHANICAL -> MECHANICAL.get();
            case CONSTRAINT -> CONSTRAINT.get();
            case RESIDUAL -> RESIDUAL.get();
            case FLUID_BUOYANCY -> FLUID_BUOYANCY.get();
            case FLUID_DRAG -> FLUID_DRAG.get();
            case UNCLASSIFIED -> UNCLASSIFIED.get();
        };
    }

    public SableForceBridge(IEventBus bus, ModContainer container) {
        bus.addListener(BridgeConfig::onConfig);
        container.registerConfig(ModConfig.Type.SERVER, BridgeConfig.SPEC, "sable_force_bridge-server.toml");
        GROUPS.register(bus);
    }
}
