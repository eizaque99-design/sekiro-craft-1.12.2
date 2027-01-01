package com.kusabi;

import java.util.List;
import java.util.Random;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.block.state.IBlockState;

/** Samurai hostil de duelo, usado como guardiao das estruturas feudais. */
public class EntitySamuraiErrante extends EntityMob {
    private int ticksBloqueando;
    private int recargaBloqueio;
    private long ultimoDanoPostura;
    static final int DURACAO_CORTE = 20, IMPACTO_CORTE = 11;
    private static final DataParameter<Integer> CORTE =
            EntityDataManager.createKey(EntitySamuraiErrante.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> EM_GUARDA =
            EntityDataManager.createKey(EntitySamuraiErrante.class, DataSerializers.BOOLEAN);
    private int tempoCorte, descansoCorte, proximoCorte = 1;
    int corteCliente; // ticks do corte atual, para a animacao

    public EntitySamuraiErrante(World world) {
        super(world);
        setSize(0.6F, 1.95F);
        experienceValue = 8;
        setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(KusabiMod.KATANA_ERRANTE));
        setCustomNameTag("Samurai Errante");
        setAlwaysRenderNameTag(false);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(CORTE, 0);
        dataManager.register(EM_GUARDA, false);
    }

    /** 0 = parado, 1 = diagonal, 2 = horizontal. */
    int corte() {
        return dataManager.get(CORTE);
    }

    boolean emGuarda() {
        return dataManager.get(EM_GUARDA);
    }

    @Override
    public void notifyDataManagerChange(DataParameter<?> chave) {
        super.notifyDataManagerChange(chave);
        if (CORTE.equals(chave)) corteCliente = 0;
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(2, new EntityAIAttackMelee(this, 1.05D, false) {
            @Override public boolean shouldExecute() {
                return !KusabiMod.Postura.quebrada(EntitySamuraiErrante.this)
                        && !EntitySamuraiErrante.this.estaBloqueando() && super.shouldExecute();
            }
            @Override public boolean shouldContinueExecuting() {
                return !KusabiMod.Postura.quebrada(EntitySamuraiErrante.this)
                        && !EntitySamuraiErrante.this.estaBloqueando() && super.shouldContinueExecuting();
            }
        });
        tasks.addTask(5, new EntityAIWander(this, 0.72D));
        tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 14.0F));
        tasks.addTask(7, new EntityAILookIdle(this));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this,
                EntityPlayer.class, true));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24.0D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.27D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1.0D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(18.0D);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(2.0D);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (world.isRemote) {
            if (corte() != 0) corteCliente++;
            return;
        }
        dataManager.set(EM_GUARDA, getAttackTarget() != null);
        atualizarCorte();

        if (recargaBloqueio > 0) recargaBloqueio--;
        if (ticksBloqueando > 0) {
            ticksBloqueando--;
            if (ticksBloqueando == 0) encerrarBloqueio();
        }

        EntityLivingBase alvo = getAttackTarget();
        if (alvo != null && alvo.isEntityAlive() && getDistanceSq(alvo) <= 16.0D
                && recargaBloqueio <= 0 && ticksBloqueando <= 0 && corte() == 0
                && !KusabiMod.Postura.quebrada(this) && rand.nextInt(48) == 0) {
            iniciarBloqueio();
        }

        // A postura recupera lentamente quando o jogador deixa de pressionar o duelo.
        long agora = world.getTotalWorldTime();
        float postura = KusabiMod.Postura.get(this);
        if (postura > 0F && !KusabiMod.Postura.quebrada(this)
                && agora - ultimoDanoPostura >= 45L && ticksExisted % 4 == 0) {
            // Recuperacao passiva de postura fora do contato; sincroniza em intervalos curtos.
            getEntityData().setFloat("postura", Math.max(0F, postura - 1.8F));
        }
        if (KusabiMod.Postura.quebrada(this)) encerrarBloqueio();
    }

    private void iniciarBloqueio() {
        ticksBloqueando = 9;
        recargaBloqueio = 32;
        setActiveHand(EnumHand.MAIN_HAND);
        getEntityData().setBoolean("kusabi_samurai_bloqueando", true);
        getNavigator().clearPath();
    }

    private void encerrarBloqueio() {
        if (isHandActive()) resetActiveHand();
        getEntityData().setBoolean("kusabi_samurai_bloqueando", false);
    }

    public boolean estaBloqueando() {
        return getEntityData().getBoolean("kusabi_samurai_bloqueando") && !KusabiMod.Postura.quebrada(this);
    }

    public void receberGolpeBloqueado() {
        ultimoDanoPostura = world.getTotalWorldTime();
        KusabiMod.Postura.somar(this, 20.0F);
        if (KusabiMod.Postura.quebrada(this)) encerrarBloqueio();
    }

    /**
     * Reacao a um golpe corpo a corpo: pode aparar (devolve postura e contra-ataca),
     * bloquear ou levar o golpe. A Lamina Mortal nao pode ser defendida.
     */
    public boolean defender(EntityPlayer jogador) {
        if (KusabiMod.Postura.quebrada(this)
                || jogador.getHeldItemMainhand().getItem() == KusabiLamina.LAMINA
                || (corte() != 0 && tempoCorte >= IMPACTO_CORTE - 4)) return false; // ja comprometido

        // so defende o que vem pela frente
        double dx = jogador.posX - posX, dz = jogador.posZ - posZ;
        double dist = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
        float rad = rotationYawHead * 0.017453292F;
        if ((-Math.sin(rad) * dx + Math.cos(rad) * dz) / dist < 0.2D) return false;

        float sorte = rand.nextFloat();
        boolean jaDefendendo = estaBloqueando();
        boolean aparou = sorte < (jaDefendendo ? 0.35F : 0.25F);
        if (!aparou && !jaDefendendo && sorte > 0.70F) return false; // guarda aberta

        dataManager.set(CORTE, 0);
        if (!jaDefendendo) iniciarBloqueio();
        faceEntity(jogador, 60F, 30F);
        ultimoDanoPostura = world.getTotalWorldTime();
        if (aparou) {
            KusabiMod.som(this, net.minecraft.init.SoundEvents.BLOCK_ANVIL_LAND, 1.8F);
            KusabiMod.faiscas(this, net.minecraft.util.EnumParticleTypes.CRIT, 25);
            KusabiMod.Postura.somar(jogador, 45F);
            KusabiMod.aviso(jogador, "O samurai aparou seu golpe!");
            jogador.knockBack(this, 0.5F, posX - jogador.posX, posZ - jogador.posZ);
            jogador.velocityChanged = true;
            // abre o contra-ataque logo em seguida
            ticksBloqueando = 5;
            descansoCorte = 0;
        } else {
            KusabiMod.som(this, net.minecraft.init.SoundEvents.ITEM_SHIELD_BLOCK, 1.1F);
            KusabiMod.faiscas(this, net.minecraft.util.EnumParticleTypes.CRIT, 8);
            KusabiMod.Postura.somar(jogador, 8F);
            receberGolpeBloqueado();
        }
        return true;
    }

    public void registrarDanoPostura(float valor) {
        if (world.isRemote) return;
        ultimoDanoPostura = world.getTotalWorldTime();
        if (!KusabiMod.Postura.quebrada(this)) {
            getEntityData().setFloat("postura", Math.min(KusabiMod.Postura.max(this),
                    KusabiMod.Postura.get(this) + valor));
            if (KusabiMod.Postura.get(this) >= KusabiMod.Postura.max(this)) {
                KusabiMod.Postura.somar(this, 0F);
            }
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity alvo) {
        if (KusabiMod.Postura.quebrada(this) || estaBloqueando() || corte() != 0 || descansoCorte > 0) {
            return false;
        }
        // comeca o golpe; o dano so sai no meio, dando tempo de aparar
        dataManager.set(CORTE, proximoCorte);
        proximoCorte = 3 - proximoCorte;
        tempoCorte = 0;
        return false;
    }

    private void atualizarCorte() {
        if (descansoCorte > 0) descansoCorte--;
        if (corte() == 0) return;
        if (KusabiMod.Postura.quebrada(this)) {
            dataManager.set(CORTE, 0);
            return;
        }
        tempoCorte++;
        EntityLivingBase alvo = getAttackTarget();
        if (alvo != null && tempoCorte < IMPACTO_CORTE - 3) faceEntity(alvo, 30F, 30F);
        if (tempoCorte == IMPACTO_CORTE) {
            playSound(net.minecraft.init.SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1F, 1F);
            if (alvo != null && alvo.isEntityAlive() && getDistanceSq(alvo) <= 9.0D && canEntityBeSeen(alvo)) {
                super.attackEntityAsMob(alvo);
            }
        }
        if (tempoCorte >= DURACAO_CORTE) {
            dataManager.set(CORTE, 0);
            descansoCorte = 8;
        }
    }

    @Override
    protected void dropFewItems(boolean porJogador, int saque) {
        dropItem(net.minecraft.init.Items.IRON_NUGGET, 2 + rand.nextInt(4 + saque));
        if (porJogador && rand.nextInt(12) == 0) dropItem(KusabiMod.KATANA_ERRANTE, 1);
    }

    @Override
    protected net.minecraft.util.SoundEvent getAmbientSound() {
        return net.minecraft.init.SoundEvents.ENTITY_VILLAGER_AMBIENT;
    }

    @Override
    protected net.minecraft.util.SoundEvent getHurtSound(DamageSource source) {
        return net.minecraft.init.SoundEvents.ENTITY_PLAYER_HURT;
    }

    @Override
    protected net.minecraft.util.SoundEvent getDeathSound() {
        return net.minecraft.init.SoundEvents.ENTITY_PLAYER_DEATH;
    }

    /** Gera um ou dois guardioes no entorno imediato de uma estrutura concluida. */
    public static void gerarGuardioes(World world, BlockPos centro, Random random,
                                      int maximo, float chance) {
        if (world.isRemote || random.nextFloat() > chance) return;
        AxisAlignedBB regiao = new AxisAlignedBB(centro).grow(20.0D, 8.0D, 20.0D);
        List<EntitySamuraiErrante> existentes = world.getEntitiesWithinAABB(EntitySamuraiErrante.class, regiao);
        if (!existentes.isEmpty()) return;

        int quantidade = 1;
        if (maximo > 1 && random.nextFloat() < 0.30F) quantidade = 2;
        for (int n = 0; n < quantidade; n++) {
            for (int tentativa = 0; tentativa < 24; tentativa++) {
                // anel de 6 a 7 blocos, sempre dentro da area 15x15 ja gerada
                int dx;
                int dz;
                if (random.nextBoolean()) {
                    dx = (random.nextBoolean() ? 1 : -1) * (6 + random.nextInt(2));
                    dz = random.nextInt(11) - 5;
                } else {
                    dx = random.nextInt(11) - 5;
                    dz = (random.nextBoolean() ? 1 : -1) * (6 + random.nextInt(2));
                }
                int x = centro.getX() + dx;
                int z = centro.getZ() + dz;
                // usa o piso da estrutura (e nao o topo da coluna, que pode ser um telhado)
                BlockPos spawn = new BlockPos(x, centro.getY(), z);
                if (!world.isAirBlock(spawn)) spawn = spawn.up();
                IBlockState piso = world.getBlockState(spawn.down());
                if (!piso.getMaterial().blocksMovement() || piso.getMaterial().isLiquid()) continue;
                if (!world.isAirBlock(spawn) || !world.isAirBlock(spawn.up())) continue;

                EntitySamuraiErrante samurai = new EntitySamuraiErrante(world);
                samurai.setLocationAndAngles(x + 0.5D, spawn.getY(), z + 0.5D,
                        random.nextFloat() * 360.0F, 0.0F);
                if (!world.getCollisionBoxes(samurai, samurai.getEntityBoundingBox()).isEmpty()) continue;
                if (!world.getEntitiesWithinAABB(Entity.class,
                        samurai.getEntityBoundingBox().grow(0.25D, 0.0D, 0.25D)).isEmpty()) continue;
                samurai.enablePersistence(); // guardiao nao some quando o jogador se afasta
                if (world.spawnEntity(samurai)) break;
            }
        }
    }
}
