package com.kusabi;

import java.util.Random;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockDoor;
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
    private static final int TAMANHO = 15;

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

        // Reserva persistente: evita aglomeração e limita a frequência global.
        KusabiGeracoesData dados = KusabiGeracoesData.obter(world);
        int x = chunkX * 16;
        int z = chunkZ * 16;

        if (random.nextInt(RARIDADE_CASTELO) == 0) {
            if (!dados.podeGerar(world, x + 7, z + 7)) return;
            if (casteloSePossivel(world, x, z)) {
                dados.registrar(world, x + 7, z + 7);
                EntitySamuraiErrante.gerarGuardioes(world,
                        new BlockPos(x + 7, world.getHeight(new BlockPos(x + 7, 0, z + 7)).getY(), z + 7),
                        random, 2, 0.82F);
            }
            return;
        }
        if (random.nextInt(RARIDADE_PONTE) == 0) {
            int px = chunkX * 16 + 7;
            int pz = chunkZ * 16 + 7;
            if (!dados.podeGerar(world, px, pz)) return;
            if (ponteSePossivel(world, px, pz, random.nextBoolean())) dados.registrar(world, px, pz);
            return;
        }
        if (random.nextInt(RARIDADE) != 0 || !dados.podeGerar(world, x + 7, z + 7)) return;

        BlockPos solo = solo(world, x + 7, z + 7);
        if (solo == null || !terrenoRegular(world, x, z, TAMANHO, solo.getY(), 2)) return;
        BlockPos base = new BlockPos(x, solo.getY(), z);
        int tipo = random.nextInt(4);
        if (tipo == 0) templo(world, base);
        else if (tipo == 1) pagode(world, base);
        else if (tipo == 2) santuario(world, base);
        else torre(world, base);
        dados.registrar(world, x + 7, z + 7);
        // Nem toda estrutura recebe guarda: a chance e controlada para manter o mundo leve.
        EntitySamuraiErrante.gerarGuardioes(world, base.add(7, 1, 7), random, 1, 0.68F);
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
        // Vão central de entrada: a porta é colocada pelo módulo da estrutura.
        int centro = (min + max) / 2;
        por(w, b, centro, baixo, min, AR);
        por(w, b, centro, baixo + 1, min, AR);
    }

    private static void portaEntrada(World w, BlockPos b, int centro, int y, int z) {
        IBlockState inferior = Blocks.DARK_OAK_DOOR.getDefaultState()
                .withProperty(BlockDoor.FACING, EnumFacing.SOUTH)
                .withProperty(BlockDoor.HALF, BlockDoor.EnumDoorHalf.LOWER);
        IBlockState superior = Blocks.DARK_OAK_DOOR.getDefaultState()
                .withProperty(BlockDoor.FACING, EnumFacing.SOUTH)
                .withProperty(BlockDoor.HALF, BlockDoor.EnumDoorHalf.UPPER);
        por(w, b, centro, y, z, inferior);
        por(w, b, centro, y + 1, z, superior);
    }

    private static void telhado(World w, BlockPos b, int cx, int cz, int raio, int y) {
        // Camadas preenchidas e escalonadas: evita os vazios dos telhados em anel.
        for (int r = raio; r >= 1; r--) {
            int yy = y + (raio - r) / 2;
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                boolean bx = x == cx - r || x == cx + r;
                boolean bz = z == cz - r || z == cz + r;
                IBlockState telha = LAJE;
                if (bx && !bz) telha = escadaTelhado(x == cx - r ? EnumFacing.WEST : EnumFacing.EAST);
                else if (bz) telha = escadaTelhado(z == cz - r ? EnumFacing.NORTH : EnumFacing.SOUTH);
                por(w, b, x, yy, z, telha);
            }
        }
        for (int x = cx - 1; x <= cx + 1; x++) por(w, b, x, y + 2, cz, TRONCO);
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
        fundacao(w, b, 14);
        for (int x = 2; x <= 12; x++) for (int z = 2; z <= 12; z++) por(w, b, x, 1, z, MADEIRA);
        pilares(w, b, 2, 12, 7);
        paredesComJanelas(w, b, 2, 12, 2, 6);
        portaEntrada(w, b, 7, 2, 2);
        for (int x = 4; x <= 10; x++) for (int z = 4; z <= 10; z++) por(w, b, x, 2, z, MADEIRA);
        for (int x = 6; x <= 8; x++) por(w, b, x, 2, 10, Blocks.BOOKSHELF.getDefaultState());
        por(w, b, 7, 3, 10, Blocks.GLOWSTONE.getDefaultState());
        telhado(w, b, 7, 7, 7, 8);
        escadaEntrada(w, b, 7, 2, 3);
        lanterna(w, b, 1, 12); lanterna(w, b, 13, 12);
    }

    // Módulo 2: pagode de dois pavimentos, cada corpo menor que o anterior.
    private static void pagode(World w, BlockPos b) {
        fundacao(w, b, 14);
        for (int x = 2; x <= 12; x++) for (int z = 2; z <= 12; z++) por(w, b, x, 1, z, MADEIRA);
        pilares(w, b, 2, 12, 6);
        paredesComJanelas(w, b, 2, 12, 2, 5);
        portaEntrada(w, b, 7, 2, 2);
        telhado(w, b, 7, 7, 7, 7);
        for (int x = 4; x <= 10; x++) for (int z = 4; z <= 10; z++) por(w, b, x, 9, z, MADEIRA);
        pilares(w, b, 4, 10, 12);
        paredesComJanelas(w, b, 4, 10, 10, 11);
        telhado(w, b, 7, 7, 5, 13);
        for (int y = 15; y <= 17; y++) por(w, b, 7, y, 7, TRONCO);
        por(w, b, 7, 18, 7, Blocks.GOLD_BLOCK.getDefaultState());
        escadaEntrada(w, b, 7, 2, 3);
    }

    // Módulo 3: torii frontal e pequeno recinto com altar recuado.
    private static void santuario(World w, BlockPos b) {
        fundacao(w, b, 14);
        for (int z = 3; z <= 11; z++) for (int x = 6; x <= 8; x++) por(w, b, x, 1, z, PEDRA);
        for (int y = 2; y <= 6; y++) { por(w, b, 5, y, 4, VERMELHO); por(w, b, 9, y, 4, VERMELHO); }
        for (int x = 3; x <= 11; x++) por(w, b, x, 7, 4, VERMELHO);
        for (int x = 4; x <= 10; x++) por(w, b, x, 8, 4, TRONCO);
        for (int x = 4; x <= 10; x++) for (int z = 6; z <= 11; z++)
            if (x == 4 || x == 10 || z == 6 || z == 11) por(w, b, x, 2, z, TRONCO);
        for (int x = 5; x <= 9; x++) for (int z = 7; z <= 10; z++) por(w, b, x, 2, z, MADEIRA);
        telhado(w, b, 7, 8, 5, 4);
        lanterna(w, b, 3, 12); lanterna(w, b, 11, 12);
    }

    // Módulo 4: torre baixa de observação com galeria aberta e cobertura.
    private static void torre(World w, BlockPos b) {
        fundacao(w, b, 14);
        for (int x = 4; x <= 10; x++) for (int z = 4; z <= 10; z++) {
            boolean borda = x == 4 || x == 10 || z == 4 || z == 10;
            if (borda) for (int y = 1; y <= 7; y++) por(w, b, x, y, z, y <= 2 ? PEDRA : TRONCO);
            else por(w, b, x, 7, z, MADEIRA);
        }
        for (int x = 3; x <= 11; x++) for (int z = 3; z <= 11; z++)
            if (x == 3 || x == 11 || z == 3 || z == 11) por(w, b, x, 8, z, TRONCO);
        telhado(w, b, 7, 7, 7, 9);
        escadaEntrada(w, b, 7, 4, 2);
    }

    // Castelo compacto-ampliado: muralha, portao, patio e tenshu em dois corpos.
    private static boolean casteloSePossivel(World w, int x, int z) {
        BlockPos g = solo(w, x + 7, z + 7);
        if (g == null || !terrenoRegular(w, x, z, TAMANHO, g.getY(), 2)) return false;
        BlockPos b = new BlockPos(x, g.getY(), z);
        fundacao(w, b, 14);
        for (int i = 1; i <= 13; i++) {
            for (int y = 1; y <= 4; y++) {
                por(w, b, i, y, 1, PEDRA); por(w, b, i, y, 13, PEDRA);
                por(w, b, 1, y, i, PEDRA); por(w, b, 13, y, i, PEDRA);
            }
            if ((i & 1) == 0) {
                por(w, b, i, 5, 1, PEDRA); por(w, b, i, 5, 13, PEDRA);
                por(w, b, 1, 5, i, PEDRA); por(w, b, 13, 5, i, PEDRA);
            }
        }
        // Portão frontal largo e pátio interno ampliado.
        for (int y = 1; y <= 3; y++) { por(w, b, 6, y, 1, AR); por(w, b, 7, y, 1, AR); }
        for (int x0 = 3; x0 <= 11; x0++) for (int z0 = 3; z0 <= 11; z0++)
            por(w, b, x0, 1, z0, MADEIRA);
        // Tenshu central de dois corpos, com telhados completos e beirais.
        for (int x0 = 5; x0 <= 9; x0++) for (int z0 = 5; z0 <= 9; z0++) {
            if (x0 == 5 || x0 == 9 || z0 == 5 || z0 == 9) {
                for (int y = 2; y <= 6; y++) por(w, b, x0, y, z0,
                        (y == 2 || y == 6) ? TRONCO : MADEIRA);
            } else por(w, b, x0, 2, z0, MADEIRA);
        }
        telhado(w, b, 7, 7, 5, 7);
        for (int x0 = 6; x0 <= 8; x0++) for (int z0 = 6; z0 <= 8; z0++) {
            if (x0 == 6 || x0 == 8 || z0 == 6 || z0 == 8) {
                for (int y = 10; y <= 12; y++) por(w, b, x0, y, z0, TRONCO);
            } else por(w, b, x0, 10, z0, MADEIRA);
        }
        telhado(w, b, 7, 7, 4, 13);
        lanterna(w, b, 2, 2); lanterna(w, b, 12, 2);
        return true;
    }

    // Ponte pequena; a extensão fica dentro do chunk de origem.
    private static boolean ponteSePossivel(World w, int x, int z, boolean eixoX) {
        BlockPos centro = w.getHeight(new BlockPos(x, 0, z)).down();
        if (centro.getY() < 3 || w.getBlockState(centro).getMaterial() != Material.WATER) return false;
        int nivel = centro.getY();
        for (int i = -3; i <= 3; i++) for (int l = -1; l <= 1; l++) {
            int px = x + (eixoX ? i : l), pz = z + (eixoX ? l : i);
            if (w.getBlockState(new BlockPos(px, nivel, pz)).getMaterial() != Material.WATER) return false;
        }
        for (int i = -4; i <= 4; i++) for (int l = -1; l <= 1; l++) {
            int px = x + (eixoX ? i : l), pz = z + (eixoX ? l : i);
            int y = nivel + 1 + (3 - Math.abs(i)) / 2;
            KusabiOtimizacao.colocar(w, new BlockPos(px, y, pz), MADEIRA);
            if (l == -1 || l == 1) KusabiOtimizacao.colocar(w, new BlockPos(px, y + 1, pz),
                    Blocks.DARK_OAK_FENCE.getDefaultState());
        }
        return true;
    }
    /** Gera uma versão fixa e arruinada do Templo Dilapidado para o comando. */
    public static BlockPos gerarTemploDilapidado(World w, BlockPos referencia) {
        int x = referencia.getX() - 7;
        int z = referencia.getZ() - 7;
        int y = w.getHeight(referencia).getY() - 1;
        BlockPos b = new BlockPos(x, y, z);

        IBlockState pedraRuim = Blocks.STONEBRICK.getDefaultState()
                .withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.CRACKED);
        IBlockState pedraMusgo = Blocks.STONEBRICK.getDefaultState()
                .withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);

        // Piso de pedra e fundação irregular.
        for (int xx = 1; xx <= 13; xx++) for (int zz = 1; zz <= 13; zz++) {
            IBlockState piso = ((xx + zz) % 5 == 0) ? pedraMusgo : PEDRA;
            por(w, b, xx, 0, zz, piso);
        }
        for (int xx = 0; xx <= 14; xx++) for (int zz = 0; zz <= 14; zz++) {
            if (xx == 0 || xx == 14 || zz == 0 || zz == 14)
                por(w, b, xx, -1, zz, Blocks.COBBLESTONE.getDefaultState());
        }

        // Paredes quebradas, com grandes aberturas e alturas assimétricas.
        for (int yy = 1; yy <= 5; yy++) {
            for (int xx = 1; xx <= 13; xx++) {
                if (xx <= 4 || xx >= 10 || yy <= 2)
                    if (!(xx >= 6 && xx <= 8 && yy <= 3))
                        por(w, b, xx, yy, 1, yy == 1 ? pedraMusgo : pedraRuim);
                if (xx <= 3 || xx >= 11)
                    por(w, b, xx, yy, 13, yy % 2 == 0 ? pedraMusgo : PEDRA);
            }
            for (int zz = 2; zz <= 12; zz++) {
                if (zz <= 5 || zz >= 10)
                    por(w, b, 1, yy, zz, pedraRuim);
                if (zz <= 4 || zz >= 9)
                    por(w, b, 13, yy, zz, pedraMusgo);
            }
        }

        // Colunas de madeira envelhecida e vigas parcialmente desabadas.
        for (int yy = 1; yy <= 6; yy++) {
            por(w, b, 3, yy, 3, TRONCO);
            por(w, b, 11, yy, 3, TRONCO);
            por(w, b, 3, yy, 11, TRONCO);
            if (yy <= 3) por(w, b, 11, yy, 11, TRONCO);
        }
        for (int xx = 3; xx <= 11; xx++) {
            if (xx != 7) por(w, b, xx, 6, 3, TRONCO);
            if (xx <= 8) por(w, b, xx, 5, 11, TRONCO);
        }
        for (int zz = 3; zz <= 11; zz += 2) {
            por(w, b, 3, 7, zz, TRONCO);
            if (zz <= 7) por(w, b, 11, 6, zz, TRONCO);
        }

        // Telhado incompleto: telhas e madeira caídas, sem fechar o salão.
        for (int xx = 4; xx <= 10; xx++) {
            if (xx != 6 && xx != 9) por(w, b, xx, 7, 4, LAJE);
            if (xx <= 8) por(w, b, xx, 6, 10, LAJE);
        }
        for (int zz = 4; zz <= 9; zz++) {
            if (zz != 6) por(w, b, 5, 8, zz, LAJE);
            if (zz <= 7) por(w, b, 9, 7, zz, LAJE);
        }

        // Altar simples ao fundo, lanternas e área livre central para o Escultor.
        for (int xx = 5; xx <= 9; xx++) por(w, b, xx, 1, 10, MADEIRA);
        por(w, b, 7, 2, 10, Blocks.GLOWSTONE.getDefaultState());
        lanterna(w, b, 2, 12);
        lanterna(w, b, 12, 12);
        por(w, b, 7, 1, 7, MADEIRA);
        por(w, b, 7, 2, 7, Blocks.CARPET.getDefaultState());

        return b.add(7, 1, 7);
    }

}
