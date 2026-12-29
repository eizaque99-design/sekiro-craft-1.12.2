package com.kusabi;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Primeira camada da arvore de habilidades e troca temporaria para a Lamina Mortal. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = KusabiMod.ID)
public final class KusabiHabilidades {
    private KusabiHabilidades() {}

    public static final int CUSTO_DESBLOQUEIO = 5;
    public static final int RECARGA = 300; // 15 segundos
    private static final String DESBLOQUEADA = "kusabi_mortal_desbloqueada";
    private static final String EQUIPADA = "kusabi_mortal_equipada";
    private static final String TROCA_ATIVA = "kusabi_mortal_troca_ativa";
    private static final String TROCA_SLOT = "kusabi_mortal_troca_slot";
    private static final String TROCA_ORIGINAL = "kusabi_mortal_troca_original";
    private static final String TROCA_EXPIRA = "kusabi_mortal_troca_expira";
    private static final String TROCA_USADA = "kusabi_mortal_troca_usada";

    public static class Acao implements IMessage {
        int acao;
        public Acao() {}
        public Acao(int acao) { this.acao = acao; }
        @Override public void toBytes(ByteBuf b) { b.writeInt(acao); }
        @Override public void fromBytes(ByteBuf b) { acao = b.readInt(); }
    }

    public static class ReceberAcao implements IMessageHandler<Acao, IMessage> {
        @Override public IMessage onMessage(final Acao m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().player;
            p.getServerWorld().addScheduledTask(() -> executar(p, m.acao));
            return null;
        }
    }

    private static void executar(EntityPlayerMP p, int acao) {
        NBTTagCompound d = p.getEntityData();
        if (acao == 0) {
            if (d.getBoolean(DESBLOQUEADA)) {
                p.sendMessage(new TextComponentString("A Mortal Blade já foi desbloqueada."));
            } else if (p.experienceLevel < CUSTO_DESBLOQUEIO) {
                p.sendMessage(new TextComponentString("Você precisa de 5 níveis de experiência para desbloquear esta habilidade."));
            } else {
                p.addExperienceLevel(-CUSTO_DESBLOQUEIO);
                d.setBoolean(DESBLOQUEADA, true);
                p.sendMessage(new TextComponentString("Habilidade desbloqueada: Mortal Blade."));
            }
        } else if (acao == 1) {
            if (!d.getBoolean(DESBLOQUEADA)) {
                p.sendMessage(new TextComponentString("Desbloqueie a Mortal Blade primeiro."));
            } else {
                d.setBoolean(EQUIPADA, true);
                p.sendMessage(new TextComponentString("Mortal Blade equipada. Segure RMB para defender e pressione LMB para iniciar a técnica."));
            }
        } else if (acao == 2 || acao == 3) {
            // Ação 3 é o comando enviado quando o jogador pressiona LMB
            // enquanto mantém a defesa (RMB) com a Kusabimaru.
            sacar(p);
        }
    }

    private static void sacar(EntityPlayerMP p) {
        NBTTagCompound d = p.getEntityData();
        if (!d.getBoolean(DESBLOQUEADA) || !d.getBoolean(EQUIPADA)) {
            p.sendMessage(new TextComponentString("A Mortal Blade precisa estar desbloqueada e equipada na árvore de habilidades."));
            return;
        }
        if (d.getBoolean(TROCA_ATIVA)) {
            restaurar(p);
            p.sendMessage(new TextComponentString("Kusabimaru em mãos."));
            return;
        }
        if (p.getCooldownTracker().hasCooldown(KusabiLamina.LAMINA)) {
            p.sendMessage(new TextComponentString("A Mortal Blade ainda está em recarga."));
            return;
        }
        // A troca só pode começar a partir da defesa real da Kusabimaru.
        // O servidor valida o estado; não confia apenas no clique do cliente.
        if (!p.isHandActive() || p.getActiveItemStack().getItem() != KusabiMod.KUSABIMARU
                || p.getHeldItemMainhand().getItem() != KusabiMod.KUSABIMARU
                || d.getBoolean("comboAtivo") || KusabiMod.Postura.quebrada(p)) {
            return;
        }
        int slot = p.inventory.currentItem;
        ItemStack original = p.inventory.getStackInSlot(slot);
        if (original.isEmpty() || original.getItem() != KusabiMod.KUSABIMARU) return;
        // Encerra a animação de bloqueio antes de substituir temporariamente a espada.
        p.stopActiveHand();
        d.setInteger(TROCA_SLOT, slot);
        d.setBoolean("kusabi_mortal_troca_vazia", original.isEmpty());
        d.setTag(TROCA_ORIGINAL, original.writeToNBT(new NBTTagCompound()));
        d.setLong(TROCA_EXPIRA, p.world.getTotalWorldTime() + 200L);
        d.setBoolean(TROCA_USADA, false);
        d.setBoolean(TROCA_ATIVA, true);
        p.inventory.setInventorySlotContents(slot, new ItemStack(KusabiLamina.LAMINA));
        p.inventory.markDirty();
        p.sendMessage(new TextComponentString("Mortal Blade: primeiro corte! Pressione LMB novamente para o segundo golpe."));
        // O primeiro LMB (junto da defesa) já inicia o primeiro corte.
        KusabiCombo.clicar(p, -1);
    }

    static void marcarGolpe(EntityPlayerMP p) {
        if (p.getEntityData().getBoolean(TROCA_ATIVA)) p.getEntityData().setBoolean(TROCA_USADA, true);
    }

    /** Mantém o desbloqueio/equipamento no respawn e devolve a arma guardada antes do clone. */
    static void copiarProgresso(net.minecraft.entity.player.EntityPlayer antigo,
                                net.minecraft.entity.player.EntityPlayer novo) {
        if (antigo instanceof EntityPlayerMP && antigo.getEntityData().getBoolean(TROCA_ATIVA)) {
            restaurar((EntityPlayerMP) antigo);
        }
        NBTTagCompound origem = antigo.getEntityData();
        NBTTagCompound destino = novo.getEntityData();
        destino.setBoolean(DESBLOQUEADA, origem.getBoolean(DESBLOQUEADA));
        destino.setBoolean(EQUIPADA, origem.getBoolean(EQUIPADA));
    }

    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void tick(net.minecraftforge.fml.common.gameevent.TickEvent.PlayerTickEvent e) {
        if (e.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END || e.player.world.isRemote
                || !(e.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.player;
        NBTTagCompound d = p.getEntityData();
        if (!d.getBoolean(TROCA_ATIVA)) return;
        boolean terminou = d.getBoolean(TROCA_USADA) && !d.getBoolean("comboAtivo") && !d.getBoolean("mortalPendente");
        boolean expirou = p.world.getTotalWorldTime() >= d.getLong(TROCA_EXPIRA);
        boolean mudouSlot = p.inventory.currentItem != d.getInteger(TROCA_SLOT);
        if (terminou || expirou || mudouSlot || !p.isEntityAlive()) {
            restaurar(p);
            if (terminou) p.getCooldownTracker().setCooldown(KusabiLamina.LAMINA, RECARGA);
        }
    }

    private static void restaurar(EntityPlayerMP p) {
        NBTTagCompound d = p.getEntityData();
        if (!d.getBoolean(TROCA_ATIVA)) return;
        int slot = d.getInteger(TROCA_SLOT);
        if (slot >= 0 && slot < p.inventory.getSizeInventory()) {
            NBTTagCompound salvo = d.getCompoundTag(TROCA_ORIGINAL);
            ItemStack original = d.getBoolean("kusabi_mortal_troca_vazia")
                    ? ItemStack.EMPTY : new ItemStack(salvo);
            p.inventory.setInventorySlotContents(slot, original);
            p.inventory.markDirty();
        }
        d.setBoolean(TROCA_ATIVA, false);
        d.setBoolean(TROCA_USADA, false);
        d.setBoolean("kusabi_mortal_troca_vazia", false);
        d.removeTag(TROCA_ORIGINAL);
    }

    public static void abrirArvore() {
        Minecraft.getMinecraft().displayGuiScreen(new TelaArvore());
    }

    public static class TelaArvore extends GuiScreen {
        private GuiButton desbloquear;
        private GuiButton equipar;
        @Override public void initGui() {
            int x = width / 2 - 100;
            buttonList.clear();
            desbloquear = new GuiButton(0, x, height / 2 + 8, 200, 20, "Desbloquear — 5 níveis");
            equipar = new GuiButton(1, x, height / 2 + 34, 200, 20, "Equipar Mortal Blade");
            buttonList.add(desbloquear);
            buttonList.add(equipar);
        }
        @Override public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            drawDefaultBackground();
            drawCenteredString(fontRenderer, "ÁRVORE DE HABILIDADES", width / 2, height / 2 - 65, 0xFFFFFF);
            drawCenteredString(fontRenderer, "Técnica especial: Mortal Blade", width / 2, height / 2 - 40, 0xD96A72);
            drawCenteredString(fontRenderer, "Desbloqueio: 5 níveis de experiência", width / 2, height / 2 - 20, 0xAAAAAA);
            drawCenteredString(fontRenderer, "Ativação: RMB + LMB | Segundo golpe: LMB novamente", width / 2, height / 2 - 7, 0xAAAAAA);
            drawCenteredString(fontRenderer, "Recarga: 15 segundos", width / 2, height / 2 + 7, 0xAAAAAA);
            super.drawScreen(mouseX, mouseY, partialTicks);
        }
        @Override protected void actionPerformed(GuiButton button) {
            if (KusabiExtras.rede != null) KusabiExtras.rede.sendToServer(new Acao(button.id));
        }
        @Override public boolean doesGuiPauseGame() { return false; }
    }
}
