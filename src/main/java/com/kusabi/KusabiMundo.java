package com.kusabi;

import java.util.Random;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.BlockStoneBrick;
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

/** Geracao de santuarios, torres pequenas e castelos feudais grandes no mundo normal. */
public class KusabiMundo implements IWorldGenerator {
    static final int RARIDADE = 200; // estruturas menores existentes
    static final int RARIDADE_CASTELO = 900; // castelo grande: raro, mas exploravel

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        if (world.provider.getDimension() != 0) return;

        // Castelo independente das estruturas pequenas ja existentes.
        // O ponto de origem e escolhido no chunk atual para manter a geracao aleatoria.
        if (random.nextInt(RARIDADE_CASTELO) == 0) {
            int cx = chunkX * 16 + 8 + random.nextInt(7);
            int cz = chunkZ * 16 + 8 + random.nextInt(7);
            gerarCasteloSePossivel(world, cx, cz, random);
        }

        if (random.nextInt(RARIDADE) != 0) return;
        // +8 evita gerar chunks vizinhos em cascata nas estruturas pequenas.
        int x = chunkX * 16 + 8 + random.nextInt(7);
        int z = chunkZ * 16 + 8 + random.nextInt(7);
        BlockPos centro = solo(world, x + 4, z + 4);
        if (centro == null) return;
        for (int dx = 0; dx <= 8; dx += 8) {
            for (int dz = 0; dz <= 8; dz += 8) {
                BlockPos canto = solo(world, x + dx, z + dz);
                if (canto == null || Math.abs(canto.getY() - centro.getY()) > 2) return;
            }
        }
        BlockPos base = new BlockPos(x, centro.getY(), z);
        preparar(world, base);
        boolean santuario = random.nextBoolean();
        if (santuario) santuario(world, base, random);
        else torre(world, base, random);
        System.out.println("[Kusabi] " + (santuario ? "Santuario" : "Torre") + " em "
                + (x + 4) + " " + (base.getY() + 1) + " " + (z + 4));
    }

    /** Bloco de chao firme na coluna, ou null se for agua, pedra etc. */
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

    private static void por(World w, BlockPos base, int x, int y, int z, IBlockState s) {
        w.setBlockState(base.add(x, y, z), s, 2);
    }

    /** Limpa o espaco acima, faz o alicerce e o piso. */
    private static void preparar(World w, BlockPos base) {
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                for (int y = 1; y <= 10; y++) por(w, base, x, y, z, Blocks.AIR.getDefaultState());
                for (int y = -3; y < 0; y++) por(w, base, x, y, z, Blocks.COBBLESTONE.getDefaultState());
                por(w, base, x, 0, z, Blocks.STONEBRICK.getDefaultState());
            }
        }
    }

    private static void santuario(World w, BlockPos b, Random r) {
        IBlockState vermelho = Blocks.CONCRETE.getDefaultState()
                .withProperty(BlockColored.COLOR, EnumDyeColor.RED);
        // Torii na entrada
        for (int y = 1; y <= 4; y++) {
            por(w, b, 2, y, 7, vermelho);
            por(w, b, 6, y, 7, vermelho);
        }
        for (int x = 2; x <= 6; x++) por(w, b, x, 4, 7, vermelho);
        for (int x = 1; x <= 7; x++) por(w, b, x, 5, 7, vermelho);
        // Altar coberto
        IBlockState madeira = Blocks.PLANKS.getDefaultState()
                .withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        IBlockState telha = Blocks.WOODEN_SLAB.getDefaultState()
                .withProperty(BlockWoodSlab.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        for (int x = 2; x <= 6; x += 4) {
            for (int z = 1; z <= 3; z += 2) {
                for (int y = 1; y <= 3; y++) por(w, b, x, y, z, Blocks.DARK_OAK_FENCE.getDefaultState());
            }
        }
        for (int x = 1; x <= 7; x++) {
            for (int z = 0; z <= 4; z++) por(w, b, x, 4, z, telha);
        }
        for (int x = 2; x <= 6; x++) por(w, b, x, 5, 2, madeira);
        bau(w, b.add(4, 1, 1), r);
        lanterna(w, b, 1, 5);
        lanterna(w, b, 7, 5);
    }

    private static void lanterna(World w, BlockPos b, int x, int z) {
        por(w, b, x, 1, z, Blocks.COBBLESTONE_WALL.getDefaultState());
        por(w, b, x, 2, z, Blocks.GLOWSTONE.getDefaultState());
        por(w, b, x, 3, z, Blocks.STONE_SLAB.getDefaultState());
    }

    private static void torre(World w, BlockPos b, Random r) {
        IBlockState tronco = Blocks.LOG2.getDefaultState()
                .withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        IBlockState madeira = Blocks.PLANKS.getDefaultState()
                .withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        IBlockState telha = Blocks.WOODEN_SLAB.getDefaultState()
                .withProperty(BlockWoodSlab.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        for (int x = 2; x <= 6; x += 4) {
            for (int z = 2; z <= 6; z += 4) {
                for (int y = 1; y <= 9; y++) por(w, b, x, y, z, tronco);
            }
        }
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                if (x == 2 || x == 6 || z == 2 || z == 6) {
                    if (!((x == 2 || x == 6) && (z == 2 || z == 6))) {
                        por(w, b, x, 7, z, Blocks.DARK_OAK_FENCE.getDefaultState());
                    }
                }
                por(w, b, x, 6, z, madeira);
            }
        }
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) por(w, b, x, 10, z, telha);
        }
        // Coluna e escada ate a plataforma
        for (int y = 1; y <= 6; y++) {
            por(w, b, 4, y, 3, tronco);
            por(w, b, 4, y, 4, Blocks.LADDER.getDefaultState()
                    .withProperty(BlockLadder.FACING, EnumFacing.SOUTH));
        }
        bau(w, b.add(5, 7, 3), r);
        por(w, b, 3, 7, 3, Blocks.TORCH.getDefaultState());
    }

    private static void bau(World w, BlockPos p, Random r) {
        w.setBlockState(p, Blocks.CHEST.getDefaultState()
                .withProperty(BlockChest.FACING, EnumFacing.SOUTH), 2);
        TileEntity te = w.getTileEntity(p);
        if (te instanceof TileEntityChest) {
            ((TileEntityChest) te).setLootTable(LootTableList.CHESTS_SIMPLE_DUNGEON, r.nextLong());
        }
    }

    // ---------------------------------------------------------------------
    // Castelo feudal de grande porte (45 x 45, aproximadamente 27 blocos).
    // Usa somente blocos vanilla para nao exigir assets ou blocos adicionais.
    // ---------------------------------------------------------------------

    private static void gerarCasteloSePossivel(World w, int x, int z, Random r) {
        final int tamanho = 44;
        BlockPos centro = solo(w, x + tamanho / 2, z + tamanho / 2);
        if (centro == null) return;

        int minY = centro.getY();
        int maxY = minY;
        // Amostra o terreno em toda a area para evitar castelos inclinados/flutuantes.
        for (int dx = 2; dx <= tamanho - 2; dx += 5) {
            for (int dz = 2; dz <= tamanho - 2; dz += 5) {
                BlockPos chao = solo(w, x + dx, z + dz);
                if (chao == null) return;
                minY = Math.min(minY, chao.getY());
                maxY = Math.max(maxY, chao.getY());
                if (maxY - minY > 3) return;
            }
        }

        // Rejeita areas que ja contenham outra construcao no nivel do solo.
        for (int dx = 4; dx < tamanho; dx += 8) {
            for (int dz = 4; dz < tamanho; dz += 8) {
                BlockPos p = new BlockPos(x + dx, centro.getY() + 1, z + dz);
                if (!w.isAirBlock(p) && !w.getBlockState(p).getBlock().isLeaves(w.getBlockState(p), w, p)) return;
            }
        }

        BlockPos base = new BlockPos(x, centro.getY(), z);
        prepararCastelo(w, base, tamanho);
        casteloFeudal(w, base, r);
        System.out.println("[Kusabi] Castelo feudal gerado em " + x + " "
                + (base.getY() + 1) + " " + z);
    }

    private static void prepararCastelo(World w, BlockPos b, int tamanho) {
        for (int x = 0; x <= tamanho; x++) {
            for (int z = 0; z <= tamanho; z++) {
                for (int y = 1; y <= 32; y++) {
                    por(w, b, x, y, z, Blocks.AIR.getDefaultState());
                }
                for (int y = -3; y < 0; y++) {
                    por(w, b, x, y, z, Blocks.COBBLESTONE.getDefaultState());
                }
                por(w, b, x, 0, z, Blocks.STONEBRICK.getDefaultState());
            }
        }
    }

    private static void casteloFeudal(World w, BlockPos b, Random r) {
        IBlockState pedra = Blocks.STONEBRICK.getDefaultState();
        IBlockState pedraEscura = Blocks.STONEBRICK.getDefaultState()
                .withProperty(BlockStoneBrick.VARIANT, BlockStoneBrick.EnumType.MOSSY);
        IBlockState madeira = Blocks.PLANKS.getDefaultState()
                .withProperty(BlockPlanks.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        IBlockState tronco = Blocks.LOG2.getDefaultState()
                .withProperty(BlockNewLog.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        IBlockState telha = Blocks.WOODEN_SLAB.getDefaultState()
                .withProperty(BlockWoodSlab.VARIANT, BlockPlanks.EnumType.DARK_OAK);
        IBlockState vermelho = Blocks.WOOL.getDefaultState()
                .withProperty(BlockColored.COLOR, EnumDyeColor.RED);

        // Patio de pedra e caminho cerimonial da entrada ate o salao principal.
        for (int x = 3; x <= 41; x++) {
            for (int z = 3; z <= 41; z++) {
                por(w, b, x, 0, z, (r.nextInt(12) == 0 ? pedraEscura : pedra));
            }
        }
        for (int z = 2; z <= 31; z++) {
            for (int x = 20; x <= 24; x++) por(w, b, x, 1, z, pedra);
        }

        // Muralha externa, com ameias e portao frontal.
        for (int y = 1; y <= 6; y++) {
            for (int i = 2; i <= 42; i++) {
                if (i < 19 || i > 25 || y == 1 || y >= 6) {
                    por(w, b, i, y, 2, pedra);
                }
                por(w, b, i, y, 42, pedra);
                por(w, b, 2, y, i, pedra);
                por(w, b, 42, y, i, pedra);
            }
        }
        for (int x = 2; x <= 42; x += 2) {
            por(w, b, x, 7, 2, pedra);
            por(w, b, x, 7, 42, pedra);
        }
        for (int z = 4; z <= 40; z += 2) {
            por(w, b, 2, 7, z, pedra);
            por(w, b, 42, 7, z, pedra);
        }

        // Quatro torres de canto, com base de pedra e pavimento superior de madeira.
        torreCanto(w, b, 5, 5, pedra, madeira, tronco, telha);
        torreCanto(w, b, 39, 5, pedra, madeira, tronco, telha);
        torreCanto(w, b, 5, 39, pedra, madeira, tronco, telha);
        torreCanto(w, b, 39, 39, pedra, madeira, tronco, telha);

        // Portao principal de madeira, com telhado em camadas.
        for (int x = 18; x <= 26; x++) {
            for (int y = 2; y <= 8; y++) {
                if (x == 18 || x == 26 || y >= 7) por(w, b, x, y, 3, tronco);
            }
        }
        for (int x = 17; x <= 27; x++) {
            for (int z = 1; z <= 5; z++) por(w, b, x, 9, z, telha);
        }
        for (int x = 18; x <= 26; x++) {
            por(w, b, x, 10, 2, telha);
            por(w, b, x, 10, 4, telha);
        }
        // Bandeiras do portao.
        for (int y = 5; y <= 8; y++) {
            por(w, b, 16, y, 3, vermelho);
            por(w, b, 28, y, 3, vermelho);
        }

        // Fortaleza central: tres pavimentos sobre uma base de pedra elevada.
        plataforma(w, b, 22, 22, 11, 1, pedra);
        pavimento(w, b, 22, 22, 9, 3, 8, madeira, tronco, true);
        telhado(w, b, 22, 22, 9, 9, telha, tronco);

        plataforma(w, b, 22, 22, 8, 11, pedra);
        pavimento(w, b, 22, 22, 7, 12, 16, madeira, tronco, false);
        telhado(w, b, 22, 22, 7, 17, telha, tronco);

        plataforma(w, b, 22, 22, 6, 19, pedra);
        pavimento(w, b, 22, 22, 5, 20, 23, madeira, tronco, false);
        telhado(w, b, 22, 22, 5, 24, telha, tronco);

        // Pinaculo e detalhe superior do castelo.
        for (int y = 25; y <= 27; y++) por(w, b, 22, y, 22, tronco);
        por(w, b, 22, 28, 22, Blocks.GLOWSTONE.getDefaultState());
        por(w, b, 22, 29, 22, telha);

        // Lanternas no patio e pequenos detalhes simetricos.
        lanternaCastelo(w, b, 12, 12);
        lanternaCastelo(w, b, 32, 12);
        lanternaCastelo(w, b, 12, 32);
        lanternaCastelo(w, b, 32, 32);
        for (int y = 2; y <= 5; y++) {
            por(w, b, 20, y, 5, vermelho);
            por(w, b, 24, y, 5, vermelho);
        }
    }

    private static void torreCanto(World w, BlockPos b, int cx, int cz,
                                   IBlockState pedra, IBlockState madeira,
                                   IBlockState tronco, IBlockState telha) {
        for (int x = cx - 3; x <= cx + 3; x++) {
            for (int z = cz - 3; z <= cz + 3; z++) {
                for (int y = 1; y <= 4; y++) {
                    if (x == cx - 3 || x == cx + 3 || z == cz - 3 || z == cz + 3) {
                        por(w, b, x, y, z, pedra);
                    }
                }
                por(w, b, x, 5, z, madeira);
                if (x == cx - 3 || x == cx + 3 || z == cz - 3 || z == cz + 3) {
                    for (int y = 6; y <= 10; y++) por(w, b, x, y, z, madeira);
                }
            }
        }
        for (int x = cx - 4; x <= cx + 4; x++) {
            for (int z = cz - 4; z <= cz + 4; z++) por(w, b, x, 11, z, telha);
        }
        for (int x = cx - 3; x <= cx + 3; x++) {
            for (int z = cz - 3; z <= cz + 3; z++) por(w, b, x, 12, z, telha);
        }
        por(w, b, cx, 13, cz, tronco);
    }

    private static void plataforma(World w, BlockPos b, int cx, int cz,
                                    int raio, int y, IBlockState pedra) {
        for (int x = cx - raio; x <= cx + raio; x++) {
            for (int z = cz - raio; z <= cz + raio; z++) {
                por(w, b, x, y, z, pedra);
            }
        }
    }

    private static void pavimento(World w, BlockPos b, int cx, int cz, int raio,
                                  int baixo, int alto, IBlockState madeira,
                                  IBlockState tronco, boolean janelas) {
        for (int x = cx - raio; x <= cx + raio; x++) {
            for (int z = cz - raio; z <= cz + raio; z++) {
                boolean borda = x == cx - raio || x == cx + raio
                        || z == cz - raio || z == cz + raio;
                if (!borda) por(w, b, x, baixo, z, madeira);
                if (borda) {
                    for (int y = baixo + 1; y <= alto; y++) {
                        boolean pilar = (x == cx - raio || x == cx + raio)
                                && (z == cz - raio || z == cz + raio);
                        boolean janela = janelas && y == baixo + 2
                                && ((x + z) % 3 == 0);
                        if (pilar) por(w, b, x, y, z, tronco);
                        else if (janela) por(w, b, x, y, z, Blocks.GLASS_PANE.getDefaultState());
                        else por(w, b, x, y, z, madeira);
                    }
                }
            }
        }
        // Abertura central na fachada frontal, voltada para o portao.
        for (int y = baixo + 1; y <= Math.min(alto, baixo + 2); y++) {
            por(w, b, cx, y, cz + raio, Blocks.AIR.getDefaultState());
        }
    }

    private static void telhado(World w, BlockPos b, int cx, int cz, int raio,
                                int y, IBlockState telha, IBlockState tronco) {
        for (int camada = 0; camada < 3; camada++) {
            int r = raio + 2 - camada;
            for (int x = cx - r; x <= cx + r; x++) {
                for (int z = cz - r; z <= cz + r; z++) {
                    boolean beiral = x == cx - r || x == cx + r
                            || z == cz - r || z == cz + r;
                    if (beiral || camada == 2) por(w, b, x, y + camada, z, telha);
                }
            }
        }
        for (int x = cx - 1; x <= cx + 1; x++) {
            por(w, b, x, y + 3, cz, tronco);
        }
    }

    private static void lanternaCastelo(World w, BlockPos b, int x, int z) {
        por(w, b, x, 1, z, Blocks.COBBLESTONE_WALL.getDefaultState());
        por(w, b, x, 2, z, Blocks.GLOWSTONE.getDefaultState());
        por(w, b, x, 3, z, Blocks.STONE_SLAB.getDefaultState());
    }
}
