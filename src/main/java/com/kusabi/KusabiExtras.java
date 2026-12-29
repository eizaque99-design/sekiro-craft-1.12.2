package com.kusabi;

import io.netty.buffer.ByteBuf;
import net.minecraft.advancements.Advancement;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumHand;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/** Lado do servidor: sincronizacao, recuperacao de postura e conquista. */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiExtras {
    // Ajustes (por tick; 20 ticks = 1 segundo)
    static final float RECUPERA_NORMAL = 0.30F;     // 6 por segundo
    static final float RECUPERA_DEFENDENDO = 1.50F; // 30 por segundo
    static final int PAUSA_APOS_GOLPE = 20;

    static SimpleNetworkWrapper rede;

    static void registrarRede() {
        rede = NetworkRegistry.INSTANCE.newSimpleChannel(KusabiMod.ID);
        rede.registerMessage(Receber.class, Estado.class, 0, Side.CLIENT);
        rede.registerMessage(KusabiCombo.ReceberClique.class, KusabiCombo.Clique.class, 1, Side.SERVER);
        rede.registerMessage(KusabiCombo.ReceberGolpe.class, KusabiCombo.Golpe.class, 2, Side.CLIENT);
        rede.registerMessage(KusabiMovimento.ReceberPedido.class, KusabiMovimento.Pedido.class, 3, Side.SERVER);
        rede.registerMessage(KusabiMovimento.ReceberAviso.class, KusabiMovimento.Aviso.class, 4, Side.CLIENT);
        rede.registerMessage(ReceberBraco.class, BracoEstado.class, 5, Side.CLIENT);
        rede.registerMessage(KusabiHabilidades.ReceberAcao.class, KusabiHabilidades.Acao.class, 6, Side.SERVER);
    }

    public static class Estado implements IMessage {
        int id;
        float postura;
        boolean quebrada;
        int okami; // -1 = nao informado, 0 = nao, 1 = sim

        public Estado() {}

        Estado(EntityLivingBase ent, int okami) {
            this.id = ent.getEntityId();
            this.postura = KusabiMod.Postura.get(ent);
            this.quebrada = KusabiMod.Postura.quebrada(ent);
            this.okami = okami;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeFloat(postura);
            b.writeBoolean(quebrada);
            b.writeInt(okami);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            id = b.readInt();
            postura = b.readFloat();
            quebrada = b.readBoolean();
            okami = b.readInt();
        }
    }

    public static class Receber implements IMessageHandler<Estado, IMessage> {
        @Override
        public IMessage onMessage(Estado m, MessageContext ctx) {
            KusabiCliente.receber(m);
            return null;
        }
    }

    @SubscribeEvent
    public static void sincronizar(LivingEvent.LivingUpdateEvent e) {
        EntityLivingBase ent = e.getEntityLiving();
        if (ent.world.isRemote) return;
        float postura = KusabiMod.Postura.get(ent);
        boolean quebrada = KusabiMod.Postura.quebrada(ent);
        float marca = quebrada ? -1F : postura;
        if (marca == ent.getEntityData().getFloat("enviado")) return;
        ent.getEntityData().setFloat("enviado", marca);
        Estado m = new Estado(ent, -1);
        rede.sendToAllTracking(m, ent);
        if (ent instanceof EntityPlayerMP) rede.sendTo(m, (EntityPlayerMP) ent);
    }

    @SubscribeEvent
    public static void comecarAVer(PlayerEvent.StartTracking e) {
        Entity alvo = e.getTarget();
        if (alvo instanceof EntityLivingBase && e.getEntityPlayer() instanceof EntityPlayerMP) {
            rede.sendTo(new Estado((EntityLivingBase) alvo, -1), (EntityPlayerMP) e.getEntityPlayer());
        }
    }

    @SubscribeEvent
    public static void tickDoJogador(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.world.isRemote) return;
        EntityPlayer p = e.player;
        recuperar(p);
        bloquearSegundaMao(p);
        if (p instanceof EntityPlayerMP && p.ticksExisted % 10 == 0) {
            EntityPlayerMP mp = (EntityPlayerMP) p;
            boolean okami = conquista(mp);
            entregarProtheseSeLiberada(mp);
            rede.sendTo(new Estado(p, okami ? 1 : 0), mp);
        }
    }

    static void recuperar(EntityPlayer p) {
        float atual = KusabiMod.Postura.get(p);
        int pausa = p.getEntityData().getInteger("pausaPostura");
        if (atual > p.getEntityData().getFloat("posturaAntes")) pausa = PAUSA_APOS_GOLPE;
        if (pausa > 0) {
            pausa--;
        } else if (atual > 0 && !KusabiMod.Postura.quebrada(p)) {
            boolean defendendo = p.isHandActive()
                    && p.getActiveItemStack().getItem() == KusabiMod.KUSABIMARU;
            atual = Math.max(0F, atual - (defendendo ? RECUPERA_DEFENDENDO : RECUPERA_NORMAL));
            p.getEntityData().setFloat("postura", atual);
        }
        p.getEntityData().setInteger("pausaPostura", pausa);
        p.getEntityData().setFloat("posturaAntes", atual);
    }

    /** Concede a conquista a quem tem a espada e informa se ja foi desbloqueada. */
    static boolean conquista(EntityPlayerMP p) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "okami"));
        if (a == null) return false;
        if (p.getAdvancements().getProgress(a).isDone()) return true;
        for (int i = 0; i < p.inventory.getSizeInventory(); i++) {
            ItemStack s = p.inventory.getStackInSlot(i);
            if (s.getItem() == KusabiMod.KUSABIMARU) {
                p.getAdvancements().grantCriterion(a, "obter");
                return true;
            }
        }
        return false;
    }


    /**
     * Sem o antebraco, a mao secundaria fica indisponivel. Se algum caminho do
     * inventario ainda conseguir colocar um item nela, devolvemos o proprio
     * ItemStack ao inventario (sem reconstruir a pilha e sem perder NBT).
     */
    private static void bloquearSegundaMao(EntityPlayer p) {
        if (!p.getEntityData().getBoolean(DADO_BRACO)
                || p.getEntityData().getBoolean(DADO_PROTESE)) return;

        ItemStack stack = p.inventory.offHandInventory.get(0);
        if (stack.isEmpty()) return;

        // Retira primeiro da mao secundaria para que exista apenas uma copia.
        p.inventory.offHandInventory.set(0, ItemStack.EMPTY);

        // O metodo insere o proprio stack e reduz sua quantidade conforme couber.
        // Se houver espaço parcial ou nenhum espaço, o restante continua no stack.
        boolean inserido = p.inventory.addItemStackToInventory(stack);
        if (!inserido && !stack.isEmpty()) {
            // O drop é o fallback vanilla para o restante que não coube.
            p.dropItem(stack, false);
        }
    }

    @SubscribeEvent
    public static void impedirUsoDaSegundaMao(PlayerInteractEvent e) {
        EntityPlayer p = e.getEntityPlayer();
        if (!p.world.isRemote && p.getEntityData().getBoolean(DADO_BRACO)
                && !p.getEntityData().getBoolean(DADO_PROTESE)
                && e.getHand() == EnumHand.OFF_HAND) {
            e.setCanceled(true);
        }
    }

    // ---------------- Consequencia permanente: SEKIRO ----------------
    private static final String DADO_BRACO = "kusabi_sekiro_braco";
    private static final String DADO_PENDENTE = "kusabi_sekiro_pendente";
    private static final String DADO_PROTESE = "kusabi_sekiro_protese";
    private static final String DADO_PROTESE_ENTREGUE = "kusabi_sekiro_protese_entregue";

    private static boolean semAntebraco(EntityPlayer p) {
        return p.getEntityData().getBoolean(DADO_BRACO)
                && !p.getEntityData().getBoolean(DADO_PROTESE);
    }

    /** Entrega uma única prótese depois que SEKIRO foi realmente desbloqueada. */
    private static void entregarProtheseSeLiberada(EntityPlayerMP p) {
        if (!p.getEntityData().getBoolean(DADO_BRACO)
                || p.getEntityData().getBoolean(DADO_PROTESE)
                || p.getEntityData().getBoolean(DADO_PROTESE_ENTREGUE)
                || !temSekiro(p)) return;

        ItemStack item = new ItemStack(KusabiMod.PROTESE_SHINOBI, 1);
        if (!p.inventory.addItemStackToInventory(item) && !item.isEmpty()) {
            p.dropItem(item, false);
        }
        p.getEntityData().setBoolean(DADO_PROTESE_ENTREGUE, true);
        p.sendMessage(new net.minecraft.util.text.TextComponentString(
                "Você recebeu a Prótese Shinobi. Use-a para revestir seu braço com a prótese de madeira."));
    }

    static boolean podeInstalarProthese(EntityPlayer p) {
        return p instanceof EntityPlayerMP && temSekiro((EntityPlayerMP) p);
    }

    private static boolean temSekiro(EntityPlayerMP p) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "sekiro"));
        return a != null && p.getAdvancements().getProgress(a).isDone();
    }

    /** Pacote visual: informa todos os clientes que estao vendo este jogador. */
    public static class BracoEstado implements IMessage {
        int id;
        boolean semAntebraco;
        boolean protese;

        public BracoEstado() {}

        BracoEstado(int id, boolean semAntebraco, boolean protese) {
            this.id = id;
            this.semAntebraco = semAntebraco;
            this.protese = protese;
        }

        @Override
        public void toBytes(ByteBuf b) {
            b.writeInt(id);
            b.writeBoolean(semAntebraco);
            b.writeBoolean(protese);
        }

        @Override
        public void fromBytes(ByteBuf b) {
            id = b.readInt();
            semAntebraco = b.readBoolean();
            protese = b.readBoolean();
        }
    }

    public static class ReceberBraco implements IMessageHandler<BracoEstado, IMessage> {
        @Override
        public IMessage onMessage(BracoEstado m, MessageContext ctx) {
            KusabiCliente.receberBraco(m.id, m.semAntebraco, m.protese);
            return null;
        }
    }

    /** Marca a primeira morte que acontece depois de o jogador obter Ōkami. */
    @SubscribeEvent
    public static void aoMorrer(LivingDeathEvent e) {
        if (e.getEntityLiving().world.isRemote
                || !(e.getEntityLiving() instanceof EntityPlayerMP)) return;

        EntityPlayerMP p = (EntityPlayerMP) e.getEntityLiving();
        if (p.getEntityData().getBoolean(DADO_BRACO)
                || p.getEntityData().getBoolean(DADO_PENDENTE)) return;

        if (temOkami(p)) {
            p.getEntityData().setBoolean(DADO_PENDENTE, true);
        }
    }

    /** Copia o estado para a nova entidade de jogador criada apos a morte. */
    @SubscribeEvent
    public static void clonarJogador(PlayerEvent.Clone e) {
        if (e.getEntityPlayer().world.isRemote) return;

        EntityPlayer antigo = e.getOriginal();
        EntityPlayer novo = e.getEntityPlayer();
        KusabiHabilidades.copiarProgresso(antigo, novo);
        boolean perdeu = antigo.getEntityData().getBoolean(DADO_BRACO);
        boolean pendente = e.isWasDeath()
                && antigo.getEntityData().getBoolean(DADO_PENDENTE);
        boolean protese = antigo.getEntityData().getBoolean(DADO_PROTESE);
        boolean entregue = antigo.getEntityData().getBoolean(DADO_PROTESE_ENTREGUE);

        novo.getEntityData().setBoolean(DADO_BRACO, perdeu || pendente);
        novo.getEntityData().setBoolean(DADO_PROTESE, protese);
        novo.getEntityData().setBoolean(DADO_PROTESE_ENTREGUE, entregue);
        novo.getEntityData().setBoolean(DADO_PENDENTE, false);
    }

    /** Apos o respawn, concede a conquista e sincroniza o modelo com os clientes. */
    @SubscribeEvent
    public static void aposRenascer(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent e) {
        if (e.player.world.isRemote || !(e.player instanceof EntityPlayerMP)) return;
        EntityPlayerMP p = (EntityPlayerMP) e.player;
        if (!p.getEntityData().getBoolean(DADO_BRACO)) return;

        concederSekiro(p);
        sincronizarBraco(p);
    }

    /** Jogadores que entram depois tambem recebem o estado persistente. */
    @SubscribeEvent
    public static void aoEntrar(net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent e) {
        if (e.player.world.isRemote || !(e.player instanceof EntityPlayerMP)) return;
        sincronizarBraco((EntityPlayerMP) e.player);
    }

    /** Envia o estado quando outro cliente comeca a rastrear este jogador. */
    static void sincronizarBraco(EntityPlayer p) {
        if (!(p instanceof EntityPlayerMP)) return;
        EntityPlayerMP mp = (EntityPlayerMP) p;
        BracoEstado m = new BracoEstado(mp.getEntityId(), semAntebraco(mp),
                mp.getEntityData().getBoolean(DADO_PROTESE));
        rede.sendToAllTracking(m, mp);
        rede.sendTo(m, mp);
    }

    @SubscribeEvent
    public static void rastrearJogador(PlayerEvent.StartTracking e) {
        if (!(e.getTarget() instanceof EntityPlayerMP)
                || !(e.getEntityPlayer() instanceof EntityPlayerMP)) return;
        EntityPlayerMP alvo = (EntityPlayerMP) e.getTarget();
        EntityPlayerMP observador = (EntityPlayerMP) e.getEntityPlayer();
        rede.sendTo(new BracoEstado(alvo.getEntityId(), semAntebraco(alvo),
                alvo.getEntityData().getBoolean(DADO_PROTESE)), observador);
    }

    private static boolean temOkami(EntityPlayerMP p) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "okami"));
        return a != null && p.getAdvancements().getProgress(a).isDone();
    }

    private static void concederSekiro(EntityPlayerMP p) {
        Advancement a = p.getServer().getAdvancementManager()
                .getAdvancement(new ResourceLocation(KusabiMod.ID, "sekiro"));
        if (a != null && !p.getAdvancements().getProgress(a).isDone()) {
            p.getAdvancements().grantCriterion(a, "renascer");
        }
    }
}
