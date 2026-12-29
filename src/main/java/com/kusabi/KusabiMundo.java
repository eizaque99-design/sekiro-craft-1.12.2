package com.kusabi;

import java.util.Random;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockColored;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockPlanks;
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

/** Estruturas base: santuario com torii e torre de vigia (9x9, so no mundo normal). */
public class KusabiMundo implements IWorldGenerator {
    static final int RARIDADE = 200; // 1 tentativa a cada N chunks

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        if (world.provider.getDimension() != 0 || random.nextInt(RARIDADE) != 0) return;
        // +8 evita gerar chunks vizinhos em cascata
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
}
