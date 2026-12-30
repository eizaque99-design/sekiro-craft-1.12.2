package com.kusabi;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.MovementInput;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;
import net.minecraftforge.fml.relauncher.Side;

/** Lado do cliente: queda (controle e animacao) e quem esta sem o braco. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiBracoCliente {
    private static final Set<Integer> semBraco = new HashSet<>();
    private static final Map<Integer, int[]> quedas = new HashMap<>(); // {passou, total}

    static void receber(final int id, final boolean sem, final int queda) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            if (sem) semBraco.add(id);
            else semBraco.remove(id);
            if (queda > 0) quedas.put(id, new int[]{0, queda});
            else quedas.remove(id);
        });
    }

    static boolean semBraco(Entity e) {
        return semBraco.contains(e.getEntityId());
    }

    static boolean caido(Entity e) {
        return quedas.containsKey(e.getEntityId());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.isGamePaused()) return;
        if (mc.player != null && semBraco(mc.player)) mc.player.setPrimaryHand(EnumHandSide.RIGHT);
        quedas.values().removeIf(q -> ++q[0] >= q[1]);
    }

    @SubscribeEvent
    public static void sair(FMLNetworkEvent.ClientDisconnectionFromServerEvent e) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            semBraco.clear();
            quedas.clear();
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void entrada(InputUpdateEvent e) {
        if (!caido(e.getEntityPlayer())) return;
        MovementInput in = e.getMovementInput();
        in.moveForward = in.moveStrafe = 0F;
        in.jump = in.sneak = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void clique(MouseEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null && mc.currentScreen == null && e.isButtonstate() && e.getButton() >= 0
                && caido(mc.player)) {
            e.setCanceled(true);
        }
    }

    /** 0 = em pe, 1 = no chao. Desequilibra, cai, fica um instante e levanta devagar. */
    private static float queda(Entity e, float parcial) {
        int[] q = quedas.get(e.getEntityId());
        if (q == null) return 0F;
        float t = (q[0] + parcial) / q[1];
        float f = t < 0.25F ? t / 0.25F : t < 0.6F ? 1F : 1F - (t - 0.6F) / 0.4F;
        f = MathHelper.clamp(f, 0F, 1F);
        return f * f * (3F - 2F * f);
    }

    /** Joelhos, pernas e braco da espada apoiando durante a queda. */
    static void posar(ModelBiped m, KusabiEsqueleto.Juntas j, Entity ent, float idade) {
        if (idade == 0F) return;
        float f = queda(ent, idade - ent.ticksExisted);
        if (f <= 0F) return;
        KusabiEsqueleto.Juntas.dobrar(j.joelhoD, 1.6F, f);
        KusabiEsqueleto.Juntas.dobrar(j.joelhoE, 1.1F, f);
        KusabiEsqueleto.Juntas.dobrar(j.cotoveloD, -0.5F, f);
        m.bipedRightLeg.rotateAngleX += (0.1F - m.bipedRightLeg.rotateAngleX) * f;
        m.bipedLeftLeg.rotateAngleX += (-1.1F - m.bipedLeftLeg.rotateAngleX) * f;
        m.bipedRightArm.rotateAngleX += (-0.9F - m.bipedRightArm.rotateAngleX) * f;
        m.bipedRightArm.rotateAngleZ += (0.3F - m.bipedRightArm.rotateAngleZ) * f;
    }

    // ---------------- Corpo inteiro ----------------
    private static boolean empurrado;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void antesDoCorpo(RenderPlayerEvent.Pre e) {
        EntityPlayer p = e.getEntityPlayer();
        float parcial = e.getPartialRenderTick();
        float f = queda(p, parcial);
        empurrado = f > 0F;
        if (!empurrado) return;
        float yaw = p.prevRenderYawOffset
                + MathHelper.wrapDegrees(p.renderYawOffset - p.prevRenderYawOffset) * parcial;
        GlStateManager.pushMatrix();
        GlStateManager.translate(e.getX(), e.getY() + 0.7D - 0.4D * f, e.getZ());
        GlStateManager.rotate(-yaw, 0F, 1F, 0F);
        GlStateManager.rotate(45F * f, 1F, 0F, 0F);
        GlStateManager.rotate(yaw, 0F, 1F, 0F);
        GlStateManager.translate(-e.getX(), -e.getY() - 0.7D, -e.getZ());
    }

    @SubscribeEvent
    public static void depoisDoCorpo(RenderPlayerEvent.Post e) {
        if (empurrado) GlStateManager.popMatrix();
        empurrado = false;
    }
}
