package com.kusabi;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.network.play.server.SPacketTitle;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.EntityEntry;
import net.minecraftforge.fml.common.registry.EntityEntryBuilder;

/** Tomoe, Matriarca da Tempestade: duelista lendaria com laminas eletrificadas. */
public class KusabiTomoe extends EntityMob {
    static final int NADA = 0, DANCA = 1, GIRO = 2, INVESTIDA = 3, RAIO = 4, ESQUIVA = 5, ONDA = 6, KIRIN = 7;
    static final int[] DURACAO = {0, 36, 26, 30, 46, 10, 40, 30};
    static final int ENTRADA = 120, DESCIDA = 60;
    static final float POSTURA_MAXIMA = 220F;

    private static final DataParameter<Integer> ATAQUE =
            EntityDataManager.createKey(KusabiTomoe.class, DataSerializers.VARINT);
    private static final DataParameter<Integer> ENTRANDO =
            EntityDataManager.createKey(KusabiTomoe.class, DataSerializers.VARINT);
    private static final DataParameter<Float> POSTURA =
            EntityDataManager.createKey(KusabiTomoe.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> DEFENDENDO =
            EntityDataManager.createKey(KusabiTomoe.class, DataSerializers.BOOLEAN);

    private static final DataParameter<Integer> FASE =
            EntityDataManager.createKey(KusabiTomoe.class, DataSerializers.VARINT);

    private int tempo, descanso, defesa, esperaKirin, esperaOnda;
    // onda de corte em voo
    private int ondaPassos;
    private double ondaX, ondaY, ondaZ, ondaDx, ondaDz;
    private final java.util.Set<EntityPlayer> ondaAtingidos = new java.util.HashSet<>();
    private long ultimoContato;
    private double raioX, raioY, raioZ;
    int ataqueCliente; // ticks do movimento atual, para a animacao

    public KusabiTomoe(World world) {
        super(world);
        setSize(0.6F, 1.95F);
        experienceValue = 250;
        stepHeight = 1F;
        isImmuneToFire = true;
        setCustomNameTag("Tomoe");
        setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(KusabiShirasaya.SHIRASAYA));
        setItemStackToSlot(EntityEquipmentSlot.OFFHAND, new ItemStack(KusabiShirasaya.SHIRASAYA));
        setDropChance(EntityEquipmentSlot.MAINHAND, 0F);
        setDropChance(EntityEquipmentSlot.OFFHAND, 0F);
    }

    @Mod.EventBusSubscriber(modid = KusabiMod.ID)
    public static class Registro {
        @SubscribeEvent
        public static void entidades(RegistryEvent.Register<EntityEntry> e) {
            e.getRegistry().register(EntityEntryBuilder.create()
                    .entity(KusabiTomoe.class)
                    .id(new ResourceLocation(KusabiMod.ID, "tomoe"), 3)
                    .name("kusabi.tomoe")
                    .tracker(96, 2, true)
                    .factory(KusabiTomoe::new)
                    .build());
        }
    }

    /** Aparece suspensa no ceu, escurece o tempo e anuncia o titulo. */
    static void invocar(World w, double x, double y, double z) {
        KusabiTomoe t = new KusabiTomoe(w);
        double alto = y + 12D;
        t.setLocationAndAngles(x, alto, z, 0F, 0F);
        t.setNoGravity(true);
        t.enablePersistence();
        t.dataManager.set(ENTRANDO, ENTRADA);
        w.spawnEntity(t);
        w.getWorldInfo().setCleanWeatherTime(0);
        w.getWorldInfo().setRainTime(12000);
        w.getWorldInfo().setThunderTime(12000);
        w.getWorldInfo().setRaining(true);
        w.getWorldInfo().setThundering(true);
        anunciar(w, x, y, z, "Tomoe", "O RENASCER DA MATRIARCA DA TEMPESTADE", TextFormatting.AQUA, 15, 80, 25);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        dataManager.register(ATAQUE, NADA);
        dataManager.register(ENTRANDO, 0);
        dataManager.register(POSTURA, 0F);
        dataManager.register(DEFENDENDO, false);
        dataManager.register(FASE, 1);
    }

    int ataque() { return dataManager.get(ATAQUE); }

    int fase() { return dataManager.get(FASE); }

    @Override
    public void writeEntityToNBT(net.minecraft.nbt.NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        nbt.setInteger("faseTomoe", fase());
    }

    @Override
    public void readEntityFromNBT(net.minecraft.nbt.NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        dataManager.set(FASE, Math.max(1, nbt.getInteger("faseTomoe")));
        setNoGravity(false); // caso o mundo tenha sido salvo durante a entrada
    }

    /** No fim da primeira fase ela nao morre: renasce como Imperatriz. */
    @Override
    protected void damageEntity(DamageSource fonte, float dano) {
        super.damageEntity(fonte, dano);
        if (!world.isRemote && fase() == 1 && getHealth() <= 0F && fonte != DamageSource.OUT_OF_WORLD) {
            segundaFase();
        }
    }

    private void segundaFase() {
        dataManager.set(FASE, 2);
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(380D);
        setHealth(getMaxHealth());
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.48D);
        getEntityData().setFloat("postura", 0F);
        comecar(NADA);
        dataManager.set(ENTRANDO, 100);
        setNoGravity(true);
        motionX = motionZ = 0D;
        ondaPassos = 0;
        relampago(posX, posY, posZ);
        anunciar(world, posX, posY, posZ, "Tomoe", "A IMPERATRIZ DA TEMPESTADE DESPERTA", TextFormatting.WHITE, 10, 60, 20);
    }

    private static void anunciar(World w, double x, double y, double z, String titulo, String abaixo,
                                 TextFormatting cor, int entra, int fica, int sai) {
        for (EntityPlayer p : w.playerEntities) {
            if (p instanceof EntityPlayerMP && p.getDistanceSq(x, y, z) < 64D * 64D) {
                EntityPlayerMP mp = (EntityPlayerMP) p;
                TextComponentString nome = new TextComponentString(titulo);
                nome.getStyle().setColor(cor).setBold(true);
                mp.connection.sendPacket(new SPacketTitle(entra, fica, sai));
                mp.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.SUBTITLE, new TextComponentString(abaixo)));
                mp.connection.sendPacket(new SPacketTitle(SPacketTitle.Type.TITLE, nome));
            }
        }
    }

    int entrando() { return dataManager.get(ENTRANDO); }

    boolean defendendo() { return dataManager.get(DEFENDENDO); }

    float posturaVisivel() { return dataManager.get(POSTURA); }

    @Override
    public void notifyDataManagerChange(DataParameter<?> chave) {
        super.notifyDataManagerChange(chave);
        if (ATAQUE.equals(chave)) ataqueCliente = 0;
    }

    @Override
    protected void initEntityAI() {
        tasks.addTask(0, new EntityAISwimming(this));
        tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 20F));
        targetTasks.addTask(1, new EntityAIHurtByTarget(this, false));
        targetTasks.addTask(2, new EntityAINearestAttackableTarget<>(this, EntityPlayer.class, true));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(320D);
        getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.40D);
        getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40D);
        getEntityAttribute(SharedMonsterAttributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8D);
        getEntityAttribute(SharedMonsterAttributes.ARMOR).setBaseValue(6D);
        getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(3D);
    }

    @Override
    public boolean attackEntityFrom(DamageSource fonte, float dano) {
        // intocavel durante a entrada; o proprio raio nao a fere
        if (!world.isRemote && fonte != DamageSource.OUT_OF_WORLD
                && (entrando() > 0 || fonte == DamageSource.LIGHTNING_BOLT)) return false;
        ultimoContato = world.getTotalWorldTime();
        return super.attackEntityFrom(fonte, dano);
    }

    @Override
    public void fall(float distancia, float multiplicador) {}

    @Override
    protected boolean canDespawn() { return false; }

    /** Golpe do jogador: esquiva, aparo, bloqueio ou acerto. true = o dano nao entra. */
    boolean defender(EntityPlayer p) {
        if (entrando() > 0) return true;
        if (KusabiMod.Postura.quebrada(this) || ataque() != NADA && ataque() != ESQUIVA) return false;
        if (ataque() == ESQUIVA) return true;
        ultimoContato = world.getTotalWorldTime();
        float sorte = rand.nextFloat();
        boolean mortal = p.getHeldItemMainhand().getItem() == KusabiLamina.LAMINA;
        if (sorte < 0.18F) {
            esquivar(p);
            return true;
        }
        if (mortal || sorte > 0.72F) return false; // guarda aberta
        faceEntity(p, 60F, 40F);
        dataManager.set(DEFENDENDO, true);
        defesa = 10;
        KusabiMod.faiscas(this, EnumParticleTypes.CRIT, 16);
        if (sorte < 0.40F) { // aparo
            KusabiMod.som(this, SoundEvents.BLOCK_ANVIL_LAND, 1.9F);
            KusabiMod.Postura.somar(p, 50F);
            p.knockBack(this, 0.5F, posX - p.posX, posZ - p.posZ);
            p.velocityChanged = true;
            descanso = Math.min(descanso, 4);
        } else {
            KusabiMod.som(this, SoundEvents.ITEM_SHIELD_BLOCK, 1.3F);
            KusabiMod.Postura.somar(this, 14F);
        }
        return true;
    }

    private void esquivar(EntityLivingBase de) {
        double dx = posX - de.posX, dz = posZ - de.posZ, d = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
        double lado = rand.nextBoolean() ? 1D : -1D;
        motionX = dx / d * 0.5D - dz / d * 0.7D * lado;
        motionZ = dz / d * 0.5D + dx / d * 0.7D * lado;
        motionY = 0.25D;
        velocityChanged = true;
        comecar(ESQUIVA);
        particulas(EnumParticleTypes.CLOUD, 8, 0.3D);
    }

    private void comecar(int tipo) {
        dataManager.set(ATAQUE, tipo);
        dataManager.set(DEFENDENDO, false);
        defesa = 0;
        tempo = 0;
    }

    private void particulas(EnumParticleTypes tipo, int quantos, double espalha) {
        ((WorldServer) world).spawnParticle(tipo, posX, posY + 1.1D, posZ, quantos,
                espalha, 0.5D, espalha, 0.05D);
    }

    private void relampago(double x, double y, double z) {
        world.addWeatherEffect(new EntityLightningBolt(world, x, y, z, true)); // sem fogo
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (world.isRemote) {
            if (ataque() != NADA) ataqueCliente++;
            return;
        }
        dataManager.set(POSTURA, KusabiMod.Postura.get(this));
        if (entrando() > 0) {
            entrada();
            return;
        }
        if (descanso > 0) descanso--;
        if (esperaKirin > 0) esperaKirin--;
        if (esperaOnda > 0) esperaOnda--;
        avancarOnda();
        if (defesa > 0 && --defesa == 0) dataManager.set(DEFENDENDO, false);
        float postura = KusabiMod.Postura.get(this);
        if (postura > 0F && !KusabiMod.Postura.quebrada(this)
                && world.getTotalWorldTime() - ultimoContato > 60L) {
            getEntityData().setFloat("postura", Math.max(0F, postura - 0.6F));
        }
        if (ticksExisted % 6 == 0) particulas(EnumParticleTypes.FIREWORKS_SPARK, 2, 0.4D);
        if (KusabiMod.Postura.quebrada(this)) {
            comecar(NADA);
            getNavigator().clearPath();
            return;
        }
        EntityLivingBase alvo = getAttackTarget();
        if (ataque() != NADA) {
            // os golpes andam mais rapido que o relogio; o KIRIN ja e rapido
            int agora = ataque();
            int passos = agora == KIRIN ? 1 : ticksExisted % (fase() == 2 ? 2 : 4) == 0 ? 2 : 1;
            for (int i = 0; i < passos && ataque() == agora; i++) executar(alvo);
        } else if (alvo != null && alvo.isEntityAlive() && defesa == 0) {
            escolher(alvo);
        }
    }

    private void entrada() {
        int resta = entrando() - 1;
        dataManager.set(ENTRANDO, resta);
        motionX = motionZ = 0D;
        if (resta > DESCIDA) {
            // na troca de fase ela primeiro sobe, depois flutua
            motionY = fase() == 2 && resta > 80 ? 0.22D : Math.sin(ticksExisted * 0.12D) * 0.01D;
            if (resta % 14 == 0) {
                relampago(posX + rand.nextInt(21) - 10, world.getHeight(getPosition()).getY(),
                        posZ + rand.nextInt(21) - 10);
            }
        } else {
            setNoGravity(false);
            motionY = Math.max(motionY, -0.25D); // descida suave
            particulas(EnumParticleTypes.FIREWORKS_SPARK, 4, 0.6D);
        }
        if (resta == 0) relampago(posX, posY, posZ);
    }

    private void escolher(EntityLivingBase alvo) {
        double dist = getDistance(alvo);
        boolean furia = fase() == 2 || getHealth() < getMaxHealth() / 2F;
        getLookHelper().setLookPositionWithEntity(alvo, 30F, 30F);
        if (descanso > 0) {
            // entre os golpes ela circula o alvo, como numa danca
            boolean imperatriz = fase() == 2;
            if (dist < (imperatriz ? 10D : 6D)) {
                faceEntity(alvo, 30F, 30F);
                // a Imperatriz recua e mantem distancia
                getMoveHelper().strafe(dist < (imperatriz ? 8D : 3D) ? (imperatriz ? -0.8F : -0.4F) : 0F, (ticksExisted / 30) % 2 == 0 ? 0.5F : -0.5F);
            } else {
                getNavigator().tryMoveToEntityLiving(alvo, 1D);
            }
            return;
        }
        int sorte = rand.nextInt(100);
        if (fase() == 2 && esperaKirin == 0 && dist < 28D && sorte < 30) {
            esperaKirin = 160;
            comecar(KIRIN);
        } else if (fase() == 2 && esperaOnda == 0 && dist > 3D && dist < 22D && sorte < 65) {
            esperaOnda = 100;
            comecar(ONDA);
        } else if (sorte < (fase() == 2 ? 80 : furia ? 25 : 12) && dist < 24D) {
            raioX = alvo.posX;
            raioY = alvo.posY;
            raioZ = alvo.posZ;
            comecar(RAIO);
        } else if (dist > 4D && dist < 12D) {
            comecar(INVESTIDA);
        } else if (dist <= 4D) {
            comecar(sorte % 3 == 0 ? GIRO : DANCA);
        } else {
            getNavigator().tryMoveToEntityLiving(alvo, 1.15D);
            return;
        }
        getNavigator().clearPath();
    }

    private void executar(EntityLivingBase alvo) {
        int a = ataque();
        tempo++;
        if (alvo != null && a != ESQUIVA) {
            faceEntity(alvo, 20F, 30F);
            renderYawOffset = rotationYaw = rotationYawHead;
        }
        switch (a) {
            case DANCA:
                if (tempo == 8 || tempo == 16 || tempo == 27) corte(3.4D, tempo == 27 ? 1.5F : 1F, 0.35D);
                break;
            case GIRO:
                if (tempo == 14) corte(4.2D, 1.4F, -1D);
                break;
            case INVESTIDA:
                if (tempo < 12) particulas(EnumParticleTypes.FIREWORKS_SPARK, 3, 0.3D);
                if (tempo == 12 && alvo != null) {
                    double dx = alvo.posX - posX, dz = alvo.posZ - posZ;
                    double d = Math.max(0.1D, Math.sqrt(dx * dx + dz * dz));
                    motionX = dx / d * Math.min(2.2D, d * 0.4D);
                    motionZ = dz / d * Math.min(2.2D, d * 0.4D);
                    motionY = 0.2D;
                    velocityChanged = true;
                    playSound(SoundEvents.ENTITY_LIGHTNING_IMPACT, 1F, 1.6F);
                }
                if (tempo == 18) corte(3.6D, 1.6F, 0.2D);
                break;
            case RAIO: // marca o chao, da tempo de sair, e o raio cai
                if (tempo < 32) {
                    ((WorldServer) world).spawnParticle(EnumParticleTypes.FIREWORKS_SPARK,
                            raioX, raioY + 0.1D, raioZ, 6, 1.1D, 0.05D, 1.1D, 0D);
                }
                if (tempo == 32) {
                    relampago(raioX, raioY, raioZ);
                    for (EntityPlayer p : world.playerEntities) {
                        if (p.getDistanceSq(raioX, raioY, raioZ) < 7D) {
                            p.attackEntityFrom(DamageSource.LIGHTNING_BOLT, 10F);
                        }
                    }
                }
                break;
            case ONDA: // ergue as laminas e solta o corte vertical
                if (tempo < 20) particulas(EnumParticleTypes.END_ROD, 4, 0.5D);
                if (tempo == 22) soltarOnda();
                break;
            case KIRIN: // o nome e o unico aviso: o raio cai logo em seguida
                if (tempo == 2) {
                    anunciar(world, posX, posY, posZ, "KIRIN!", "", TextFormatting.YELLOW, 0, 18, 6);
                    playSound(SoundEvents.ENTITY_ENDERDRAGON_GROWL, 5F, 1.4F);
                }
                if (alvo != null && tempo <= 7) {
                    raioX = alvo.posX;
                    raioY = alvo.posY;
                    raioZ = alvo.posZ;
                }
                if (tempo == 11) {
                    for (int i = 0; i < 4; i++) relampago(raioX, raioY, raioZ);
                    ((WorldServer) world).spawnParticle(EnumParticleTypes.EXPLOSION_HUGE,
                            raioX, raioY + 0.5D, raioZ, 1, 0D, 0D, 0D, 0D);
                    for (EntityPlayer p : world.playerEntities) {
                        if (p.getDistanceSq(raioX, raioY, raioZ) < 7D) {
                            p.attackEntityFrom(DamageSource.LIGHTNING_BOLT, 14F);
                        }
                    }
                }
                break;
            default:
                break;
        }
        if (tempo >= DURACAO[a]) {
            comecar(NADA);
            descanso = a == ESQUIVA ? 0 : fase() == 2 ? 3 : getHealth() < getMaxHealth() / 2F ? 6 : 13;
            // na segunda fase ela salta para longe depois de atacar de perto
            if (fase() == 2 && a != ESQUIVA && alvo != null && getDistance(alvo) < 7F && rand.nextInt(3) > 0) {
                esquivar(alvo);
            }
        }
    }

    private void soltarOnda() {
        double rad = Math.toRadians(rotationYaw);
        ondaDx = -Math.sin(rad);
        ondaDz = Math.cos(rad);
        ondaX = posX + ondaDx;
        ondaY = Math.floor(posY + 0.1D);
        ondaZ = posZ + ondaDz;
        ondaPassos = 34;
        ondaAtingidos.clear();
        playSound(SoundEvents.ENTITY_LIGHTNING_IMPACT, 3F, 0.5F);
        playSound(SoundEvents.ENTITY_GENERIC_EXPLODE, 2F, 1.3F);
    }

    /** Meia-lua de raio que corre pelo chao cortando o que encontra. */
    private void avancarOnda() {
        if (ondaPassos <= 0) return;
        ondaPassos--;
        ondaX += ondaDx;
        ondaZ += ondaDz;
        WorldServer ws = (WorldServer) world;
        // crista branca com agua azul por tras, espirrando para os lados
        for (double h = 0D; h <= 9D; h += 0.5D) {
            double curva = Math.sin(Math.PI * h / 9D) * 2D;
            double px = ondaX + ondaDx * curva, pz = ondaZ + ondaDz * curva;
            ws.spawnParticle(EnumParticleTypes.END_ROD, px, ondaY + h, pz, 1, 0.05D, 0.1D, 0.05D, 0D);
            ws.spawnParticle(EnumParticleTypes.WATER_SPLASH, px - ondaDx * 0.6D, ondaY + h,
                    pz - ondaDz * 0.6D, 5, 0.25D, 0.2D, 0.25D, 0.1D);
            // poeira com a cor do bloco de agua: o corpo azul da onda
            ws.spawnParticle(EnumParticleTypes.BLOCK_CRACK, px - ondaDx, ondaY + h, pz - ondaDz, 2,
                    0.2D, 0.2D, 0.2D, 0.02D, net.minecraft.block.Block.getStateId(
                            net.minecraft.init.Blocks.WATER.getDefaultState()));
        }
        for (int lado = -1; lado <= 1; lado += 2) {
            ws.spawnParticle(EnumParticleTypes.WATER_SPLASH, ondaX - ondaDz * lado * 2D, ondaY + 0.2D,
                    ondaZ + ondaDx * lado * 2D, 20, 0.6D, 0.1D, 0.6D, 0.3D);
        }
        if (ondaPassos % 4 == 0) {
            world.playSound(null, ondaX, ondaY, ondaZ, SoundEvents.ENTITY_GENERIC_SPLASH,
                    getSoundCategory(), 2F, 0.6F);
            ws.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE, ondaX, ondaY + 1D, ondaZ, 1, 0D, 0D, 0D, 0D);
        }
        for (EntityPlayer p : world.playerEntities) {
            double dx = p.posX - ondaX, dz = p.posZ - ondaZ;
            if (dx * dx + dz * dz < 9D && p.posY > ondaY - 4D && p.posY < ondaY + 9D
                    && !ondaAtingidos.contains(p)) {
                ondaAtingidos.add(p);
                p.attackEntityFrom(new DamageSource("kusabiOnda"), 16F); // nao da para bloquear
            }
        }
        if (KusabiConfig.ogroDestroi
                && net.minecraftforge.event.ForgeEventFactory.getMobGriefingEvent(world, this)) rasgar(ws);
    }

    /** Vala larga e alta por onde a onda passa, com entulho voando nas bordas. */
    private void rasgar(WorldServer ws) {
        int voando = 0;
        for (int lado = -4; lado <= 4; lado++) {
            int longe = Math.abs(lado);
            for (int y = longe <= 1 ? -3 : longe <= 2 ? -1 : 0; y <= 10 - longe; y++) {
                net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(
                        ondaX - ondaDz * lado, ondaY + y, ondaZ + ondaDx * lado);
                if (!world.isBlockLoaded(pos)) continue;
                net.minecraft.block.state.IBlockState estado = world.getBlockState(pos);
                float dureza = estado.getBlockHardness(world, pos);
                if (world.isAirBlock(pos) || estado.getMaterial().isLiquid() || dureza < 0F || dureza > 10F
                        || estado.getBlock().hasTileEntity(estado)) continue;
                world.setBlockState(pos, net.minecraft.init.Blocks.AIR.getDefaultState(), 2);
                // poucos pedacos voando, para nao pesar
                if (voando < 2 && longe >= 3 && estado.isFullCube() && rand.nextInt(6) == 0) {
                    net.minecraft.entity.item.EntityFallingBlock e = new net.minecraft.entity.item.EntityFallingBlock(
                            world, pos.getX() + 0.5D, pos.getY() + 0.2D, pos.getZ() + 0.5D, estado);
                    e.fallTime = 1;
                    e.shouldDropItem = false;
                    e.motionX = -ondaDz * lado * 0.12D;
                    e.motionZ = ondaDx * lado * 0.12D;
                    e.motionY = 0.5D + rand.nextDouble() * 0.3D;
                    world.spawnEntity(e);
                    voando++;
                }
            }
        }
    }

    /** Acerta os jogadores no alcance; frente = -1 acerta em volta. */
    private void corte(double alcance, float forca, double frente) {
        playSound(SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, 1.2F, 1.4F);
        particulas(EnumParticleTypes.SWEEP_ATTACK, 2, 0.8D);
        double fx = -Math.sin(Math.toRadians(rotationYaw)), fz = Math.cos(Math.toRadians(rotationYaw));
        for (EntityPlayer p : world.playerEntities) {
            double dx = p.posX - posX, dz = p.posZ - posZ, d = Math.sqrt(dx * dx + dz * dz);
            if (!p.isEntityAlive() || d > alcance || Math.abs(p.posY - posY) > 2.5D
                    || d > 0.5D && (dx * fx + dz * fz) / d < frente) continue;
            // dano de mob: pode ser defendido e aparado
            if (p.attackEntityFrom(DamageSource.causeMobDamage(this), 5F * forca)) {
                particulas(EnumParticleTypes.CRIT_MAGIC, 10, 0.6D);
            }
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity alvo) { return false; }

    @Override
    public void onDeath(DamageSource causa) {
        super.onDeath(causa);
        if (!world.isRemote) {
            relampago(posX, posY, posZ);
            if (fase() == 2) { // um encanto para cada jogador que estava na luta
                int quantos = 0;
                for (EntityPlayer p : world.playerEntities) {
                    if (getDistance(p) < 48F) quantos++;
                }
                for (int i = 0; i < Math.max(1, quantos); i++) {
                    entityDropItem(new ItemStack(KusabiTrovao.ENCANTO), 0.5F);
                }
            }
            world.getWorldInfo().setRaining(false);
            world.getWorldInfo().setThundering(false);
        }
    }
}
