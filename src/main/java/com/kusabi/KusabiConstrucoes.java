package com.kusabi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * Castelo, vila, santuario e posto militar. O gerador so anota a obra; ela e
 * construida depois, aos poucos, para nao travar o jogo nem gerar chunks em cascata.
 */
@Mod.EventBusSubscriber(modid = KusabiMod.ID)
public class KusabiConstrucoes implements IWorldGenerator {
    static int REGIAO_CASTELO = 40;   // um castelo por quadrado de 40x40 chunks
    static int REGIAO_MENOR = 14;
    static final int BLOCOS_POR_TICK = 5000;
    private static final int[] DESNIVEL = {9, 5, 5, 4};
    private static final String[] NOMES = {"castelo", "vila", "santuario", "posto"};
    private static final int SEM_ALTURA = -1;

    private static long misturar(long semente, int rx, int rz, int sal) {
        return semente ^ (rx * 341873128712L + rz * 132897987541L + sal * 42317861L);
    }

    /** Chunk sorteado dentro de uma regiao: {chunkX, chunkZ}. */
    private static int[] sorteio(long semente, int rx, int rz, int tam, int sal) {
        Random r = new Random(misturar(semente, rx, rz, sal));
        int margem = tam / 4;
        return new int[]{rx * tam + margem + r.nextInt(tam - 2 * margem),
                rz * tam + margem + r.nextInt(tam - 2 * margem)};
    }

    /** Ha um castelo ou vila sorteado perto deste chunk? Evita construcoes sobrepostas. */
    static boolean perto(World w, int cx, int cz) {
        int[][] tipos = {{REGIAO_CASTELO, 1, 10}, {REGIAO_MENOR, 2, 4}}; // regiao, sal, distancia
        for (int[] t : tipos) {
            int rx = Math.floorDiv(cx, t[0]), rz = Math.floorDiv(cz, t[0]);
            for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
                int[] c = sorteio(w.getSeed(), rx + i, rz + k, t[0], t[1]);
                if (Math.abs(c[0] - cx) <= t[2] && Math.abs(c[1] - cz) <= t[2]) return true;
            }
        }
        return false;
    }

    @Override
    public void generate(Random random, int cx, int cz, World world,
                         IChunkGenerator gerador, IChunkProvider provedor) {
        if (world.provider.getDimension() != 0) return;
        long s = world.getSeed();
        int[] c = sorteio(s, Math.floorDiv(cx, REGIAO_CASTELO), Math.floorDiv(cz, REGIAO_CASTELO),
                REGIAO_CASTELO, 1);
        if (c[0] == cx && c[1] == cz) {
            Dados.de(world).nova(KusabiPlanta.CASTELO, cx * 16 + 8, SEM_ALTURA, cz * 16 + 8, random.nextLong());
            return;
        }
        int rx = Math.floorDiv(cx, REGIAO_MENOR), rz = Math.floorDiv(cz, REGIAO_MENOR);
        int[] m = sorteio(s, rx, rz, REGIAO_MENOR, 2);
        if (m[0] != cx || m[1] != cz || Math.abs(c[0] - cx) + Math.abs(c[1] - cz) < 8) return;
        int tipo = 1 + new Random(misturar(s, rx, rz, 3)).nextInt(3);
        Dados.de(world).nova(tipo, cx * 16 + 8, SEM_ALTURA, cz * 16 + 8, random.nextLong());
    }

    // ---------------- Obras pendentes (salvas com o mundo) ----------------
    static final class Obra {
        int tipo, x, y, z, feito;
        long semente;
        KusabiPlanta.Obra planta; // recriada a partir da semente
    }

    public static class Dados extends WorldSavedData {
        static final String NOME = "kusabi_obras";
        final List<Obra> obras = new ArrayList<>();

        public Dados(String nome) {
            super(nome);
        }

        static Dados de(World w) {
            Dados d = (Dados) w.getPerWorldStorage().getOrLoadData(Dados.class, NOME);
            if (d == null) {
                d = new Dados(NOME);
                w.getPerWorldStorage().setData(NOME, d);
            }
            return d;
        }

        void nova(int tipo, int x, int y, int z, long semente) {
            Obra o = new Obra();
            o.tipo = tipo;
            o.x = x;
            o.y = y;
            o.z = z;
            o.semente = semente;
            obras.add(o);
            markDirty();
        }

        @Override
        public void readFromNBT(NBTTagCompound n) {
            obras.clear();
            NBTTagList lista = n.getTagList("obras", 10);
            for (int i = 0; i < lista.tagCount(); i++) {
                NBTTagCompound t = lista.getCompoundTagAt(i);
                nova(t.getInteger("tipo"), t.getInteger("x"), t.getInteger("y"), t.getInteger("z"),
                        t.getLong("semente"));
                obras.get(obras.size() - 1).feito = t.getInteger("feito");
            }
        }

        @Override
        public NBTTagCompound writeToNBT(NBTTagCompound n) {
            NBTTagList lista = new NBTTagList();
            for (Obra o : obras) {
                NBTTagCompound t = new NBTTagCompound();
                t.setInteger("tipo", o.tipo);
                t.setInteger("x", o.x);
                t.setInteger("y", o.y);
                t.setInteger("z", o.z);
                t.setInteger("feito", o.feito);
                t.setLong("semente", o.semente);
                lista.appendTag(t);
            }
            n.setTag("obras", lista);
            return n;
        }
    }

    @SubscribeEvent
    public static void construir(TickEvent.WorldTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.world.isRemote || e.world.provider.getDimension() != 0) return;
        Dados d = Dados.de(e.world);
        for (int i = 0; i < d.obras.size(); i++) {
            Obra o = d.obras.get(i);
            if (!pronta(e.world, o)) continue;
            if (o.y == SEM_ALTURA) {
                o.y = medir(e.world, o);
                if (o.y == SEM_ALTURA) { // terreno ruim: desiste
                    d.obras.remove(i);
                    d.markDirty();
                    return;
                }
            }
            if (o.planta == null) o.planta = KusabiPlanta.gerar(o.tipo, o.semente);
            int fim = Math.min(o.planta.blocos.size(), o.feito + BLOCOS_POR_TICK);
            for (; o.feito < fim; o.feito++) colocar(e.world, o, o.planta.blocos.get(o.feito));
            if (o.feito >= o.planta.blocos.size()) {
                terminar(e.world, o);
                d.obras.remove(i);
            }
            d.markDirty();
            return; // uma obra por tick
        }
    }

    /** So constroi com um jogador perto e o terreno (mais 1 chunk de folga) ja gerado. */
    private static boolean pronta(World w, Obra o) {
        if (w.getClosestPlayer(o.x, 80, o.z, 320, false) == null) return false;
        int[] a = KusabiPlanta.AREA[o.tipo];
        for (int cx = (o.x + a[0] >> 4) - 1; cx <= (o.x + a[1] >> 4) + 1; cx++) {
            for (int cz = (o.z + a[2] >> 4) - 1; cz <= (o.z + a[3] >> 4) + 1; cz++) {
                if (!w.isChunkGeneratedAt(cx, cz)) return false;
            }
        }
        return true;
    }

    /** Altura do chao em varios pontos; rejeita agua, lava e terreno muito inclinado. */
    private static int medir(World w, Obra o) {
        int[] a = KusabiPlanta.AREA[o.tipo];
        List<Integer> alturas = new ArrayList<>();
        for (int i = 0; i <= 4; i++) {
            for (int k = 0; k <= 4; k++) {
                BlockPos p = new BlockPos(o.x + a[0] + (a[1] - a[0]) * i / 4, 0,
                        o.z + a[2] + (a[3] - a[2]) * k / 4);
                p = w.getHeight(p).down();
                while (p.getY() > 1) {
                    Material m = w.getBlockState(p).getMaterial();
                    if (m != Material.AIR && m != Material.LEAVES && m != Material.WOOD && m != Material.PLANTS
                            && m != Material.VINE && m != Material.SNOW) break;
                    p = p.down();
                }
                if (w.getBlockState(p).getMaterial().isLiquid()) return SEM_ALTURA;
                alturas.add(p.getY());
            }
        }
        alturas.sort(null);
        int dif = alturas.get(alturas.size() - 1) - alturas.get(0);
        int y = alturas.get(alturas.size() / 2);
        return dif > DESNIVEL[o.tipo] || y > 200 ? SEM_ALTURA : y;
    }

    private static void colocar(World w, Obra o, KusabiPlanta.B b) {
        BlockPos p = new BlockPos(o.x + b.x, o.y + b.y, o.z + b.z);
        if (b.m == KusabiPlanta.M.AR) {
            if (!w.isAirBlock(p)) w.setBlockState(p, Blocks.AIR.getDefaultState(), 2);
            return;
        }
        w.setBlockState(p, estado(b), 2);
    }

    /** Desce a fundacao das bordas ate o chao e coloca o guardiao. */
    private static void terminar(World w, Obra o) {
        int[] a = KusabiPlanta.AREA[o.tipo];
        int fundo = o.tipo == KusabiPlanta.CASTELO || o.tipo == KusabiPlanta.SANTUARIO ? -3 : -2;
        for (int x = a[0] + 1; x <= a[1] - 1; x++) {
            for (int z = a[2] + 1; z <= a[3] - 1; z++) {
                if (x != a[0] + 1 && x != a[1] - 1 && z != a[2] + 1 && z != a[3] - 1) continue;
                BlockPos p = new BlockPos(o.x + x, o.y + fundo - 1, o.z + z);
                for (int n = 0; n < 12 && !w.getBlockState(p).getMaterial().isSolid(); n++, p = p.down()) {
                    w.setBlockState(p, Blocks.COBBLESTONE.getDefaultState(), 2);
                }
            }
        }
        if (o.tipo == KusabiPlanta.CASTELO) {
            KusabiOgro.invocar(w, new BlockPos(o.x + KusabiPlanta.OGRE_X, o.y + 1, o.z + KusabiPlanta.OGRE_Z));
        }
    }

    private static EnumFacing lado(KusabiPlanta.D d) {
        switch (d) {
            case S: return EnumFacing.SOUTH;
            case L: return EnumFacing.EAST;
            case O: return EnumFacing.WEST;
            default: return EnumFacing.NORTH;
        }
    }

    private static IBlockState escadaria(Block b, KusabiPlanta.D d) {
        return b.getDefaultState().withProperty(BlockStairs.FACING, lado(d));
    }

    private static IBlockState madeira(BlockPlanks.EnumType tipo) {
        return Blocks.PLANKS.getDefaultState().withProperty(BlockPlanks.VARIANT, tipo);
    }

    private static IBlockState la(EnumDyeColor cor) {
        return Blocks.WOOL.getDefaultState().withProperty(BlockColored.COLOR, cor);
    }

    private static IBlockState concreto(EnumDyeColor cor) {
        return Blocks.CONCRETE.getDefaultState().withProperty(BlockColored.COLOR, cor);
    }

    private static IBlockState estado(KusabiPlanta.B b) {
        switch (b.m) {
            case PEDRA: return Blocks.COBBLESTONE.getDefaultState();
            case MUSGO: return Blocks.MOSSY_COBBLESTONE.getDefaultState();
            case TIJOLO: return Blocks.STONEBRICK.getDefaultState();
            case BRANCO: return concreto(EnumDyeColor.WHITE);
            case VIGA: return Blocks.LOG2.getDefaultState()
                    .withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
            case TABUA: return madeira(BlockPlanks.EnumType.DARK_OAK);
            case PINHO: return madeira(BlockPlanks.EnumType.SPRUCE);
            case TELHA: return Blocks.NETHER_BRICK.getDefaultState();
            case ESC_TELHA: return escadaria(Blocks.NETHER_BRICK_STAIRS, b.d);
            case LAJE_TELHA: return Blocks.STONE_SLAB.getDefaultState()
                    .withProperty(BlockStoneSlab.VARIANT, BlockStoneSlab.EnumType.NETHERBRICK);
            case ESC_PEDRA: return escadaria(Blocks.STONE_BRICK_STAIRS, b.d);
            case ESC_PINHO: return escadaria(Blocks.SPRUCE_STAIRS, b.d);
            case CERCA: return Blocks.DARK_OAK_FENCE.getDefaultState();
            case BAMBU: return Blocks.BIRCH_FENCE.getDefaultState();
            case LUZ: return Blocks.GLOWSTONE.getDefaultState();
            case OURO: return concreto(EnumDyeColor.YELLOW);
            case PANO_VERMELHO: return la(EnumDyeColor.RED);
            case PANO_BRANCO: return la(EnumDyeColor.WHITE);
            case ESCADA: return Blocks.LADDER.getDefaultState().withProperty(BlockLadder.FACING, lado(b.d));
            case FENO: return Blocks.HAY_BLOCK.getDefaultState();
            case CASCALHO: return Blocks.GRAVEL.getDefaultState();
            case TERRA_ARADA: return Blocks.FARMLAND.getDefaultState()
                    .withProperty(BlockFarmland.MOISTURE, 7);
            case TRIGO: return Blocks.WHEAT.getDefaultState().withProperty(BlockCrops.AGE, 7);
            case AGUA: return Blocks.WATER.getDefaultState();
            case GRAMA: return Blocks.GRASS.getDefaultState();
            default: return Blocks.AIR.getDefaultState();
        }
    }

    // ---------------- Comando de teste: /kusabi ----------------
    public static class Comando extends CommandBase {
        @Override
        public String getName() {
            return "kusabi";
        }

        @Override
        public String getUsage(ICommandSender s) {
            return "/kusabi <castelo|vila|santuario|posto|localizar|ogro|braco>";
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 2;
        }

        @Override
        public void execute(MinecraftServer servidor, ICommandSender s, String[] args) throws CommandException {
            if (args.length != 1) throw new WrongUsageException(getUsage(s));
            EntityPlayerMP p = getCommandSenderAsPlayer(s);
            World w = p.world;
            if (args[0].equals("braco")) {
                KusabiBraco.restaurar(p);
                KusabiBraco.zerarMorte(p);
                return;
            }
            if (args[0].equals("ogro")) {
                KusabiOgro.invocar(w, new BlockPos(p.posX, p.posY, p.posZ - 8));
                return;
            }
            if (w.provider.getDimension() != 0) throw new CommandException("Use no mundo normal.");
            if (args[0].equals("localizar")) {
                localizar(p, w);
                return;
            }
            int tipo = Arrays.asList(NOMES).indexOf(args[0]);
            if (tipo < 0) throw new WrongUsageException(getUsage(s));
            // ao norte do jogador, com a frente virada para ele
            int z = (int) Math.floor(p.posZ) - KusabiPlanta.AREA[tipo][3] - 4;
            Dados.de(w).nova(tipo, (int) Math.floor(p.posX), (int) Math.floor(p.posY) - 1, z, w.rand.nextLong());
            p.sendMessage(new TextComponentString("Construindo ao norte: " + args[0]));
        }

        /** Castelo sorteado mais proximo (so aparece em terreno ainda nao explorado e plano). */
        private void localizar(EntityPlayer p, World w) {
            int rx = Math.floorDiv(p.chunkCoordX, REGIAO_CASTELO), rz = Math.floorDiv(p.chunkCoordZ, REGIAO_CASTELO);
            int bx = 0, bz = 0;
            double melhor = Double.MAX_VALUE;
            for (int i = -1; i <= 1; i++) {
                for (int k = -1; k <= 1; k++) {
                    int[] c = sorteio(w.getSeed(), rx + i, rz + k, REGIAO_CASTELO, 1);
                    double dist = Math.hypot(c[0] * 16 + 8 - p.posX, c[1] * 16 + 8 - p.posZ);
                    if (dist < melhor) {
                        melhor = dist;
                        bx = c[0] * 16 + 8;
                        bz = c[1] * 16 + 8;
                    }
                }
            }
            p.sendMessage(new TextComponentString("Castelo sorteado em x=" + bx + " z=" + bz));
        }
    }
}
