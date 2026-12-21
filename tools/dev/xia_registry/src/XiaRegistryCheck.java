package com.lwx.forgeborneodyssey.world.xia;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.ArrayList;

/** Only loaded by runData -PcheckXiaRegistry. */
@Mod.EventBusSubscriber(modid = "forgeborneodyssey", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class XiaRegistryCheck {
    @SubscribeEvent
    public static void audit(GatherDataEvent event) {
        var palette = XiaCapitalPlanner.buildBlueprint(42L).palette();
        var blocks = BuiltInRegistries.BLOCK.asLookup();
        var failures = new ArrayList<String>();
        for (String key : palette.subList(2, palette.size())) {
            try {
                BlockStateParser.parseForBlock(blocks, key, false);
            } catch (CommandSyntaxException ex) {
                failures.add(key + " -> " + ex.getMessage());
            }
        }
        if (!failures.isEmpty()) throw new IllegalStateException("Invalid Xia states: " + failures);
        System.out.println("XIA_REGISTRY_PASS states=" + (palette.size() - 2));
    }
}
