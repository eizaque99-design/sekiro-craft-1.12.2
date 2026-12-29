package com.kusabi;

import java.util.Random;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.BlockStoneBrick;
import net.minecraft.block.BlockWoodSlab;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;

/** Estruturas feudais compactas. Cada construcao fica dentro do chunk que a iniciou. */
public class KusabiMundo implements IWorldGenerator {
    private static final int RARIDADE = 650;
    private static final int RARIDADE_CASTELO = 4000;
    private static final int RARIDADE_PONTE = 600;
    private static final int TAMANHO = 11;

    private static final IBlockState PEDRA = Blocks.STONEBRICK.getDefaultState();
    private static final IBlockState MUSGO = Blocks.STONEBRICK.getDefaultState()
            .withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
    private static final IBlockState MADEIRA = Blocks.PLANKS.getDefaultState()
            .withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.DARK_OAK);
    private static final IBlockState TRONCO = Blocks.LOG2.getDefaultState()
            .withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
    private static final IBlockState LAJE = Blocks.WOODEN_SLAB.getDefaultState()
            .withProperty(BlockWoodSlab.VARIANT, BlockPlanks.EnumType.DARK_OAK);
    private static final IBlockState VERMELHO = Blocks.CONCRETE.getDefaultState()
            .withProperty(BlockColored.COLOR, EnumDyeColor.RED);
    private static final IBlockState PAPEL = Blocks.GLASS_PANE.getDefaultState();
    private static final IBlockState AR = Blocks.AIR.getDefaultState();

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator gerador, IChunkProvider provedor) {
        if (world.isRemote || world.provider.getDimension() != 0) return;

        // Âncoras e dimensões foram limitadas para manter cada construção no chunk atual.
        int x = chunkX * 16 + 1 + random.nextInt(3);
        int z = chunkZ * 16 + 1 + random.nextInt(3);
        if (random.nextInt(RARIDADE_CASTELO) == 0) { casteloSePossivel(world, x, z); return; }
        if (random.nextInt(RARIDADE_PONTE) == 0) {
            ponteSePossivel(world, chunkX * 16 + 7 + random.nextInt(3),
                    chunkZ * 16 + 7 + random.nextInt(3), random.nextBoolean());
            return;
        }
        if (random.nextInt(RARIDADE) != 0) return;

        BlockPos solo = solo(world, x + 5, z + 5);
        if (solo == null || !terrenoRegular(world, x, z, TAMANHO, solo.getY(), 2)) return;
        BlockPos base = new BlockPos(x, solo.getY(), z);
        int tipo = random.nextInt(4);
        if (tipo == 0) templo(world, base);
        else if (tipo == 1) pagode(world, base);
        else if (tipo == 2) santuario(world, base);
        else torre(world, base);
    }

    private static BlockPos solo(World w, int x, int z) {
        BlockPos p = w.getHeight(new BlockPos(x, 0, z)).down();
        while (p.getY() > 1) {
            IBlockState s = w.getBlockState(p);
            Material m = s.getMaterial();
            if (!w.isAirBlock(p) && !s.getBlock().isLeaves(s, w, p)
                    && !s.getBlock().isWood(w, p) && (m.blocksMovement() || m.isLiquid())) break;
            p = p.down();
        }
        Material m = w.getBlockState(p).getMaterial();
        return m == Material.GRASS || m == Material.GROUND || m == Material.SAND ? p : null;
    }

    private static boolean terrenoRegular(World w, int x, int z, int tamanho, int y, int tolerancia) {
        int min = y, max = y;
        for (int dx = 1; dx < tamanho; dx += 3) for (int dz = 1; dz < tamanho; dz += 3) {
            BlockPos p = solo(w, x + dx, z + dz);
            if (p == null) return false;
            min = Math.min(min, p.getY()); max = Math.max(max, p.getY());
            if (max - min > tolerancia) return false;
        }
        return true;
    }

    private static void por(World w, BlockPos b, int x, int y, int z, IBlockState s) {
        KusabiOtimizacao.colocar(w, b.add(x, y, z), s);
    }

    private static void fundacao(World w, BlockPos b, int raio) {
        // Piso sólido, mas fundação subterrânea somente no perímetro.
        for (int x = 0; x <= raio; x++) for (int z = 0; z <= raio; z++) {
            por(w, b, x, 0, z, PEDRA);
            if (x == 0 || z == 0 || x == raio || z == raio)
                por(w, b, x, -1, z, Blocks.COBBLESTONE.getDefaultState());
        }
    }

    private static void escadaEntrada(World w, BlockPos b, int cx, int z, int largura) {
        for (int d = 0; d < 3; d++) for (int x = cx - largura; x <= cx + largura; x++)
            por(w, b, x, d == 0 ? 1 : 0, z - d, Blocks.STONE_STAIRS.getDefaultState()
                    .withProperty(BlockStairs.FACING, EnumFacing.SOUTH));
    }

    private static void pilares(World w, BlockPos b, int min, int max, int topo) {
        for (int x = min; x <= max; x += max - min) for (int z = min; z <= max; z += max - min)
            for (int y = 1; y <= topo; y++) por(w, b, x, y, z, TRONCO);
    }

    private static void paredesComJanelas(World w, BlockPos b, int min, int max, int baixo, int alto) {
        for (int y = baixo; y <= alto; y++) for (int i = min + 1; i < max; i++) {
            boolean janela = y >= baixo + 1 && y <= alto - 1 && (i % 3 == 0);
            por(w, b, i, y, min, janela ? PAPEL : MADEIRA);
            por(w, b, i, y, max, janela ? PAPEL : MADEIRA);
            por(w, b, min, y, i, janela ? PAPEL : MADEIRA);
            por(w, b, max, y, i, janela ? PAPEL : MADEIRA);
        }
        // Vão de entrada frontal: dois blocos de altura.
        por(w, b, 5, baixo, min, AR);
        por(w, b, 5, baixo + 1, min, AR);
    }

    private static void telhado(World w, BlockPos b, int cx, int cz, int raio, int y) {
        // Duas camadas escalonadas com beiral e cumeeira; sem preencher o interior.
        for (int r = raio; r >= 1; r--) {
            int yy = y + (raio - r) / 2;
            for (int x = cx - r; x <= cx + r; x++) {
                por(w, b, x, yy, cz - r, LAJE);
                por(w, b, x, yy, cz + r, LAJE);
                if (x > cx - r && x < cx + r) {
                    por(w, b, x, yy, cz - r, escadaTelhado(EnumFacing.NORTH));
                    por(w, b, x, yy, cz + r, escadaTelhado(EnumFacing.SOUTH));
                }
            }
            for (int z = cz - r; z <= cz + r; z++) {
                por(w, b, cx - r, yy, z, LAJE);
                por(w, b, cx + r, yy, z, LAJE);
                if (z > cz - r && z < cz + r) {
                    por(w, b, cx - r, yy, z, escadaTelhado(EnumFacing.WEST));
                    por(w, b, cx + r, yy, z, escadaTelhado(EnumFacing.EAST));
                }
            }
        }
        for (int x = cx - 1; x <= cx + 1; x++) por(w, b, x, y + 2, cz, TRONCO);
        // Pontas elevadas para sugerir os beirais curvos.
        por(w, b, cx - raio, y + 1, cz - raio, LAJE);
        por(w, b, cx + raio, y + 1, cz - raio, LAJE);
        por(w, b, cx - raio, y + 1, cz + raio, LAJE);
        por(w, b, cx + raio, y + 1, cz + raio, LAJE);
    }


    private static IBlockState escadaTelhado(EnumFacing lado) {
        return Blocks.DARK_OAK_STAIRS.getDefaultState()
                .withProperty(BlockStairs.FACING, lado)
                .withProperty(BlockStairs.HALF, BlockStairs.EnumHalf.BOTTOM);
    }

    private static void lanterna(World w, BlockPos b, int x, int z) {
        por(w, b, x, 1, z, PEDRA);
        por(w, b, x, 2, z, Blocks.COBBLESTONE_WALL.getDefaultState());
        por(w, b, x, 3, z, Blocks.GLOWSTONE.getDefaultState());
        por(w, b, x, 4, z, Blocks.STONE_SLAB.getDefaultState());
    }

    // Módulo 1: salão compacto de madeira, painéis claros, varanda e telhado em beiral.
    private static void templo(World w, BlockPos b) {
        fundacao(w, b, 10);
        for (int x = 2; x <= 8; x++) for (int z = 2; z <= 8; z++) por(w, b, x, 1, z, MADEIRA);
        pilares(w, b, 2, 8, 6);
        paredesComJanelas(w, b, 2, 8, 2, 5);
        for (int x = 3; x <= 7; x++) for (int z = 3; z <= 7; z++) por(w, b, x, 2, z, MADEIRA);
        for (int x = 4; x <= 6; x++) por(w, b, x, 2, 7, Blocks.BOOKSHELF.getDefaultState());
        por(w, b, 5, 3, 7, Blocks.GLOWSTONE.getDefaultState());
        telhado(w, b, 5, 5, 5, 7);
        escadaEntrada(w, b, 5, 2, 2);
        lanterna(w, b, 1, 8); lanterna(w, b, 9, 8);
    }

    // Módulo 2: pagode de dois pavimentos, cada corpo menor que o anterior.
    private static void pagode(World w, BlockPos b) {
        fundacao(w, b, 10);
        for (int x = 2; x <= 8; x++) for (int z = 2; z <= 8; z++) por(w, b, x, 1, z, MADEIRA);
        pilares(w, b, 2, 8, 5);
        paredesComJanelas(w, b, 2, 8, 2, 4);
        telhado(w, b, 5, 5, 5, 6);
        for (int x = 3; x <= 7; x++) for (int z = 3; z <= 7; z++) por(w, b, x, 8, z, MADEIRA);
        pilares(w, b, 3, 7, 11);
        paredesComJanelas(w, b, 3, 7, 9, 10);
        telhado(w, b, 5, 5, 4, 12);
        for (int y = 14; y <= 16; y++) por(w, b, 5, y, 5, TRONCO);
        por(w, b, 5, 17, 5, Blocks.GOLD_BLOCK.getDefaultState());
        escadaEntrada(w, b, 5, 2, 2);
    }

    // Módulo 3: torii frontal e pequeno recinto com altar recuado.
    private static void santuario(World w, BlockPos b) {
        fundacao(w, b, 10);
        for (int z = 2; z <= 8; z++) for (int x = 4; x <= 6; x++) por(w, b, x, 1, z, PEDRA);
        for (int y = 2; y <= 5; y++) {
            por(w, b, 3, y, 3, VERMELHO); por(w, b, 7, y, 3, VERMELHO);
        }
        for (int x = 2; x <= 8; x++) por(w, b, x, 6, 3, VERMELHO);
        for (int x = 3; x <= 7; x++) por(w, b, x, 7, 3, TRONCO);
        for (int x = 3; x <= 7; x++) for (int z = 5; z <= 8; z++) {
            if (x == 3 || x == 7 || z == 5 || z == 8) por(w, b, x, 2, z, TRONCO);
        }
        for (int x = 4; x <= 6; x++) for (int z = 6; z <= 7; z++) por(w, b, x, 2, z, MADEIRA);
        telhado(w, b, 5, 6, 3, 4);
        lanterna(w, b, 2, 9); lanterna(w, b, 8, 9);
    }

    // Módulo 4: torre baixa de observação com galeria aberta e cobertura.
    private static void torre(World w, BlockPos b) {
        fundacao(w, b, 10);
        for (int x = 3; x <= 7; x++) for (int z = 3; z <= 7; z++) {
            boolean borda = x == 3 || x == 7 || z == 3 || z == 7;
            if (borda) for (int y = 1; y <= 5; y++) por(w, b, x, y, z, y <= 2 ? PEDRA : TRONCO);
            else por(w, b, x, 5, z, MADEIRA);
        }
        for (int x = 2; x <= 8; x++) for (int z = 2; z <= 8; z++)
            if (x == 2 || x == 8 || z == 2 || z == 8) por(w, b, x, 6, z, TRONCO);
        telhado(w, b, 5, 5, 5, 7);
        escadaEntrada(w, b, 5, 3, 1);
    }

    // Castelo reduzido: portão, pátio e torre central de dois níveis, sem mega-limpeza.
    private static void casteloSePossivel(World w, int x, int z) {
        BlockPos g = solo(w, x + 5, z + 5);
        if (g == null || !terrenoRegular(w, x, z, TAMANHO, g.getY(), 2)) return;
        BlockPos b = new BlockPos(x, g.getY(), z);
        fundacao(w, b, 11);
        for (int i = 1; i <= 10; i++) {
            for (int y = 1; y <= 3; y++) {
                por(w, b, i, y, 1, PEDRA); por(w, b, i, y, 10, PEDRA);
                por(w, b, 1, y, i, PEDRA); por(w, b, 10, y, i, PEDRA);
            }
            if ((i & 1) == 0) {
                por(w, b, i, 4, 1, PEDRA); por(w, b, i, 4, 10, PEDRA);
                por(w, b, 1, 4, i, PEDRA); por(w, b, 10, 4, i, PEDRA);
            }
        }
        // Abertura do portão frontal.
        for (int y = 1; y <= 2; y++) { por(w, b, 5, y, 1, AR); por(w, b, 6, y, 1, AR); }
        for (int x0 = 3; x0 <= 8; x0++) for (int z0 = 3; z0 <= 8; z0++) por(w, b, x0, 1, z0, MADEIRA);
        // Tenshu compacto de dois níveis.
        for (int x0 = 4; x0 <= 7; x0++) for (int z0 = 4; z0 <= 7; z0++) {
            if (x0 == 4 || x0 == 7 || z0 == 4 || z0 == 7) {
                for (int y = 2; y <= 5; y++) por(w, b, x0, y, z0, (y == 2 || y == 5) ? TRONCO : MADEIRA);
            } else por(w, b, x0, 2, z0, MADEIRA);
        }
        telhado(w, b, 5, 5, 4, 6);
        for (int x0 = 4; x0 <= 6; x0++) for (int z0 = 4; z0 <= 6; z0++) {
            if (x0 == 4 || x0 == 6 || z0 == 4 || z0 == 6) {
                for (int y = 9; y <= 11; y++) por(w, b, x0, y, z0, TRONCO);
            }
        }
        telhado(w, b, 5, 5, 3, 12);
        lanterna(w, b, 2, 2); lanterna(w, b, 9, 2);
    }

    // Ponte pequena; a extensão fica dentro do chunk de origem.
    private static void ponteSePossivel(World w, int x, int z, boolean eixoX) {
        BlockPos centro = w.getHeight(new BlockPos(x, 0, z)).down();
        if (centro.getY() < 3 || w.getBlockState(centro).getMaterial() != Material.WATER) return;
        int nivel = centro.getY();
        for (int i = -3; i <= 3; i++) for (int l = -1; l <= 1; l++) {
            int px = x + (eixoX ? i : l), pz = z + (eixoX ? l : i);
            if (w.getBlockState(new BlockPos(px, nivel, pz)).getMaterial() != Material.WATER) return;
        }
        for (int i = -4; i <= 4; i++) for (int l = -1; l <= 1; l++) {
            int px = x + (eixoX ? i : l), pz = z + (eixoX ? l : i);
            int y = nivel + 1 + (3 - Math.abs(i)) / 2;
            KusabiOtimizacao.colocar(w, new BlockPos(px, y, pz), MADEIRA);
            if (l == -1 || l == 1) KusabiOtimizacao.colocar(w, new BlockPos(px, y + 1, pz),
                    Blocks.DARK_OAK_FENCE.getDefaultState());
        }
    }
}
