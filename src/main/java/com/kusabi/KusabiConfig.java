package com.kusabi;

import java.io.File;
import net.minecraftforge.common.config.Configuration;

/** Ajustes em config/kusabi.cfg: mudam sem recompilar (vale para chunks novos). */
public class KusabiConfig {
    static int regiaoEstruturas = 24;
    static int regiaoCastelo = 64;
    static int regiaoPonte = 20;
    static float chanceSamurai = 0.7F;

    static void carregar(File arquivo) {
        Configuration c = new Configuration(arquivo);
        c.load();
        String g = "geracao";
        regiaoEstruturas = c.getInt("regiaoEstruturas", g, regiaoEstruturas, 8, 256,
                "Uma estrutura por regiao de N x N chunks. Numero menor = mais frequente.");
        regiaoCastelo = c.getInt("regiaoCastelo", g, regiaoCastelo, 16, 512,
                "Um castelo por regiao de N x N chunks.");
        regiaoPonte = c.getInt("regiaoPonte", g, regiaoPonte, 8, 256,
                "Uma tentativa de ponte (so sobre agua) por regiao.");
        chanceSamurai = c.getFloat("chanceSamurai", g, chanceSamurai, 0F, 1F,
                "Chance de uma estrutura ter samurai guardiao.");
        if (c.hasChanged()) c.save();
    }
}
