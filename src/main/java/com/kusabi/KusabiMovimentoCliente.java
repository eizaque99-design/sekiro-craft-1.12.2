package com.kusabi;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovementInput;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.client.event.InputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import org.lwjgl.input.Keyboard;

/** Shift: toque = dash, segurar = correr. Tambem salto, controle no ar e poses. */
@Mod.EventBusSubscriber(value = Side.CLIENT, modid = KusabiMod.ID)
public class KusabiMovimentoCliente {
    // Ajustes
    static final int DASH_TICKS = 6;
    static final int DASH_ESPERA = 14;          // recarga (ticks)
    static final double DASH_FORCA = 0.95D;
    static final double SALTO_EXTRA = 0.13D;    // altura aproximada: 2 blocos
    static final float CONTROLE_NO_AR = 0.012F;
    static final float INCLINA_CORRIDA = 30F;   // graus do corpo para a frente

    private static KeyBinding teclaAgachar;
    private static boolean shiftAntes, correndo, dashNoAr;
    private static int dashResta, dashRecarga;
    private static double dashX, dashZ;

    private static final class Estado {
        boolean correndo;
        int inicioDash = -100;
        float angulo;      // direcao do dash em relacao ao corpo
        float corrida;     // 0 a 1, para transicao suave
    }

    private static final Map<Integer, Estado> estados = new HashMap<>();

    static void iniciar() {
        teclaAgachar = new KeyBinding("key.kusabi.agachar", Keyboard.KEY_Z, "key.categories.kusabi");
        ClientRegistry.registerKeyBinding(teclaAgachar);
    }

    private static Estado estado(int id) {
        Estado s = estados.get(id);
        if (s == null) estados.put(id, s = new Estado());
        return s;
    }

    static void receber(final int id, final int tipo, final float angulo) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.addScheduledTask(() -> {
            Entity ent = mc.world == null ? null : mc.world.getEntityByID(id);
            if (ent == null) return;
            Estado s = estado(id);
            if (tipo == KusabiMovimento.DASH) {
                s.inicioDash = ent.ticksExisted;
                s.angulo = angulo;
            } else {
                s.correndo = tipo == KusabiMovimento.CORRER;
            }
        });
    }

    /** Na agua, voando, montado ou na escada o Shift continua normal. */
    private static boolean usaShiftNovo(EntityPlayer p) {
        return KusabiCliente.ehOkami() && !p.capabilities.isFlying && !p.isInWater()
                && !p.isInLava() && !p.isRiding() && !p.isOnLadder() && !p.isElytraFlying();
    }

    @SubscribeEvent
    public static void entrada(InputUpdateEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer p = e.getEntityPlayer();
        if (!usaShiftNovo(p)) {
            shiftAntes = false;
            correr(false);
            return;
        }
        MovementInput in = e.getMovementInput();
        boolean shift = mc.gameSettings.keyBindSneak.isKeyDown();
        boolean agachar = teclaAgachar.isKeyDown();

        // desfaz o agachamento do Shift
        float frente = (in.forwardKeyDown ? 1F : 0F) - (in.backKeyDown ? 1F : 0F);
        float lado = (in.leftKeyDown ? 1F : 0F) - (in.rightKeyDown ? 1F : 0F);
        in.sneak = agachar;
        in.moveForward = agachar ? frente * 0.3F : frente;
        in.moveStrafe = agachar ? lado * 0.3F : lado;

        boolean livre = !agachar && !p.isHandActive() && !KusabiMod.Postura.quebrada(p)
                && !KusabiBracoCliente.caido(p);
        if (shift && !shiftAntes && livre && dashRecarga <= 0 && (p.onGround || !dashNoAr)) {
            dash(p, frente, lado);
        }
        shiftAntes = shift;
        correr(shift && livre && dashResta <= 0 && (frente != 0 || lado != 0));
    }

    private static void correr(boolean novo) {
        if (novo == correndo) return;
        correndo = novo;
        KusabiExtras.rede.sendToServer(new KusabiMovimento.Pedido(
                novo ? KusabiMovimento.CORRER : KusabiMovimento.PARAR, 0F));
    }

    private static void dash(EntityPlayer p, float frente, float lado) {
        if (frente == 0 && lado == 0) frente = 1F;
        // angulo em graus: 0 = frente, positivo = direita
        float angulo = (float) Math.toDegrees(MathHelper.atan2(-lado, frente));
        float yaw = (p.rotationYaw + angulo) * 0.017453292F;
        dashX = -MathHelper.sin(yaw);
        dashZ = MathHelper.cos(yaw);
        dashResta = DASH_TICKS;
        dashRecarga = DASH_ESPERA;
        if (!p.onGround) dashNoAr = true;
        KusabiExtras.rede.sendToServer(new KusabiMovimento.Pedido(KusabiMovimento.DASH, angulo));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayerSP p = mc.player;
        if (p == null) {
            estados.clear();
            correndo = shiftAntes = false;
            dashResta = dashRecarga = 0;
            return;
        }
        if (mc.isGamePaused()) return;
        if (e.phase == TickEvent.Phase.START) {
            // empurrao antes do movimento; as colisoes normais impedem atravessar blocos
            if (dashResta > 0) {
                double forca = DASH_FORCA * (dashResta > 3 ? 1D : 0.55D);
                p.motionX = dashX * forca;
                p.motionZ = dashZ * forca;
                if (!p.onGround) p.motionY = Math.max(p.motionY, 0D);
                if (--dashResta == 0) {
                    p.motionX *= 0.4D;
                    p.motionZ *= 0.4D;
                }
            }
            return;
        }
        if (dashRecarga > 0) dashRecarga--;
        if (p.onGround) dashNoAr = false;
        if (usaShiftNovo(p) && !p.onGround) {
            p.moveRelative(p.moveStrafing, 0F, p.moveForward, CONTROLE_NO_AR);
        }
        for (Map.Entry<Integer, Estado> par : estados.entrySet()) {
            Estado s = par.getValue();
            float meta = s.correndo ? 1F : 0F;
            s.corrida += (meta - s.corrida) * 0.3F;
        }
    }

    @SubscribeEvent
    public static void salto(LivingEvent.LivingJumpEvent e) {
        if (e.getEntityLiving().world.isRemote && e.getEntityLiving() == Minecraft.getMinecraft().player
                && KusabiCliente.ehOkami()) {
            e.getEntityLiving().motionY += SALTO_EXTRA;
        }
    }

    // ---------------- Poses ----------------
    private static boolean empurrado;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void antesDoCorpo(RenderPlayerEvent.Pre e) {
        EntityPlayer ent = e.getEntityPlayer();
        Estado s = estados.get(ent.getEntityId());
        empurrado = false;
        if (s == null || KusabiAnim.atacando(ent)) return;
        float parcial = e.getPartialRenderTick();
        float passou = ent.ticksExisted + parcial - s.inicioDash;
        // inclinacao: sobe e desce durante o dash
        float dash = passou >= 0 && passou < 9F ? MathHelper.sin((float) Math.PI * passou / 9F) : 0F;
        if (dash <= 0F && s.corrida < 0.02F) return;

        float yaw = ent.prevRenderYawOffset
                + MathHelper.wrapDegrees(ent.renderYawOffset - ent.prevRenderYawOffset) * parcial;
        float direcao = dash > 0F ? s.angulo : 0F;
        float inclina = dash > 0F ? 30F * dash : INCLINA_CORRIDA * s.corrida;

        empurrado = true;
        GlStateManager.pushMatrix();
        GlStateManager.translate(e.getX(), e.getY() + 0.7D, e.getZ());
        GlStateManager.rotate(-yaw - direcao, 0F, 1F, 0F);
        GlStateManager.rotate(inclina, 1F, 0F, 0F);
        GlStateManager.rotate(yaw + direcao, 0F, 1F, 0F);
        GlStateManager.translate(-e.getX(), -e.getY() - 0.7D, -e.getZ());
    }

    @SubscribeEvent
    public static void depoisDoCorpo(RenderPlayerEvent.Post e) {
        if (empurrado) GlStateManager.popMatrix();
        empurrado = false;
    }

    /** Bracos e pernas durante a corrida (chamado pelo modelo quando nao ha ataque). */
    static void posar(ModelBiped m, KusabiEsqueleto.Juntas j, Entity ent,
                      float balanco, float forca, float idade) {
        Estado s = estados.get(ent.getEntityId());
        if (s == null) return;
        // dash: joelhos e cotovelos recolhidos
        float passou = idade - s.inicioDash;
        if (passou >= 0F && passou < 9F) {
            float d = MathHelper.sin((float) Math.PI * passou / 9F);
            KusabiEsqueleto.Juntas.dobrar(j.joelhoD, 1.1F, d);
            KusabiEsqueleto.Juntas.dobrar(j.joelhoE, 0.7F, d);
            KusabiEsqueleto.Juntas.dobrar(j.cotoveloD, -0.7F, d);
            KusabiEsqueleto.Juntas.dobrar(j.cotoveloE, -0.9F, d);
            m.bipedRightLeg.rotateAngleX += (-0.8F - m.bipedRightLeg.rotateAngleX) * d;
            m.bipedLeftLeg.rotateAngleX += (0.5F - m.bipedLeftLeg.rotateAngleX) * d;
        }
        if (s.corrida < 0.02F) return;
        if (ent instanceof EntityPlayer && ((EntityPlayer) ent).isHandActive()) return;
        // pose de velocista: corpo a frente, bracos esticados para tras, passada baixa
        float c = s.corrida;
        float f = Math.min(1F, forca);
        float passo = MathHelper.cos(balanco * 0.6662F) * f;
        float onda = MathHelper.sin(balanco * 0.6662F) * f;
        float inclina = (float) Math.toRadians(INCLINA_CORRIDA);

        puxar(m.bipedRightArm, 0.90F + passo * 0.08F, 0F, 0.22F, c);
        puxar(m.bipedLeftArm, 0.90F - passo * 0.08F, 0F, -0.22F, c);
        // o corpo inteiro inclina, entao as pernas compensam para ficarem embaixo
        puxar(m.bipedRightLeg, passo * 0.95F - inclina, 0F, 0F, c);
        puxar(m.bipedLeftLeg, -passo * 0.95F - inclina, 0F, 0F, c);
        m.bipedHead.rotateAngleX -= inclina * c;     // olhar continua para a frente
        m.bipedHeadwear.rotateAngleX = m.bipedHead.rotateAngleX;

        KusabiEsqueleto.Juntas.dobrar(j.cotoveloD, -0.15F, c);
        KusabiEsqueleto.Juntas.dobrar(j.cotoveloE, -0.15F, c);
        // joelho dobra pouco: o pe nao chega perto das costas
        KusabiEsqueleto.Juntas.dobrar(j.joelhoD, 0.15F + Math.max(0F, onda) * 0.60F, c);
        KusabiEsqueleto.Juntas.dobrar(j.joelhoE, 0.15F + Math.max(0F, -onda) * 0.60F, c);
    }

    private static void puxar(ModelRenderer parte, float x, float y, float z, float peso) {
        parte.rotateAngleX += (x - parte.rotateAngleX) * peso;
        parte.rotateAngleY += (y - parte.rotateAngleY) * peso;
        parte.rotateAngleZ += (z - parte.rotateAngleZ) * peso;
    }
}
