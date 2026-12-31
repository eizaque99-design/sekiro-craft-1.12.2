package com.kusabi;

import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Utilitarios centrais para reduzir escritas redundantes durante a geracao. */
public final class KusabiOtimizacao {
    private static final AtomicLong ESCRITAS = new AtomicLong();
    private static final AtomicLong ESCRITAS_EFETIVAS = new AtomicLong();
    public static volatile boolean DIAGNOSTICO = false;

    private KusabiOtimizacao() {}

    public static boolean colocar(World mundo, BlockPos pos, IBlockState estado) {
        if (mundo == null || pos == null || estado == null) return false;
        if (pos.getY() < 0 || pos.getY() >= mundo.getHeight()) return false;
        ESCRITAS.incrementAndGet();
        if (estado.equals(mundo.getBlockState(pos))) return false;
        boolean mudou = mundo.setBlockState(pos, estado, 2 | 16);
        if (mudou) ESCRITAS_EFETIVAS.incrementAndGet();
        return mudou;
    }

    public static long getTentativas() { return ESCRITAS.get(); }
    public static long getAlteracoes() { return ESCRITAS_EFETIVAS.get(); }

    public static String relatorio() {
        return "Kusabi worldgen: tentativas=" + getTentativas()
                + ", alteracoes=" + getAlteracoes();
    }

    public static void resetarDiagnostico() {
        ESCRITAS.set(0L);
        ESCRITAS_EFETIVAS.set(0L);
    }
}
