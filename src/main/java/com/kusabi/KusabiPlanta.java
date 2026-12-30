package com.kusabi;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Desenho das construcoes, sem nada do Minecraft. y = 0 e o chao; a frente e o sul (+z). */
public class KusabiPlanta {
    public enum M { AR, PEDRA, MUSGO, TIJOLO, BRANCO, VIGA, TABUA, PINHO, TELHA, ESC_TELHA, LAJE_TELHA,
        ESC_PEDRA, ESC_PINHO, CERCA, BAMBU, LUZ, OURO, PANO_VERMELHO, PANO_BRANCO, ESCADA, FENO,
        CASCALHO, TERRA_ARADA, TRIGO, AGUA, GRAMA }
    public enum D { N, S, L, O }

    public static final class B {
        public final int x, y, z; public final M m; public final D d;
        B(int x, int y, int z, M m, D d) { this.x = x; this.y = y; this.z = z; this.m = m; this.d = d; }
    }

    /** Lista na ordem de colocacao (blocos depois sobrescrevem os de antes). */
    public static final class Obra {
        public final List<B> blocos = new ArrayList<>();
        void p(int x, int y, int z, M m) { blocos.add(new B(x, y, z, m, D.N)); }
        void p(int x, int y, int z, M m, D d) { blocos.add(new B(x, y, z, m, d)); }
        void caixa(int x0, int y0, int z0, int x1, int y1, int z1, M m) {
            for (int y = y0; y <= y1; y++)
                for (int x = x0; x <= x1; x++)
                    for (int z = z0; z <= z1; z++) p(x, y, z, m);
        }
    }

    public static final int CASTELO = 0, VILA = 1, SANTUARIO = 2, POSTO = 3;
    /** {xMin, xMax, zMin, zMax} de cada tipo. */
    public static final int[][] AREA = {{-25, 25, -31, 32}, {-17, 17, -15, 15}, {-8, 8, -12, 12}, {-11, 11, -10, 10}};
    /** Onde o Ogre fica em relacao ao centro do castelo. */
    public static final int OGRE_X = 0, OGRE_Z = 24;

    public static Obra gerar(int tipo, long semente) {
        Obra o = new Obra();
        Random r = new Random(semente);
        int[] a = AREA[tipo];
        o.caixa(a[0], 1, a[2], a[1], tipo == CASTELO ? 48 : 14, a[3], M.AR); // tira arvores
        if (tipo == CASTELO) castelo(o, r);
        else if (tipo == VILA) vila(o, r);
        else if (tipo == SANTUARIO) santuario(o);
        else posto(o);
        return o;
    }

    // ---------------- Pecas ----------------
    /** Um andar do telhado: aneis de escadas que fecham para dentro, com as quinas levantadas. */
    static void telhado(Obra o, int x0, int x1, int z0, int z1, int y, int beiral, int camadas) {
        for (int k = 0; k < camadas; k++) {
            int ax = x0 - beiral + k, bx = x1 + beiral - k, az = z0 - beiral + k, bz = z1 + beiral - k;
            if (ax > bx || az > bz) break;
            for (int x = ax; x <= bx; x++) {
                o.p(x, y + k, az, M.ESC_TELHA, D.S);
                o.p(x, y + k, bz, M.ESC_TELHA, D.N);
            }
            for (int z = az + 1; z < bz; z++) {
                o.p(ax, y + k, z, M.ESC_TELHA, D.L);
                o.p(bx, y + k, z, M.ESC_TELHA, D.O);
            }
            if (bx - ax <= 2 || bz - az <= 2) { // cumeeira
                o.caixa(ax + 1, y + k, az + 1, bx - 1, y + k, bz - 1, M.TELHA);
                break;
            }
        }
        // quinas curvas
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int cx = sx < 0 ? x0 - beiral : x1 + beiral, cz = sz < 0 ? z0 - beiral : z1 + beiral;
                o.p(cx, y, cz, M.TELHA);
                o.p(cx, y + 1, cz, M.LAJE_TELHA);
                o.p(cx + sx, y, cz + sz, M.LAJE_TELHA);
                o.p(cx + sx, y + 1, cz + sz, M.LAJE_TELHA);
            }
        }
    }

    /** Paredes brancas com pilares escuros, janelas gradeadas e piso. */
    static void andar(Obra o, int x0, int x1, int z0, int z1, int y, int alt) {
        o.caixa(x0, y - 1, z0, x1, y - 1, z1, M.PINHO);
        o.caixa(x0 + 1, y, z0 + 1, x1 - 1, y + alt - 1, z1 - 1, M.AR);
        for (int yy = y; yy < y + alt; yy++) {
            M parede = yy == y + alt - 1 ? M.VIGA : M.BRANCO;
            for (int x = x0; x <= x1; x++) {
                M m = (x - x0) % 4 == 0 || x == x1 ? M.VIGA : (yy == y + 1 && (x - x0) % 2 == 0 ? M.CERCA : parede);
                o.p(x, yy, z0, m);
                o.p(x, yy, z1, m);
            }
            for (int z = z0 + 1; z < z1; z++) {
                M m = (z - z0) % 4 == 0 ? M.VIGA : (yy == y + 1 && (z - z0) % 2 == 0 ? M.CERCA : parede);
                o.p(x0, yy, z, m);
                o.p(x1, yy, z, m);
            }
        }
    }

    static void porta(Obra o, int x, int y, int z, int meia, int alt) {
        o.caixa(x - meia, y, z, x + meia, y + alt - 1, z, M.AR);
    }

    static void lanterna(Obra o, int x, int y, int z) {
        o.p(x, y, z, M.TIJOLO);
        o.p(x, y + 1, z, M.CERCA);
        o.p(x, y + 2, z, M.LUZ);
        o.p(x, y + 3, z, M.LAJE_TELHA);
    }

    static void bandeira(Obra o, int x, int y, int z, M pano) {
        for (int k = 0; k < 7; k++) o.p(x, y + k, z, M.CERCA);
        for (int k = 3; k < 7; k++) o.p(x + 1, y + k, z, pano);
    }

    static void escada(Obra o, int x, int z, int y0, int y1) {
        for (int y = y0; y <= y1; y++) {
            o.p(x, y, z - 1, M.VIGA);
            o.p(x, y, z, M.ESCADA, D.S);
        }
    }

    // ---------------- Castelo ----------------
    static void castelo(Obra o, Random r) {
        // fundacao e patio
        o.caixa(-24, -3, -30, 24, 0, 31, M.PEDRA);
        o.caixa(-21, 0, -27, 21, 0, 15, M.CASCALHO);
        o.caixa(-11, 0, 17, 11, 0, 31, M.TIJOLO);          // arena do Ogre
        o.caixa(-3, 0, 0, 3, 0, 31, M.TIJOLO);             // caminho
        // muralha
        for (int x = -22; x <= 22; x++) { muro(o, r, x, -28); muro(o, r, x, 16); }
        for (int z = -27; z <= 15; z++) { muro(o, r, -22, z); muro(o, r, 22, z); }
        // portao principal (vao de 7)
        o.caixa(-6, 1, 14, 6, 6, 18, M.VIGA);
        o.caixa(-3, 1, 14, 3, 5, 18, M.AR);
        andar(o, -7, 7, 14, 18, 8, 3);
        telhado(o, -7, 7, 14, 18, 11, 2, 5);
        for (int s = -1; s <= 1; s += 2) {
            o.p(4 * s, 4, 19, M.LUZ);
            bandeira(o, 9 * s, 1, 19, M.PANO_VERMELHO);
            lanterna(o, 10 * s, 1, 30);
            lanterna(o, 10 * s, 1, 24);
            lanterna(o, 4 * s, 1, 6);
            // torres de canto na frente
            andar(o, 22 * s - 3, 22 * s + 3, 13, 19, 7, 3);
            o.caixa(22 * s - 3, 1, 13, 22 * s + 3, 5, 19, M.TIJOLO);
            telhado(o, 22 * s - 3, 22 * s + 3, 13, 19, 10, 2, 8);
        }
        // base inclinada da torre central
        for (int h = 1; h <= 6; h++) {
            int enc = (h - 1) / 2;
            for (int x = -14 + enc; x <= 14 - enc; x++)
                for (int z = -25 + enc; z <= -3 - enc; z++)
                    o.p(x, h, z, r.nextInt(5) == 0 ? M.MUSGO : M.PEDRA);
        }
        // escadaria
        for (int h = 1; h <= 6; h++) {
            int z = 2 - h;
            o.caixa(-3, h + 1, z, 3, h + 3, z, M.AR);
            o.caixa(-3, 1, z, 3, h - 1, z, M.PEDRA);
            for (int x = -3; x <= 3; x++) o.p(x, h, z, M.ESC_PEDRA, D.N);
        }
        // torre central: cinco andares
        int[][] andares = {{10, 8, 5}, {8, 7, 4}, {7, 6, 4}, {5, 5, 4}, {4, 4, 4}};
        int y = 7, cz = -14;
        for (int i = 0; i < andares.length; i++) {
            int mx = andares[i][0], mz = andares[i][1], alt = andares[i][2];
            andar(o, -mx, mx, cz - mz, cz + mz, y, alt);
            boolean topo = i == andares.length - 1;
            o.caixa(-mx, y + alt, cz - mz, mx, y + alt, cz + mz, M.PINHO); // fecha o vao sob o telhado
            telhado(o, -mx, mx, cz - mz, cz + mz, y + alt, topo ? 2 : 3, topo ? 9 : 3);
            if (!topo) { // empena na fachada
                for (int k = 0; k < 3; k++) {
                    o.caixa(-2 + k, y + alt + k, cz + mz + 2 - k, 2 - k, y + alt + k, cz + mz + 2 - k, M.BRANCO);
                    o.p(-3 + k, y + alt + k, cz + mz + 3 - k, M.TELHA);
                    o.p(3 - k, y + alt + k, cz + mz + 3 - k, M.TELHA);
                }
                o.p(0, y + alt + 3, cz + mz, M.OURO);
            } else {
                o.p(-2, y + alt + 7, cz, M.OURO);
                o.p(2, y + alt + 7, cz, M.OURO);
            }
            o.p(0, y + alt - 2, cz, M.LUZ);
            y += alt + 3;
        }
        porta(o, 0, 7, cz + 8, 2, 4);
        // escadas de mao entre os andares (encostadas num poste proprio)
        y = 7;
        for (int i = 0; i < andares.length - 1; i++) {
            int x = i % 2 == 0 ? 2 : -2;
            escada(o, x, cz - 1, y, y + andares[i][2] + 2);
            o.p(x, y + andares[i][2] + 2, cz, M.AR);
            y += andares[i][2] + 3;
        }
        pagode(o, -16, 6);
        // armazem do outro lado
        o.caixa(12, 1, 1, 19, 1, 10, M.TIJOLO);
        andar(o, 12, 19, 1, 10, 2, 4);
        porta(o, 15, 2, 10, 1, 3);
        telhado(o, 12, 19, 1, 10, 6, 2, 7);
    }

    static void muro(Obra o, Random r, int x, int z) {
        o.p(x, 1, z, r.nextInt(4) == 0 ? M.MUSGO : M.PEDRA);
        o.p(x, 2, z, M.PEDRA);
        boolean pilar = Math.floorMod(x + z, 6) == 0;
        o.p(x, 3, z, pilar ? M.VIGA : M.BRANCO);
        o.p(x, 4, z, pilar ? M.VIGA : M.BRANCO);
        o.p(x, 5, z, M.TELHA);
        o.p(x, 6, z, M.LAJE_TELHA);
    }

    static void pagode(Obra o, int x, int z) {
        o.caixa(x - 4, 1, z - 4, x + 4, 1, z + 4, M.TIJOLO);
        int y = 2;
        for (int i = 0; i < 4; i++) {
            int m = i < 2 ? 3 : 2;
            andar(o, x - m, x + m, z - m, z + m, y, 3);
            o.caixa(x - m, y + 3, z - m, x + m, y + 3, z + m, M.PINHO);
            telhado(o, x - m, x + m, z - m, z + m, y + 3, 2, 2);
            y += 5;
        }
        o.caixa(x, y - 1, z, x, y + 3, z, M.CERCA);
        o.p(x, y + 4, z, M.OURO);
        porta(o, x, 2, z + 3, 0, 2);
    }

    // ---------------- Vila, santuario e posto ----------------
    static void minka(Obra o, int x, int z, int mx) {
        o.caixa(x - mx, 0, z - 3, x + mx, 0, z + 3, M.PEDRA);
        andar(o, x - mx, x + mx, z - 3, z + 3, 1, 3);
        porta(o, x, 1, z + 3, 0, 2);
        o.p(x, 2, z, M.LUZ);
        for (int k = 0; k < 6; k++) { // telhado de palha, ingreme
            int ax = x - mx - 1 + k / 2, bx = x + mx + 1 - k / 2, az = z - 4 + k, bz = z + 4 - k;
            if (az > bz) break;
            o.caixa(ax, 4 + k, az, bx, 4 + k, az, M.FENO);
            o.caixa(ax, 4 + k, bz, bx, 4 + k, bz, M.FENO);
        }
        o.caixa(x - mx + 2, 8, z, x + mx - 2, 8, z, M.VIGA);
    }

    static void vila(Obra o, Random r) {
        o.caixa(-17, -2, -15, 17, -1, 15, M.PEDRA);
        o.caixa(-17, 0, -15, 17, 0, 15, M.GRAMA);
        o.caixa(-1, 0, -15, 1, 0, 15, M.CASCALHO);
        minka(o, -9, -8, 4 + r.nextInt(2));
        minka(o, 9, -7, 3 + r.nextInt(2));
        if (r.nextBoolean()) minka(o, -9, 5, 3 + r.nextInt(2));
        else { // celeiro
            o.caixa(-13, 0, 2, -6, 0, 9, M.TIJOLO);
            andar(o, -13, -6, 2, 9, 1, 4);
            porta(o, -9, 1, 9, 1, 3);
            telhado(o, -13, -6, 2, 9, 5, 1, 6);
        }
        // plantacao com agua no meio e cerca de bambu
        for (int x = 5; x <= 13; x++)
            for (int z = 2; z <= 10; z++) {
                boolean borda = x == 5 || x == 13 || z == 2 || z == 10;
                if (borda) o.p(x, 1, z, M.BAMBU);
                else if (x == 9) o.p(x, 0, z, M.AGUA);
                else { o.p(x, 0, z, M.TERRA_ARADA); o.p(x, 1, z, M.TRIGO); }
            }
        o.p(9, 0, 2, M.PEDRA);
        o.p(9, 0, 10, M.PEDRA);
        o.p(9, 1, 6, M.LAJE_TELHA); // tabua de travessia
        o.p(5, 1, 6, M.AR);
        // poco
        o.caixa(2, 1, -2, 4, 1, 0, M.TIJOLO);
        o.p(3, 0, -1, M.AGUA);
        o.p(3, 1, -1, M.AR);
        o.p(2, 2, -1, M.CERCA);
        o.p(4, 2, -1, M.CERCA);
        o.caixa(2, 3, -2, 4, 3, 0, M.LAJE_TELHA);
        lanterna(o, -3, 1, 12);
    }

    static void santuario(Obra o) {
        o.caixa(-8, -3, -12, 8, 0, 12, M.PEDRA);
        o.caixa(-2, 0, -2, 2, 0, 12, M.CASCALHO);
        o.caixa(-6, 1, -11, 6, 2, -2, M.TIJOLO);
        for (int x = -2; x <= 2; x++) {
            o.p(x, 1, 0, M.ESC_PEDRA, D.N);
            o.p(x, 1, -1, M.TIJOLO);
            o.p(x, 2, -1, M.ESC_PEDRA, D.N);
        }
        andar(o, -4, 4, -10, -4, 3, 4);
        porta(o, 0, 3, -4, 2, 3);
        telhado(o, -4, 4, -10, -4, 7, 2, 6);
        o.p(0, 3, -9, M.VIGA);   // altar
        o.p(0, 4, -9, M.OURO);
        o.p(-1, 3, -9, M.LUZ);
        o.p(1, 3, -9, M.LUZ);
        for (int z = 10; z >= 4; z -= 6) { // torii
            for (int y = 1; y <= 5; y++) { o.p(-3, y, z, M.PANO_VERMELHO); o.p(3, y, z, M.PANO_VERMELHO); }
            o.caixa(-4, 5, z, 4, 5, z, M.PANO_VERMELHO);
            o.caixa(-5, 7, z, 5, 7, z, M.LAJE_TELHA);
            o.caixa(-4, 6, z, 4, 6, z, M.PANO_VERMELHO);
        }
        lanterna(o, -5, 1, 2);
        lanterna(o, 5, 1, 2);
        lanterna(o, -5, 1, 8);
        lanterna(o, 5, 1, 8);
    }

    static void posto(Obra o) {
        o.caixa(-11, -2, -10, 11, -1, 10, M.PEDRA);
        o.caixa(-11, 0, -10, 11, 0, 10, M.GRAMA);
        for (int x = -10; x <= 10; x++) { // palicada
            o.caixa(x, 1, -9, x, 2 + (x & 1), -9, M.VIGA);
            if (Math.abs(x) > 2) o.caixa(x, 1, 9, x, 2 + (x & 1), 9, M.VIGA);
        }
        for (int z = -8; z <= 8; z++) {
            o.caixa(-10, 1, z, -10, 2 + (z & 1), z, M.VIGA);
            o.caixa(10, 1, z, 10, 2 + (z & 1), z, M.VIGA);
        }
        // torre yagura
        for (int sx = 2; sx <= 8; sx += 6)
            for (int sz = -7; sz <= -1; sz += 6) o.caixa(sx, 1, sz, sx, 7, sz, M.VIGA);
        o.caixa(2, 7, -7, 8, 7, -1, M.PINHO);
        for (int x = 2; x <= 8; x++) { o.p(x, 8, -7, M.CERCA); o.p(x, 8, -1, M.CERCA); }
        for (int z = -6; z <= -2; z++) { o.p(2, 8, z, M.CERCA); o.p(8, 8, z, M.CERCA); }
        for (int sx = 2; sx <= 8; sx += 6)
            for (int sz = -7; sz <= -1; sz += 6) o.caixa(sx, 8, sz, sx, 10, sz, M.VIGA);
        telhado(o, 2, 8, -7, -1, 11, 1, 5);
        escada(o, 5, -4, 1, 7);
        // barracas
        for (int z = -5; z <= 3; z += 8)
            for (int k = 0; k < 3; k++) {
                o.caixa(-8 + k, 1 + k, z, -8 + k, 1 + k, z + 3, M.PANO_BRANCO);
                o.caixa(-4 - k, 1 + k, z, -4 - k, 1 + k, z + 3, M.PANO_BRANCO);
            }
        bandeira(o, -3, 1, 8, M.PANO_VERMELHO);
        lanterna(o, 4, 1, 6);
    }
}
