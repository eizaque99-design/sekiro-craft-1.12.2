package com.kusabi;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Mortal Blade: espada temporária usada pela técnica de dois cortes. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiLamina {
    public static final Item LAMINA = new Item()
            .setRegistryName(KusabiMod.ID, "lamina_mortal")
            .setUnlocalizedName("lamina_mortal")
            .setMaxStackSize(1);

    @SubscribeEvent
    public static void itens(RegistryEvent.Register<Item> e) {
        e.getRegistry().register(LAMINA);
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void modelos(ModelRegistryEvent e) {
        ModelLoader.setCustomModelResourceLocation(LAMINA, 0,
                new ModelResourceLocation(LAMINA.getRegistryName(), "inventory"));
    }
}
