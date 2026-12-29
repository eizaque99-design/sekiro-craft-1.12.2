package com.kusabi;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

/** Dados persistentes para controlar a densidade da geracao de estruturas. */
public class KusabiGeracoesData extends WorldSavedData {
    private static final String NOME = "kusabi_geracoes_estruturas";
    private static final int DISTANCIA_MINIMA = 150;
    private static final long COOLDOWN_TICKS = 600L; // 30 segundos de jogo
    private static final int LIMITE_REGISTROS = 512;
    private final List<BlockPos> geradas = new ArrayList<>();
    private long ultimaGeracao = Long.MIN_VALUE / 2;

    public KusabiGeracoesData() { super(NOME); }
    public KusabiGeracoesData(String nome) { super(nome); }

    public static KusabiGeracoesData obter(World mundo) {
        KusabiGeracoesData dados = (KusabiGeracoesData) mundo.getPerWorldStorage()
                .getOrLoadData(KusabiGeracoesData.class, NOME);
        if (dados == null) {
            dados = new KusabiGeracoesData();
            mundo.getPerWorldStorage().setData(NOME, dados);
        }
        return dados;
    }

    public boolean podeGerar(World mundo, int x, int z) {
        long agora = mundo.getTotalWorldTime();
        if (agora - ultimaGeracao < COOLDOWN_TICKS) return false;
        long minimo2 = (long) DISTANCIA_MINIMA * DISTANCIA_MINIMA;
        for (BlockPos pos : geradas) {
            long dx = (long) x - pos.getX();
            long dz = (long) z - pos.getZ();
            if (dx * dx + dz * dz < minimo2) return false;
        }
        return true;
    }

    public void registrar(World mundo, int x, int z) {
        geradas.add(new BlockPos(x, 0, z));
        while (geradas.size() > LIMITE_REGISTROS) geradas.remove(0);
        ultimaGeracao = mundo.getTotalWorldTime();
        markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        geradas.clear();
        ultimaGeracao = nbt.getLong("ultimaGeracao");
        NBTTagList lista = nbt.getTagList("estruturas", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < lista.tagCount(); i++) {
            NBTTagCompound tag = lista.getCompoundTagAt(i);
            geradas.add(new BlockPos(tag.getInteger("x"), 0, tag.getInteger("z")));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setLong("ultimaGeracao", ultimaGeracao);
        NBTTagList lista = new NBTTagList();
        for (BlockPos pos : geradas) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("x", pos.getX());
            tag.setInteger("z", pos.getZ());
            lista.appendTag(tag);
        }
        nbt.setTag("estruturas", lista);
        return nbt;
    }
}
