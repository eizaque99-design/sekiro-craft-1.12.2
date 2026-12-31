package com.kusabi;

import java.io.File;
import net.minecraftforge.common.config.Configuration;

/** Ajustes em config/kusabi.cfg: mudam sem recompilar (vale para chunks novos). */
public class KusabiConfig {
    static int regiaoEstruturas = 24;
    static int regiaoPonte = 20;
    static float chanceSamurai = 0.7F;
    static boolean ogroDestroi = true;

    static void carregar(File arquivo) {
        Configuration c = new Configuration(arquivo);
        c.load();
        String g = "geracao";
        regiaoEstruturas = c.getInt("regiaoEstruturas", g, regiaoEstruturas, 8, 256,
                "Uma estrutura por regiao de N x N chunks. Numero menor = mais frequente.");
        KusabiConstrucoes.REGIAO_CASTELO = c.getInt("regiaoCastelo", g, 40, 24, 512,
                "Um castelo por regiao de N x N chunks.");
        KusabiConstrucoes.REGIAO_MENOR = c.getInt("regiaoVilas", g, 14, 10, 256,
                "Uma vila, santuario ou posto por regiao de N x N chunks.");
        regiaoPonte = c.getInt("regiaoPonte", g, regiaoPonte, 8, 256,
                "Uma tentativa de ponte (so sobre agua) por regiao.");
        chanceSamurai = c.getFloat("chanceSamurai", g, chanceSamurai, 0F, 1F,
                "Chance de uma estrutura ter samurai guardiao.");
        ogroDestroi = c.getBoolean("ogroDestroiCenario", "ogro", true,
                "Os golpes do Ogro quebram blocos (tambem respeita a gamerule mobGriefing).");
        if (c.hasChanged()) c.save();
    }
}
