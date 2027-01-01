package com.kusabi;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.*;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BossInfo;
import net.minecraft.world.BossInfoServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

/** Chained Ogre: guardiao do castelo. Usa o mesmo sistema de postura dos outros mobs. */
public class KusabiOgro extends EntityMob {
    public static final int NADA = 0, ESMAGAR = 1, VARRER = 2, AGARRAR = 3;
    static final int[] DURACAO = {0, 60, 44, 70};
    static final int[] IMPACTO = {0, 36, 24, 28};
    static final float DANO_PESADO = 12F, DANO_COMUM = 6F;

    private static final DataParameter<Integer> ATAQUE =
            EntityDataManager.createKey(KusabiOgro.class, DataSerializers.VARINT);

    /** Verdadeiro so durante o dano do golpe pesado. */
    boolean golpePesado;
    private int tempoAtaque, descanso;
    private EntityPlayerMP preso;          // jogador agarrado
    private static final int ARREMESSO = 52;
    int ataqueCliente; // ticks do ataque atual, para a animacao

    private final BossInfoServer barra = new BossInfoServer(getDisplayName(),
            BossInfo.Color.RED, BossInfo.Overlay.PROGRESS);

    public KusabiOgro(World world) {
        super(world);
        setSize(2.3F, 4.7F);
        experienceValue = 80;
        stepHeight = 1F;
    }

    @Mod.EventBusSubscriber(modid = KusabiMod.ID)
    public static class Registro {
        @SubscribeEvent
        public static void entidades(RegistryEvent.Register<EntityEntry> e) {
            e.getRegistry().register(EntityEntryBuilder.create()
                    .entity(KusabiOgro.class)
                    .id(new ResourceLocation(KusabiMod.ID, "ogro"), 1)
                    .name("kusabi.ogro")
                    .tracker(80, 3, true)
                    .factory(KusabiOgro::new)
                    .egg(0x8A6A55, 0x333333)
                    .build());
        }
    }

    static void invocar(World w, BlockPos pos) {
        KusabiOgro o = new KusabiOgro(w);
        o.setLocationAndAngles(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0F, 0F);
        o.setHomePosAndDistance(pos, 24);
        o.enablePersistence();
        w.spawnEntity(o);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(ATAQUE, NADA);
    }

    int ataque() {
        return dataManager.get(ATAQUE);
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> chave) {
        super.notifyDataManagerChange(chave);
        if (ATAQUE.equals(chave)) ataqueCliente = 0;
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, true));
        tasks.addTask(5, new EntityAIMoveTowardsRestriction(this, 0.8D));
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 16F));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(200D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.24D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(28D);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(1D);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6D);
    }

    /** A IA chama quando esta perto: em vez de dano imediato, comeca um golpe com aviso. */
    @Override
    public boolean attackEntityAsMob(net.minecraft.entity.Entity alvo) {
        if (ataque() != NADA || descanso > 0 || KusabiMod.Postura.quebrada(this)) return false;
        int sorte = rand.nextInt(10);
        dataManager.set(ATAQUE, sorte < 3 ? ESMAGAR : sorte < 5 ? AGARRAR : VARRER);
        preso = null;
        tempoAtaque = 0;
        playSound(SoundEvents.ENTITY_IRONGOLEM_HURT, 1.5F, 0.5F);
        return false;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) {
            if (ataque() != NADA) ataqueCliente++;
            return;
        }
        barra.setPercent(getHealth() / getMaxHealth());
        if (descanso > 0) descanso--;
        int a = ataque();
        if (a == NADA) return;
        if (KusabiMod.Postura.quebrada(this) || !isEntityAlive()) { // postura quebrada interrompe
            preso = null;
            dataManager.set(ATAQUE, NADA);
            return;
        }
        getNavigator().clearPath();
        motionX *= 0.5D;
        motionZ *= 0.5D;
        EntityLivingBase alvo = getAttackTarget();
        if (alvo != null && tempoAtaque < IMPACTO[a] - 6) faceEntity(alvo, 15F, 15F);
        renderYawOffset = rotationYaw = rotationYawHead;
        tempoAtaque++;
        if (tempoAtaque == IMPACTO[a]) {
            if (a == AGARRAR) agarrar();
            else golpear(a);
        }
        if (preso != null) segurar();
        if (tempoAtaque >= DURACAO[a]) {
            dataManager.set(ATAQUE, NADA);
            descanso = 20;
        }
    }

    /** Pega o jogador a frente. Nao ha defesa nem parry: so sair do alcance. */
    private void agarrar() {
        double fx = -Math.sin(Math.toRadians(rotationYaw)), fz = Math.cos(Math.toRadians(rotationYaw));
        double melhor = 5.5D;
        for (EntityPlayer p : world.getEntitiesWithinAABB(EntityPlayer.class,
                getEntityBoundingBox().grow(5D, 1D, 5D))) {
            if (!(p instanceof EntityPlayerMP) || p.isCreative() || p.isSpectator() || !p.isEntityAlive()) continue;
            double dx = p.posX - posX, dz = p.posZ - posZ, dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < melhor && (dist < 0.5D || (dx * fx + dz * fz) / dist > 0.5D)) {
                preso = (EntityPlayerMP) p;
                melhor = dist;
            }
        }
        if (preso != null) playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK, 2F, 0.5F);
    }

    /** Levanta o jogador na frente do Ogro e, no fim, arremessa. */
    private void segurar() {
        if (!preso.isEntityAlive() || preso.world != world) {
            preso = null;
            return;
        }
        double fx = -Math.sin(Math.toRadians(rotationYaw)), fz = Math.cos(Math.toRadians(rotationYaw));
        double sobe = net.minecraft.util.math.MathHelper.clamp((tempoAtaque - 30) / 16D, 0D, 1D);
        preso.fallDistance = 0F;
        if (tempoAtaque < ARREMESSO) {
            preso.connection.setPlayerLocation(posX + fx * 2.6D, posY + 1.4D + 2.4D * sobe,
                    posZ + fz * 2.6D, rotationYaw + 180F, 10F);
            return;
        }
        // sem atacante na fonte de dano: nao da para bloquear
        preso.attackEntityFrom(new DamageSource("kusabiArremesso"), 8F);
        preso.motionX = fx * 2.4D;
        preso.motionY = 0.85D;
        preso.motionZ = fz * 2.4D;
        preso.velocityChanged = true;
        playSound(SoundEvents.ENTITY_IRONGOLEM_ATTACK, 2F, 0.7F);
        preso = null;
    }

    private void golpear(int tipo) {
        double fx = -Math.sin(Math.toRadians(rotationYaw)), fz = Math.cos(Math.toRadians(rotationYaw));
        for (EntityPlayer p : world.getEntitiesWithinAABB(EntityPlayer.class,
                getEntityBoundingBox().grow(5.5D, 1D, 5.5D))) {
            double dx = p.posX - posX, dz = p.posZ - posZ, dist = Math.sqrt(dx * dx + dz * dz);
            double frente = dist < 0.01D ? 1D : (dx * fx + dz * fz) / dist;
            // VARRER agora e o pisao (em volta); ESMAGAR bate as duas maos na frente
            if (tipo == ESMAGAR ? dist > 6.5D || frente < 0.5D : dist > 4.5D) continue;
            golpePesado = tipo == ESMAGAR;
            if (p.attackEntityFrom(DamageSource.causeMobDamage(this),
                    golpePesado ? DANO_PESADO : DANO_COMUM)) {
                p.knockBack(this, golpePesado ? 1.2F : 0.6F, -dx, -dz);
                p.velocityChanged = true;
            }
            golpePesado = false;
        }
        // o cenario sofre junto: cratera na frente ou em volta dos pes
        if (tipo == ESMAGAR) destruir(posX + fx * 3.6D, posZ + fz * 3.6D, 4.8D, 4);
        else destruir(posX, posZ, 4.0D, 2);
        if (tipo == VARRER && world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_DUST, posX, posY + 0.2D, posZ,
                    60, 1.8D, 0.1D, 1.8D, 0.15D,
                    net.minecraft.block.Block.getStateId(Blocks.DIRT.getDefaultState()));
            playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.7F, 1.1F);
        }
        if (tipo == ESMAGAR && world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.BLOCK_DUST,
                    posX + fx * 3.6D, posY + 0.2D, posZ + fz * 3.6D, 60, 1.7D, 0.1D, 1.7D, 0.1D,
                    net.minecraft.block.Block.getStateId(Blocks.DIRT.getDefaultState()));
            playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 0.8F, 0.6F);
        }
    }

    /**
     * Quebra blocos no raio do impacto e joga alguns pedacos para o alto.
     * Respeita a regra mobGriefing e poupa baus, liquidos e blocos muito duros.
     */
    private void destruir(double cx, double cz, double raio, int altura) {
        if (!KusabiConfig.ogroDestroi
                || !net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this)) return;
        int chao = net.minecraft.util.math.MathHelper.floor(posY + 0.1D);
        int pedacos = 0;
        if (world instanceof WorldServer) {
            ((WorldServer) world).spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, cx, posY + 0.5D, cz,
                    5, raio * 0.4D, 0.3D, raio * 0.4D, 0D);
        }
        for (BlockPos p : BlockPos.getAllInBox(new BlockPos(cx - raio, chao - 2, cz - raio),
                new BlockPos(cx + raio, chao + altura, cz + raio))) {
            double dx = p.getX() + 0.5D - cx, dz = p.getZ() + 0.5D - cz;
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > raio) continue;
            // o piso so lasca em parte, mais no centro
            if (p.getY() == chao - 1 && rand.nextFloat() > 0.9F * (1D - dist / raio)) continue;
            // cratera mais funda bem no centro
            if (p.getY() == chao - 2 && (dist > raio * 0.4D || rand.nextBoolean())) continue;
            net.minecraft.block.state.IBlockState estado = world.getBlockState(p);
            net.minecraft.block.Block bloco = estado.getBlock();
            float dureza = estado.getBlockHardness(world, p);
            if (bloco.isAir(estado, world, p) || estado.getMaterial().isLiquid()
                    || dureza < 0F || dureza > 10F || bloco.hasTileEntity(estado)) continue;
            if (pedacos < 20 && estado.isFullCube() && rand.nextInt(3) == 0) {
                world.setBlockToAir(p);
                net.minecraft.entity.item.EntityFallingBlock voa = new net.minecraft.entity.item.EntityFallingBlock(
                        world, p.getX() + 0.5D, p.getY() + 0.2D, p.getZ() + 0.5D, estado);
                voa.fallTime = 1;
                voa.shouldDropItem = false;
                voa.motionX = dx * 0.08D;
                voa.motionZ = dz * 0.08D;
                voa.motionY = 0.35D + rand.nextDouble() * 0.3D;
                world.spawnEntity(voa);
                pedacos++;
            } else if (rand.nextInt(12) == 0) { // poucos com efeito, para nao travar
                world.destroyBlock(p, false); // com som e particulas
            } else {
                world.setBlockToAir(p);
            }
        }
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }

    @Override
    public void addTrackingPlayer(EntityPlayerMP p) {
        super.addTrackingPlayer(p);
        barra.addPlayer(p);
    }

    @Override
    public void removeTrackingPlayer(EntityPlayerMP p) {
        super.removeTrackingPlayer(p);
        barra.removePlayer(p);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound n) {
        super.writeEntityToNBT(n);
        if (hasHome()) n.setLong("casa", getHomePosition().toLong());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound n) {
        super.readEntityFromNBT(n);
        if (n.hasKey("casa")) setHomePosAndDistance(BlockPos.fromLong(n.getLong("casa")), 24);
    }
}
