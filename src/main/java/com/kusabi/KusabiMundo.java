package com.kusabi;

import java.util.Random;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockWoodSlab;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.loot.LootTableList;
import net.minecraftforge.fml.common.IWorldGenerator;

/** Gerador arquitetonico do mundo Kusabi: conjuntos feudais japoneses. */
public class KusabiMundo implements IWorldGenerator {
    private static final int RARIDADE = 200;
    private static final int RARIDADE_CASTELO = 900;
    private static final int RARIDADE_PONTE = 160;

    private static final IBlockState PEDRA = Blocks.STONEBRICK.getDefaultState();
    private static final IBlockState PEDRA_MUSGO = Blocks.STONEBRICK.getDefaultState()
            .withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
    private static final IBlockState MADEIRA = Blocks.PLANKS.getDefaultState()
            .withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.DARK_OAK);
    private static final IBlockState TRONCO = Blocks.LOG2.getDefaultState()
            .withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
    private static final IBlockState TELHA = Blocks.WOODEN_SLAB.getDefaultState()
            .withProperty(BlockWoodSlab.VARIANT, BlockPlanks.EnumType.DARK_OAK);
    private static final IBlockState VERMELHO = Blocks.CONCRETE.getDefaultState()
            .withProperty(BlockColored.COLOR, EnumDyeColor.RED);
    private static final IBlockState PAPEL = Blocks.GLASS_PANE.getDefaultState();

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        if (world.provider.getDimension() != 0) return;

        if (random.nextInt(RARIDADE_CASTELO) == 0) {
            int x = chunkX * 16 + 8 + random.nextInt(7);
            int z = chunkZ * 16 + 8 + random.nextInt(7);
            gerarCasteloSePossivel(world, x, z, random);
        }
        if (random.nextInt(RARIDADE_PONTE) == 0) {
            int x = chunkX * 16 + 8 + random.nextInt(7);
            int z = chunkZ * 16 + 8 + random.nextInt(7);
            ponteFeudalSePossivel(world, x, z, random.nextBoolean());
        }

        if (random.nextInt(RARIDADE) != 0) return;
        int x = chunkX * 16 + 8 + random.nextInt(7);
        int z = chunkZ * 16 + 8 + random.nextInt(7);
        BlockPos ground = solo(world, x + 8, z + 8);
        if (ground == null || !terrenoRegular(world, x, z, 16, ground.getY(), 3)) return;
        BlockPos base = new BlockPos(x, ground.getY(), z);
        int tipo = random.nextInt(4);
        preparar(world, base, 16, 36);
        if (tipo == 0) templo(world, base, random);
        else if (tipo == 1) pagode(world, base);
        else if (tipo == 2) santuarioTorii(world, base);
        else torreObservacao(world, base);
        System.out.println("[Kusabi] Estrutura feudal tipo " + tipo + " em " + x + " " + ground.getY() + " " + z);
    }

    private static BlockPos solo(World w, int x, int z) {
        BlockPos p = w.getHeight(new BlockPos(x, 0, z)).down();
        while (p.getY() > 1) {
            IBlockState s = w.getBlockState(p);
            Material m = s.getMaterial();
            boolean ignorar = w.isAirBlock(p) || s.getBlock().isLeaves(s, w, p)
                    || s.getBlock().isWood(w, p) || (!m.blocksMovement() && !m.isLiquid());
            if (!ignorar) break;
            p = p.down();
        }
        Material m = w.getBlockState(p).getMaterial();
        return m == Material.GRASS || m == Material.GROUND || m == Material.SAND ? p : null;
    }

    private static boolean terrenoRegular(World w, int x, int z, int tamanho, int y, int tolerancia) {
        int min = y, max = y;
        for (int dx = 1; dx < tamanho; dx += 4) for (int dz = 1; dz < tamanho; dz += 4) {
            BlockPos p = solo(w, x + dx, z + dz);
            if (p == null) return false;
            min = Math.min(min, p.getY()); max = Math.max(max, p.getY());
            if (max - min > tolerancia) return false;
        }
        return true;
    }

    private static void por(World w, BlockPos b, int x, int y, int z, IBlockState s) {
        w.setBlockState(b.add(x, y, z), s, 2);
    }

    private static void preparar(World w, BlockPos b, int tamanho, int altura) {
        for (int x = 0; x <= tamanho; x++) for (int z = 0; z <= tamanho; z++) {
            for (int y = 1; y <= altura; y++) por(w, b, x, y, z, Blocks.AIR.getDefaultState());
            for (int y = -2; y < 0; y++) por(w, b, x, y, z, Blocks.COBBLESTONE.getDefaultState());
            por(w, b, x, 0, z, PEDRA);
        }
    }

    // Templo principal: plataforma elevada, nave central, varanda, pilares e telhado em beirais.
    private static void templo(World w, BlockPos b, Random r) {
        plataforma(w, b, 8, 8, 7, 1, PEDRA);
        escadaria(w, b, 8, 7, 2, 1, PEDRA);
        for (int x = 3; x <= 13; x++) for (int z = 3; z <= 13; z++) {
            if (x == 3 || x == 13 || z == 3 || z == 13) {
                por(w, b, x, 2, z, TRONCO);
                for (int y = 3; y <= 8; y++) {
                    boolean pilar = (x == 3 || x == 13) && (z == 3 || z == 13);
                    if (pilar) por(w, b, x, y, z, TRONCO);
                    else if (y == 4 || y == 7) por(w, b, x, y, z, MADEIRA);
                    else if (y == 5 || y == 6) por(w, b, x, y, z, PAPEL);
                    else por(w, b, x, y, z, MADEIRA);
                }
            }
        }
        for (int x = 4; x <= 12; x++) for (int z = 4; z <= 12; z++) {
            if (x == 4 || x == 12 || z == 4 || z == 12) por(w, b, x, 3, z, MADEIRA);
        }
        // Interior limpo e altar ao fundo.
        for (int x = 5; x <= 11; x++) for (int z = 5; z <= 11; z++) por(w, b, x, 2, z, MADEIRA);
        for (int x = 6; x <= 10; x++) {
            por(w, b, x, 3, 5, MADEIRA);
            por(w, b, x, 4, 5, TRONCO);
        }
        por(w, b, 8, 3, 5, Blocks.GLOWSTONE.getDefaultState());
        telhadoEmCamadas(w, b, 8, 8, 5, 9, 3);
        telhadoEmCamadas(w, b, 8, 8, 6, 13, 2);
        jardimPedra(w, b, 8, 8, 16);
        lanterna(w, b, 2, 11); lanterna(w, b, 14, 11);
        if (r.nextBoolean()) bau(w, b.add(8, 2, 6), r);
    }

    // Pagode de três níveis, com recuos progressivos e pináculo central.
    private static void pagode(World w, BlockPos b) {
        plataforma(w, b, 8, 8, 6, 1, PEDRA);
        escadaria(w, b, 8, 7, 2, 1, PEDRA);
        nivelPagode(w, b, 8, 8, 5, 2, 6);
        telhadoEmCamadas(w, b, 8, 8, 4, 8, 3);
        nivelPagode(w, b, 8, 8, 4, 12, 15);
        telhadoEmCamadas(w, b, 8, 8, 4, 17, 2);
        nivelPagode(w, b, 8, 8, 3, 21, 24);
        telhadoEmCamadas(w, b, 8, 8, 3, 26, 2);
        for (int y = 28; y <= 31; y++) por(w, b, 8, y, 8, TRONCO);
        por(w, b, 8, 32, 8, Blocks.GOLD_BLOCK.getDefaultState());
        jardimPedra(w, b, 8, 8, 16);
    }

    private static void nivelPagode(World w, BlockPos b, int cx, int cz, int raio, int baixo, int alto) {
        for (int x = cx - raio; x <= cx + raio; x++) for (int z = cz - raio; z <= cz + raio; z++) {
            boolean borda = x == cx - raio || x == cx + raio || z == cz - raio || z == cz + raio;
            if (!borda) por(w, b, x, baixo, z, MADEIRA);
            if (borda) for (int y = baixo + 1; y <= alto; y++) {
                boolean canto = (x == cx - raio || x == cx + raio) && (z == cz - raio || z == cz + raio);
                if (canto || y == baixo + 1 || y == alto) por(w, b, x, y, z, TRONCO);
                else if (y == baixo + 2) por(w, b, x, y, z, PAPEL);
                else por(w, b, x, y, z, MADEIRA);
            }
        }
        por(w, b, cx, baixo + 1, cz + raio, Blocks.AIR.getDefaultState());
        por(w, b, cx, baixo + 2, cz + raio, Blocks.AIR.getDefaultState());
    }

    // Santuário xintoísta com torii monumental, caminho, lanternas e recinto sagrado.
    private static void santuarioTorii(World w, BlockPos b) {
        plataforma(w, b, 8, 8, 6, 1, PEDRA);
        for (int z = 1; z <= 13; z++) for (int x = 7; x <= 9; x++) por(w, b, x, 1, z, PEDRA);
        torii(w, b, 8, 3, 5, 11);
        for (int x = 4; x <= 12; x++) {
            por(w, b, x, 2, 4, TRONCO);
            por(w, b, x, 2, 12, TRONCO);
        }
        for (int z = 4; z <= 12; z++) {
            por(w, b, 4, 2, z, TRONCO); por(w, b, 12, 2, z, TRONCO);
        }
        for (int x = 5; x <= 11; x += 2) {
            por(w, b, x, 3, 5, TRONCO); por(w, b, x, 3, 11, TRONCO);
        }
        for (int x = 5; x <= 11; x++) for (int z = 6; z <= 10; z++) {
            if (x == 5 || x == 11 || z == 6 || z == 10) {
                por(w, b, x, 3, z, MADEIRA);
                if (z == 6 || z == 10) por(w, b, x, 4, z, MADEIRA);
            }
        }
        telhadoEmCamadas(w, b, 8, 8, 5, 5, 2);
        lanterna(w, b, 3, 10); lanterna(w, b, 13, 10);
        por(w, b, 8, 3, 8, Blocks.GLOWSTONE.getDefaultState());
        jardimPedra(w, b, 8, 8, 16);
    }

    private static void torii(World w, BlockPos b, int cx, int z, int largura, int topo) {
        int meia = largura / 2;
        for (int y = 2; y <= topo - 1; y++) {
            por(w, b, cx - meia + 1, y, z, VERMELHO);
            por(w, b, cx + meia - 1, y, z, VERMELHO);
        }
        for (int x = cx - meia - 1; x <= cx + meia + 1; x++) {
            por(w, b, x, topo - 1, z, TRONCO);
            por(w, b, x, topo, z, VERMELHO);
        }
        for (int x = cx - meia; x <= cx + meia; x++) por(w, b, x, topo + 1, z, VERMELHO);
        por(w, b, cx, topo - 2, z, TRONCO);
    }

    // Torre de vigia com base de pedra, estrutura de madeira, galeria e telhado japonês.
    private static void torreObservacao(World w, BlockPos b) {
        plataforma(w, b, 8, 8, 5, 1, PEDRA);
        for (int x = 4; x <= 12; x++) for (int z = 4; z <= 12; z++) {
            if (x == 4 || x == 12 || z == 4 || z == 12) {
                for (int y = 2; y <= 6; y++) por(w, b, x, y, z, PEDRA);
            }
        }
        for (int x = 5; x <= 11; x++) for (int z = 5; z <= 11; z++) {
            if (x == 5 || x == 11 || z == 5 || z == 11) {
                for (int y = 7; y <= 13; y++) {
                    boolean canto = (x == 5 || x == 11) && (z == 5 || z == 11);
                    if (canto || y == 7 || y == 13) por(w, b, x, y, z, TRONCO);
                    else if (y == 9 || y == 10 || y == 11) por(w, b, x, y, z, Blocks.AIR.getDefaultState());
                    else por(w, b, x, y, z, MADEIRA);
                }
            }
        }
        for (int x = 4; x <= 12; x++) for (int z = 4; z <= 12; z++) {
            if (x == 4 || x == 12 || z == 4 || z == 12) por(w, b, x, 14, z, Blocks.DARK_OAK_FENCE.getDefaultState());
        }
        telhadoEmCamadas(w, b, 8, 8, 4, 15, 3);
        for (int y = 2; y <= 6; y++) por(w, b, 8, y, 8, TRONCO);
        por(w, b, 8, 7, 8, Blocks.LADDER.getDefaultState().withProperty(net.minecraft.block.BlockLadder.FACING, EnumFacing.SOUTH));
        lanterna(w, b, 2, 12); lanterna(w, b, 14, 12);
    }

    private static void telhadoEmCamadas(World w, BlockPos b, int cx, int cz,
                                          int raio, int y, int camadas) {
        for (int camada = 0; camada < camadas; camada++) {
            int r = raio + camadas - camada;
            int nivel = y + camada;
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                boolean norte = z == cz - r;
                boolean sul = z == cz + r;
                boolean oeste = x == cx - r;
                boolean leste = x == cx + r;
                boolean borda = oeste || leste || norte || sul;
                if (borda) {
                    EnumFacing face = norte ? EnumFacing.NORTH : sul ? EnumFacing.SOUTH
                            : oeste ? EnumFacing.WEST : EnumFacing.EAST;
                    IBlockState beiral = Blocks.DARK_OAK_STAIRS.getDefaultState()
                            .withProperty(BlockStairs.FACING, face);
                    por(w, b, x, nivel, z, beiral);
                } else if (camada == camadas - 1) por(w, b, x, nivel, z, TELHA);
            }
            // Pontas elevadas e cumeeira enfatizam a silhueta do beiral.
            por(w, b, cx - r, nivel + 1, cz, TRONCO);
            por(w, b, cx + r, nivel + 1, cz, TRONCO);
            por(w, b, cx, nivel + 1, cz - r, TRONCO);
            por(w, b, cx, nivel + 1, cz + r, TRONCO);
        }
        for (int x = cx - 1; x <= cx + 1; x++) por(w, b, x, y + camadas, cz, TRONCO);
    }

    private static void plataforma(World w, BlockPos b, int cx, int cz, int raio, int y, IBlockState pedra) {
        for (int x = cx - raio; x <= cx + raio; x++) for (int z = cz - raio; z <= cz + raio; z++) {
            por(w, b, x, y, z, pedra);
            if (x == cx - raio || x == cx + raio || z == cz - raio || z == cz + raio)
                por(w, b, x, y - 1, z, Blocks.COBBLESTONE.getDefaultState());
        }
    }

    private static void escadaria(World w, BlockPos b, int cx, int z, int largura, int y, IBlockState pedra) {
        for (int degrau = 0; degrau < 3; degrau++) for (int x = cx - largura; x <= cx + largura; x++)
            por(w, b, x, y + degrau, z - degrau, pedra);
    }

    private static void jardimPedra(World w, BlockPos b, int cx, int cz, int tamanho) {
        for (int i = 2; i <= tamanho - 2; i += 3) {
            por(w, b, i, 1, 2, Blocks.LEAVES.getDefaultState());
            por(w, b, tamanho - i, 1, tamanho - 2, Blocks.LEAVES.getDefaultState());
        }
        for (int x = 2; x <= tamanho - 2; x++) {
            por(w, b, x, 1, 1, Blocks.STONE_SLAB.getDefaultState());
            por(w, b, x, 1, tamanho - 1, Blocks.STONE_SLAB.getDefaultState());
        }
    }

    private static void lanterna(World w, BlockPos b, int x, int z) {
        por(w, b, x, 1, z, Blocks.STONEBRICK.getDefaultState());
        por(w, b, x, 2, z, Blocks.COBBLESTONE_WALL.getDefaultState());
        por(w, b, x, 3, z, Blocks.GLOWSTONE.getDefaultState());
        por(w, b, x, 4, z, Blocks.STONE_SLAB.getDefaultState());
    }

    // Ponte arqueada de madeira: só é colocada quando existe um canal de água
    // contínuo sob o tabuleiro e margens firmes nas duas extremidades.
    private static void ponteFeudalSePossivel(World w, int x, int z, boolean eixoX) {
        BlockPos centro = w.getHeight(new BlockPos(x, 0, z)).down();
        if (centro.getY() < 3 || w.getBlockState(centro).getMaterial() != Material.WATER) return;
        int nivel = centro.getY();
        for (int i = -6; i <= 6; i++) for (int lateral = -2; lateral <= 2; lateral++) {
            int px = x + (eixoX ? i : lateral);
            int pz = z + (eixoX ? lateral : i);
            BlockPos agua = new BlockPos(px, nivel, pz);
            if (w.getBlockState(agua).getMaterial() != Material.WATER) return;
        }
        for (int lateral = -2; lateral <= 2; lateral++) {
            BlockPos margemA = solo(w, x + (eixoX ? -8 : lateral), z + (eixoX ? lateral : -8));
            BlockPos margemB = solo(w, x + (eixoX ? 8 : lateral), z + (eixoX ? lateral : 8));
            if (margemA == null || margemB == null || Math.abs(margemA.getY() - nivel) > 3
                    || Math.abs(margemB.getY() - nivel) > 3) return;
        }
        for (int i = -7; i <= 7; i++) {
            int altura = 1 + (6 - Math.abs(i)) / 3;
            for (int lateral = -2; lateral <= 2; lateral++) {
                int px = x + (eixoX ? i : lateral);
                int pz = z + (eixoX ? lateral : i);
                BlockPos p = new BlockPos(px, nivel + altura, pz);
                w.setBlockState(p, MADEIRA, 2);
                if (lateral == -2 || lateral == 2) {
                    w.setBlockState(p.up(), Blocks.DARK_OAK_FENCE.getDefaultState(), 2);
                    if (i % 3 == 0) w.setBlockState(p.up(2), TRONCO, 2);
                }
            }
        }
        // Pilares de sustentação sob o arco central.
        for (int i = -3; i <= 3; i += 3) for (int lateral = -1; lateral <= 1; lateral++) {
            int px = x + (eixoX ? i : lateral);
            int pz = z + (eixoX ? lateral : i);
            int topo = nivel + 1 + (6 - Math.abs(i)) / 3;
            for (int y = nivel - 3; y < topo; y++) w.setBlockState(new BlockPos(px, y, pz), TRONCO, 2);
        }
        System.out.println("[Kusabi] Ponte feudal gerada em " + x + " " + nivel + " " + z);
    }

    private static void bau(World w, BlockPos p, Random r) {
        w.setBlockState(p, Blocks.CHEST.getDefaultState().withProperty(BlockChest.FACING, EnumFacing.SOUTH), 2);
        TileEntity te = w.getTileEntity(p);
        if (te instanceof TileEntityChest)
            ((TileEntityChest) te).setLootTable(LootTableList.CHESTS_SIMPLE_DUNGEON, r.nextLong());
    }

    // Castelo principal: recinto fortificado, yagura de canto, portao monumental e tenshu escalonado.
    private static void gerarCasteloSePossivel(World w, int x, int z, Random r) {
        final int tamanho = 44;
        BlockPos centro = solo(w, x + tamanho / 2, z + tamanho / 2);
        if (centro == null || !terrenoRegular(w, x, z, tamanho, centro.getY(), 3)) return;
        for (int dx = 4; dx < tamanho; dx += 8) for (int dz = 4; dz < tamanho; dz += 8) {
            BlockPos p = new BlockPos(x + dx, centro.getY() + 1, z + dz);
            if (!w.isAirBlock(p) && !w.getBlockState(p).getBlock().isLeaves(w.getBlockState(p), w, p)) return;
        }
        BlockPos b = new BlockPos(x, centro.getY(), z);
        preparar(w, b, tamanho, 38);
        casteloFeudal(w, b, r);
        System.out.println("[Kusabi] Castelo feudal gerado em " + x + " " + centro.getY() + " " + z);
    }

    private static void casteloFeudal(World w, BlockPos b, Random r) {
        // Base de pedra em talude visual, com pátio interno e caminho cerimonial.
        for (int x = 2; x <= 42; x++) for (int z = 2; z <= 42; z++) {
            por(w, b, x, 0, z, (r.nextInt(9) == 0 ? PEDRA_MUSGO : PEDRA));
            if (x == 2 || x == 42 || z == 2 || z == 42) por(w, b, x, -1, z, Blocks.COBBLESTONE.getDefaultState());
        }
        for (int z = 3; z <= 31; z++) for (int x = 20; x <= 24; x++) por(w, b, x, 1, z, Blocks.STONE_SLAB.getDefaultState());

        // Muralhas com embasamento, parapeito ritmado e ameias alternadas.
        for (int y = 1; y <= 6; y++) for (int i = 2; i <= 42; i++) {
            if (i < 18 || i > 26 || y == 1 || y >= 5) por(w, b, i, y, 2, PEDRA);
            por(w, b, i, y, 42, PEDRA); por(w, b, 2, y, i, PEDRA); por(w, b, 42, y, i, PEDRA);
        }
        for (int i = 2; i <= 42; i += 2) {
            por(w, b, i, 7, 2, PEDRA); por(w, b, i, 7, 42, PEDRA);
            por(w, b, 2, 7, i, PEDRA); por(w, b, 42, 7, i, PEDRA);
        }
        // Passadiço interno sobre as muralhas.
        for (int i = 3; i <= 41; i++) {
            por(w, b, i, 6, 3, MADEIRA); por(w, b, i, 6, 41, MADEIRA);
            por(w, b, 3, 6, i, MADEIRA); por(w, b, 41, 6, i, MADEIRA);
        }

        yagura(w, b, 6, 6); yagura(w, b, 38, 6); yagura(w, b, 6, 38); yagura(w, b, 38, 38);
        portaoCastelo(w, b);
        // Tenshu central em três volumes, cada andar menor e com beirais independentes.
        plataforma(w, b, 22, 22, 12, 1, PEDRA);
        volumeTenshu(w, b, 22, 22, 9, 2, 8, 10);
        telhadoEmCamadas(w, b, 22, 22, 11, 10, 3);
        volumeTenshu(w, b, 22, 22, 7, 14, 18, 18);
        telhadoEmCamadas(w, b, 22, 22, 9, 19, 3);
        volumeTenshu(w, b, 22, 22, 5, 23, 27, 27);
        telhadoEmCamadas(w, b, 22, 22, 7, 28, 3);
        for (int y = 32; y <= 34; y++) por(w, b, 22, y, 22, TRONCO);
        por(w, b, 22, 35, 22, Blocks.GOLD_BLOCK.getDefaultState());

        // Pátio cerimonial, lanternas, portinhola lateral e bandeiras.
        lanterna(w, b, 13, 13); lanterna(w, b, 31, 13); lanterna(w, b, 13, 31); lanterna(w, b, 31, 31);
        for (int y = 3; y <= 7; y++) {
            por(w, b, 17, y, 3, VERMELHO); por(w, b, 27, y, 3, VERMELHO);
        }
    }

    private static void volumeTenshu(World w, BlockPos b, int cx, int cz, int raio,
                                      int piso, int topo, int abertura) {
        for (int x = cx - raio; x <= cx + raio; x++) for (int z = cz - raio; z <= cz + raio; z++) {
            boolean borda = x == cx - raio || x == cx + raio || z == cz - raio || z == cz + raio;
            if (!borda) por(w, b, x, piso, z, MADEIRA);
            if (borda) for (int y = piso + 1; y <= topo; y++) {
                boolean canto = (x == cx - raio || x == cx + raio) && (z == cz - raio || z == cz + raio);
                boolean janela = y >= piso + 2 && y <= topo - 1 && ((x + z) % 3 == 0);
                if (canto || y == piso + 1 || y == topo) por(w, b, x, y, z, TRONCO);
                else if (janela) por(w, b, x, y, z, PAPEL);
                else por(w, b, x, y, z, MADEIRA);
            }
        }
        for (int y = piso + 1; y <= Math.min(topo, piso + 2); y++) por(w, b, cx, y, cz + raio, Blocks.AIR.getDefaultState());
    }

    private static void yagura(World w, BlockPos b, int cx, int cz) {
        for (int x = cx - 4; x <= cx + 4; x++) for (int z = cz - 4; z <= cz + 4; z++) {
            boolean borda = x == cx - 4 || x == cx + 4 || z == cz - 4 || z == cz + 4;
            if (borda) for (int y = 1; y <= 5; y++) por(w, b, x, y, z, PEDRA);
            if (!borda) por(w, b, x, 5, z, MADEIRA);
        }
        for (int x = cx - 3; x <= cx + 3; x++) for (int z = cz - 3; z <= cz + 3; z++) {
            boolean borda = x == cx - 3 || x == cx + 3 || z == cz - 3 || z == cz + 3;
            if (borda) for (int y = 6; y <= 10; y++) {
                boolean canto = (x == cx - 3 || x == cx + 3) && (z == cz - 3 || z == cz + 3);
                if (canto || y == 6 || y == 10) por(w, b, x, y, z, TRONCO);
                else if (y == 8) por(w, b, x, y, z, PAPEL);
                else por(w, b, x, y, z, MADEIRA);
            }
        }
        telhadoEmCamadas(w, b, cx, cz, 5, 11, 3);
    }

    private static void portaoCastelo(World w, BlockPos b) {
        // Portão yagura: dois corpos laterais, vão central alto e cobertura monumental.
        for (int x = 17; x <= 27; x++) for (int y = 2; y <= 8; y++) {
            if (x == 17 || x == 27 || (y == 2 || y == 8)) por(w, b, x, y, 3, TRONCO);
        }
        for (int x = 18; x <= 26; x++) {
            por(w, b, x, 2, 4, MADEIRA); por(w, b, x, 3, 4, MADEIRA);
            por(w, b, x, 8, 4, TRONCO);
        }
        for (int x = 16; x <= 28; x++) for (int z = 1; z <= 5; z++) por(w, b, x, 9, z, TELHA);
        for (int x = 17; x <= 27; x++) for (int z = 2; z <= 4; z++) por(w, b, x, 10, z, TELHA);
        for (int x = 18; x <= 26; x++) {
            por(w, b, x, 11, 3, TRONCO);
            if (x == 18 || x == 26) por(w, b, x, 12, 3, TRONCO);
        }
    }
}
