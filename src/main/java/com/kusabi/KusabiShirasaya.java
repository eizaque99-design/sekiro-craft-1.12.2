package com.kusabi;

import io.netty.buffer.ByteBuf;
import net.minecraft.advancements.Advancement;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Shirasaya: katana sem guarda, mesma defesa e parry, combo e arvore proprios. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiShirasaya {
    public static final Item SHIRASAYA = new KusabiMod.ItemKusabimaru("shirasaya") {};

    // habilidades (bits) e custo em niveis
    static final int REFLEXO = 1, CURA = 2, QUARTO = 4;
    static final int[] CUSTO = {5, 8, 10};
    private static final String CHAVE = "kusabi_shirasaya_habilidades";

    @SubscribeEvent
    public static void itens(RegistryEvent.Register<Item> e) {
        e.getRegistry().register(SHIRASAYA);
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public static void modelos(ModelRegistryEvent e) {
        ModelLoader.setCustomModelResourceLocation(SHIRASAYA, 0,
                new ModelResourceLocation(SHIRASAYA.getRegistryName(), "inventory"));
    }

    // ---------------- Efeitos ----------------
    private static int habilidades(EntityPlayer p) {
        return p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG).getInteger(CHAVE);
    }

    private static boolean ativa(EntityPlayer p, int bit) {
        return p.getHeldItemMainhand().getItem() == SHIRASAYA && (habilidades(p) & bit) != 0;
    }

    static int janelaExtra(EntityPlayer p) {
        return ativa(p, REFLEXO) ? 3 : 0;
    }

    static void aoAparar(EntityPlayer p) {
        if (ativa(p, CURA)) p.heal(2F);
    }

    static int golpes(EntityPlayer p) {
        return (habilidades(p) & QUARTO) != 0 ? 4 : 3;
    }

    // ---------------- Arvore ----------------
    public static class Pedido implements IMessage {
        int acao; // 0 = abrir, 1 a 3 = comprar

        public Pedido() {}

        Pedido(int acao) { this.acao = acao; }

        @Override
        public void toBytes(ByteBuf b) { b.writeInt(acao); }

        @Override
        public void fromBytes(ByteBuf b) { acao = b.readInt(); }
    }

    public static class Arvore implements IMessage {
        int compradas, niveis;

        public Arvore() {}

        Arvore(int compradas, int niveis) {
            this.compradas = compradas;
            this.niveis = niveis;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(compradas);
            b.writeInt(niveis);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            compradas = b.readInt();
            niveis = b.readInt();
        }
    }

    public static class ReceberPedido implements IMessageHandler<Pedido, IMessage> {
        @Override
        public IMessage onMessage(final Pedido m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> atender(p, m.acao));
            return null;
        }
    }

    public static class ReceberArvore implements IMessageHandler<Arvore, IMessage> {
        @Override
        public IMessage onMessage(Arvore m, MessageContext ctx) {
            KusabiShirasayaCliente.mostrar(m.compradas, m.niveis);
            return null;
        }
    }

    private static void atender(EntityPlayerMP p, int acao) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "emma"));
        if (a == null || !p.getAdvancements().getProgress(a).isDone()) {
            p.sendMessage(new TextComponentString("Obtenha a Shirasaya (conquista Emma) para abrir esta árvore."));
            return;
        }
        int compradas = habilidades(p);
        if (acao >= 1 && acao <= CUSTO.length) {
            int bit = 1 << (acao - 1);
            if ((compradas & bit) == 0) {
                if (p.experienceLevel < CUSTO[acao - 1]) {
                    p.sendMessage(new TextComponentString("Níveis de experiência insuficientes."));
                } else {
                    p.addExperienceLevel(-CUSTO[acao - 1]);
                    compradas |= bit;
                    NBTTagCompound t = p.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
                    t.setInteger(CHAVE, compradas);
                    p.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, t);
                }
            }
        }
        KusabiExtras.rede.sendTo(new Arvore(compradas, p.experienceLevel), p);
    }
}
