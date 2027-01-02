package com.kusabi;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/** Comandos administrativos do Kusabimaru. */
public class KusabiComando extends CommandBase {
    @Override
    public String getName() {
        return "kusabi";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/kusabi <castelo|vila|santuario|posto|localizar|ogro|tomoe|braco|templo>  |  /kusabi gerar <pagode|torre|portao|samurai>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args)
            throws CommandException {
        if (args.length == 1 && "tomoe".equalsIgnoreCase(args[0])) {
            net.minecraft.entity.Entity quem = sender.getCommandSenderEntity();
            if (quem == null) throw new CommandException("Use este comando como jogador.");
            net.minecraft.util.EnumFacing f = quem.getHorizontalFacing();
            net.minecraft.util.math.BlockPos alvo = quem.getPosition().offset(f, 8);
            KusabiTomoe.invocar(quem.world, alvo.getX() + 0.5D, quem.posY, alvo.getZ() + 0.5D);
            return;
        }
        // castelo, vila, santuario, posto, localizar, ogro e braco
        if (args.length == 1 && !"templo".equalsIgnoreCase(args[0])) {
            new KusabiConstrucoes.Comando().execute(server, sender, args);
            return;
        }
        boolean gerar = args.length == 2 && "gerar".equalsIgnoreCase(args[0]);
        if (!gerar && (args.length != 1 || !"templo".equalsIgnoreCase(args[0]))) {
            throw new CommandException("Uso: " + getUsage(sender));
        }

        World world = sender.getEntityWorld();
        if (world.isRemote || world.provider.getDimension() != 0) {
            throw new CommandException("O Templo Dilapidado só pode ser gerado no mundo normal.");
        }

        BlockPos referencia = sender.getPosition();
        if (sender.getCommandSenderEntity() != null) {
            referencia = referencia.offset(sender.getCommandSenderEntity().getHorizontalFacing(), 8);
        }

        if (gerar) {
            testar(world, referencia, args[1].toLowerCase(), sender);
            return;
        }

        BlockPos localEscultor = KusabiMundo.gerarTemploDilapidado(world, referencia);

        // Representação inicial do Escultor: aldeão persistente e nomeado.
        // A estrutura e o NPC são gerados juntos pelo comando.
        EntityVillager escultor = new EntityVillager(world);
        escultor.setPosition(localEscultor.getX() + 0.5D,
                localEscultor.getY(), localEscultor.getZ() + 0.5D);
        escultor.setCustomNameTag("Escultor");
        escultor.setAlwaysRenderNameTag(true);
        escultor.setProfession(3);
        escultor.setNoAI(true);
        world.spawnEntity(escultor);

        sender.sendMessage(new TextComponentString(
                "Templo Dilapidado gerado. O Escultor está no salão principal."));
    }

    /** Gera na frente do jogador, para testar sem procurar pelo mundo. */
    private void testar(World world, BlockPos ref, String tipo, ICommandSender sender)
            throws CommandException {
        if ("samurai".equals(tipo)) {
            EntitySamuraiErrante s = new EntitySamuraiErrante(world);
            s.setPosition(ref.getX() + 0.5D, ref.getY(), ref.getZ() + 0.5D);
            s.enablePersistence();
            world.spawnEntity(s);
            return;
        }
        if (sender.getCommandSenderEntity() != null) {
            ref = ref.offset(sender.getCommandSenderEntity().getHorizontalFacing(), 6);
        }
        if (!KusabiMundo.construir(world, ref.getX() - 7, ref.getZ() - 7, tipo, world.rand)) {
            throw new CommandException("Tipo desconhecido ou terreno ruim (agua ou desnivel).");
        }
    }
}
