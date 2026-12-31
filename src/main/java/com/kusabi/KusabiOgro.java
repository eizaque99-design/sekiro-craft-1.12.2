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
    public static final int NADA = 0, ESMAGAR = 1, VARRER = 2;
    static final int[] DURACAO = {0, 40, 24};
    static final int[] IMPACTO = {0, 24, 12};
    static final float DANO_PESADO = 12F, DANO_COMUM = 6F;

    private static final DataParameter<Integer> ATAQUE =
            EntityDataManager.createKey(KusabiOgro.class, DataSerializers.VARINT);

    /** Verdadeiro so durante o dano do golpe pesado. */
    boolean golpePesado;
    private int tempoAtaque, descanso;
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
        dataManager.set(ATAQUE, rand.nextInt(3) == 0 ? ESMAGAR : VARRER);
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
        if (tempoAtaque == IMPACTO[a]) golpear(a);
        if (tempoAtaque >= DURACAO[a]) {
            dataManager.set(ATAQUE, NADA);
            descanso = 20;
        }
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
